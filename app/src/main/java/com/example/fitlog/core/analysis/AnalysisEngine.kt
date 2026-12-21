package com.example.fitlog.core.analysis

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.ParsedDiaryRecord
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.model.findByTag
import com.example.fitlog.core.model.normalizeLookupKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.floor

object AnalysisEngine {

    private const val LB_TO_KG = 0.45359237
    private const val WEIGHT_EPSILON = 1e-6
    private const val PUSH_PULL_MIN_RATIO = 0.75
    private const val PUSH_PULL_MAX_RATIO = 1.33
    private const val MIN_WEEKLY_TARGET_SETS = 10
    private const val MAX_WEEKLY_TARGET_SETS = 200
    private const val SWEET_SPOT_MIN_SETS = 10
    private const val SWEET_SPOT_MAX_SETS = 18
    private const val NEGLECTED_DAYS_THRESHOLD = 5
    private const val CORE_LIFT_MAX_COUNT = 4
    private const val CORE_LIFT_WINDOW_DAYS = 60L
    private const val MUSCLE_WINDOW_DAYS = 7L
    private const val REP_RANGE_WINDOW_DAYS = 30L
    private const val RECENT_PR_WINDOW_DAYS = 30L
    private const val RHYTHM_AVG_WINDOW_DAYS = 90L
    private const val RHYTHM_HEATMAP_WEEKS = 12
    private const val WEEKLY_WAVE_COUNT = 8
    private const val TREND_FLAT_THRESHOLD_PERCENT = 1.0

    private val PRIORITY_CORE_LIFT_IDS = listOf(
        "barbell_bench_press",
        "barbell_squat",
        "barbell_deadlift",
    )

    private data class ResolvedExercise(
        val exerciseKey: String,
        val exerciseId: ExerciseId?,
        val name: String,
        val aliases: List<String>,
        val primaryMuscle: MuscleGroup?,
        val defaultBasis: WeightBasis,
    )

    private data class ExerciseSession(
        val date: DiaryDate,
        val localDate: LocalDate,
        val focusTag: String?,
        val note: String,
        val groups: List<SetGroup>,
        val volumeKg: Double,
        val effectiveSets: Int,
    )

    private data class CandidateSet(
        val date: DiaryDate,
        val axis: PrAxis,
        val originalBasis: WeightBasis,
        val displayWeightKg: Double?,
        val comparisonWeightKg: Double,
        val reps: Int,
        val estimated1RmKg: Double?,
    ) {
        fun toBestSetPerformance(): BestSetPerformance = BestSetPerformance(
            date = date,
            axis = axis,
            originalBasis = originalBasis,
            displayWeightKg = displayWeightKg,
            reps = reps,
            estimated1RmKg = estimated1RmKg,
        )
    }

    private data class ExerciseTimeline(
        val resolved: ResolvedExercise,
        val sessions: List<ExerciseSession>,
        val bestByAxis: Map<PrAxis, CandidateSet>,
        val dayBestByDate: Map<DiaryDate, Map<PrAxis, CandidateSet>>,
        val dayBestEstimated1RmByDate: Map<DiaryDate, Map<PrAxis, Double>>,
        val breakthroughsByDate: Map<DiaryDate, List<CandidateSet>>,
        val breakthroughs: List<PrBreakthroughItem>,
        val dominantBasis: WeightBasis,
        val bestEstimated1RmByAxis: Map<PrAxis, Double>,
    )

    private data class MonthlyAccumulator(
        var totalVolumeKg: Double = 0.0,
        val trainingDates: MutableSet<LocalDate> = HashSet(),
        var totalEffectiveSets: Int = 0,
    )

    fun computeDashboard(
        records: List<ParsedDiaryRecord>,
        catalog: List<ExerciseDefinition>,
        weeklyTargetSets: Int,
        today: LocalDate = LocalDate.now(),
        pinnedCoreLiftKeys: List<String> = emptyList(),
    ): AnalysisDashboardStats {
        val lookup = buildCatalogLookup(catalog)
        val trainingRecords = records
            .filter { isTrainingRecord(it) }
            .sortedBy { it.date }

        val coercedTargetSets = weeklyTargetSets.coerceIn(MIN_WEEKLY_TARGET_SETS, MAX_WEEKLY_TARGET_SETS)
        val currentMonth = YearMonth.from(today)
        val muscleWindowStart = today.minusDays(MUSCLE_WINDOW_DAYS - 1)
        val repRangeWindowStart = today.minusDays(REP_RANGE_WINDOW_DAYS - 1)
        val recentPrWindowStart = today.minusDays(RECENT_PR_WINDOW_DAYS - 1)
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val waveStart = currentWeekStart.minusWeeks((WEEKLY_WAVE_COUNT - 1).toLong())

        val recent7DayCategorySets = HashMap<AnalysisMuscleCategory, Int>()
        val lastTrainedDateByCategory = HashMap<AnalysisMuscleCategory, LocalDate>()
        var recent7DayPushSets = 0
        var recent7DayPullSets = 0

        val weeklySetsByWeekStart = HashMap<LocalDate, Int>()
        val allWeeklySetsByWeekStart = HashMap<LocalDate, Int>()
        val dailySetsByDate = HashMap<LocalDate, Int>()
        var strengthSets = 0
        var hypertrophySets = 0
        var enduranceSets = 0

        val monthlyAccumulators = HashMap<YearMonth, MonthlyAccumulator>()

        for (record in trainingRecords) {
            val localDate = LocalDate.parse(record.date.iso)
            val yearMonth = YearMonth.from(localDate)
            val monthAcc = monthlyAccumulators.getOrPut(yearMonth) { MonthlyAccumulator() }
            monthAcc.trainingDates.add(localDate)

            val inMuscleWindow = !localDate.isBefore(muscleWindowStart) && !localDate.isAfter(today)
            val inRepRangeWindow = !localDate.isBefore(repRangeWindowStart) && !localDate.isAfter(today)
            val weekStart = localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val inWeeklyWave = !weekStart.isBefore(waveStart) && !weekStart.isAfter(currentWeekStart)
            var recordTotalSets = 0

            for (exercise in record.exercises) {
                val resolved = resolveExercise(exercise.rawName, lookup) ?: continue
                var exerciseSets = 0
                var exerciseVolumeKg = 0.0

                for (rawGroup in exercise.groups) {
                    val group = resolveEffectiveGroup(rawGroup, resolved.defaultBasis)
                    val setsCount = effectiveSetCount(group)
                    if (setsCount <= 0) continue
                    exerciseSets += setsCount
                    exerciseVolumeKg += groupVolumeKg(group)

                    if (inRepRangeWindow) {
                        when (val reps = group.reps) {
                            is RepsSpec.Uniform -> {
                                when {
                                    reps.reps in 1..5 -> strengthSets += setsCount
                                    reps.reps in 6..12 -> hypertrophySets += setsCount
                                    reps.reps > 12 -> enduranceSets += setsCount
                                }
                            }
                            is RepsSpec.PerSet -> {
                                for (count in reps.counts) {
                                    when {
                                        count in 1..5 -> strengthSets += 1
                                        count in 6..12 -> hypertrophySets += 1
                                        count > 12 -> enduranceSets += 1
                                    }
                                }
                            }
                        }
                    }
                }

                if (exerciseSets <= 0) continue

                recordTotalSets += exerciseSets
                monthAcc.totalVolumeKg += exerciseVolumeKg
                monthAcc.totalEffectiveSets += exerciseSets

                if (inWeeklyWave) {
                    weeklySetsByWeekStart[weekStart] = (weeklySetsByWeekStart[weekStart] ?: 0) + exerciseSets
                }
                if (!localDate.isAfter(today)) {
                    allWeeklySetsByWeekStart[weekStart] = (allWeeklySetsByWeekStart[weekStart] ?: 0) + exerciseSets
                }

                val category = AnalysisMuscleCategory.fromMuscleGroup(resolved.primaryMuscle)
                if (!localDate.isAfter(today)) {
                    val previousLast = lastTrainedDateByCategory[category]
                    if (previousLast == null || localDate.isAfter(previousLast)) {
                        lastTrainedDateByCategory[category] = localDate
                    }
                }

                if (inMuscleWindow) {
                    recent7DayCategorySets[category] = (recent7DayCategorySets[category] ?: 0) + exerciseSets
                    when (resolved.primaryMuscle) {
                        MuscleGroup.CHEST,
                        MuscleGroup.SHOULDERS,
                        MuscleGroup.TRICEPS,
                        -> recent7DayPushSets += exerciseSets

                        MuscleGroup.BACK,
                        MuscleGroup.BICEPS,
                        -> recent7DayPullSets += exerciseSets

                        else -> Unit
                    }
                }
            }

            if (recordTotalSets > 0 && !localDate.isAfter(today)) {
                dailySetsByDate[localDate] = (dailySetsByDate[localDate] ?: 0) + recordTotalSets
            }
        }

        val timelines = buildExerciseTimelines(trainingRecords, lookup)

        val coreLifts = computeCoreLifts(
            timelines = timelines,
            today = today,
            pinnedCoreLiftKeys = pinnedCoreLiftKeys,
        )

        val muscleStimulus = AnalysisMuscleCategory.CORE_FIVE
            .map { category ->
                val sets = recent7DayCategorySets[category] ?: 0
                val lastDate = lastTrainedDateByCategory[category]
                val daysSince = lastDate?.let {
                    ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0)
                }
                val zone = when {
                    sets < SWEET_SPOT_MIN_SETS -> MuscleVolumeZone.LOW
                    sets <= SWEET_SPOT_MAX_SETS -> MuscleVolumeZone.SWEET_SPOT
                    else -> MuscleVolumeZone.HIGH
                }
                val isOverdue = daysSince != null && daysSince > NEGLECTED_DAYS_THRESHOLD
                MuscleStimulusItem(
                    category = category,
                    effectiveSets = sets,
                    daysSinceLastTrained = daysSince,
                    zone = zone,
                    isOverdue = isOverdue,
                )
            }
            .sortedWith(
                compareByDescending<MuscleStimulusItem> { it.effectiveSets }
                    .thenBy { AnalysisMuscleCategory.CORE_FIVE.indexOf(it.category) },
            )

        val pushPullBalance = computePushPullBalance(recent7DayPushSets, recent7DayPullSets)

        val weeklyLoadWave = computeWeeklyLoadWave(
            currentWeekStart = currentWeekStart,
            weeklySetsByWeekStart = weeklySetsByWeekStart,
            targetSets = coercedTargetSets,
        )

        val coachDiagnosis = computeCoachDiagnosis(
            coreLifts = coreLifts,
            muscleStimulus = muscleStimulus,
            pushPullBalance = pushPullBalance,
            weeklyLoadWave = weeklyLoadWave,
            today = today,
        )

        val trainingRhythm = computeTrainingRhythm(
            today = today,
            currentWeekStart = currentWeekStart,
            dailySetsByDate = dailySetsByDate,
            allWeeklySetsByWeekStart = allWeeklySetsByWeekStart,
            targetSets = coercedTargetSets,
        )

        val repRangeProfile = computeRepRangeProfile(
            strengthSets = strengthSets,
            hypertrophySets = hypertrophySets,
            enduranceSets = enduranceSets,
        )

        val prCountByMonth = HashMap<YearMonth, Int>()
        for (timeline in timelines.values) {
            val monthsWithBreakthrough = timeline.breakthroughs
                .map { YearMonth.from(LocalDate.parse(it.date.iso)) }
                .distinct()
            for (ym in monthsWithBreakthrough) {
                prCountByMonth[ym] = (prCountByMonth[ym] ?: 0) + 1
            }
        }

        val recentPrs = timelines.values
            .mapNotNull { timeline ->
                timeline.breakthroughs
                    .filter { pr ->
                        val prDate = LocalDate.parse(pr.date.iso)
                        !prDate.isBefore(recentPrWindowStart) && !prDate.isAfter(today)
                    }
                    .maxWithOrNull(
                        compareBy<PrBreakthroughItem> { it.date }
                            .thenBy { if (it.bestSet.axis == basisToAxis(timeline.dominantBasis)) 1 else 0 },
                    )
            }
            .sortedWith(
                compareByDescending<PrBreakthroughItem> { it.date }
                    .thenBy { it.exerciseName },
            )

        val monthlyArchive = monthlyAccumulators.entries
            .map { (ym, acc) ->
                MonthlyTonnageItem(
                    yearMonth = ym,
                    totalVolumeKg = acc.totalVolumeKg,
                    trainingDays = acc.trainingDates.size,
                    totalEffectiveSets = acc.totalEffectiveSets,
                    prBreakthroughCount = prCountByMonth[ym] ?: 0,
                )
            }
            .sortedByDescending { it.yearMonth }

        val currentMonthTonnage = monthlyArchive.firstOrNull { it.yearMonth == currentMonth }
            ?: MonthlyTonnageItem(
                yearMonth = currentMonth,
                totalVolumeKg = 0.0,
                trainingDays = 0,
                totalEffectiveSets = 0,
                prBreakthroughCount = prCountByMonth[currentMonth] ?: 0,
            )

        val previousMonthVolumeKg = monthlyAccumulators[currentMonth.minusMonths(1)]?.totalVolumeKg
        val currentMonthTonnageDeltaPercent = if (
            previousMonthVolumeKg != null &&
            previousMonthVolumeKg > WEIGHT_EPSILON &&
            currentMonthTonnage.totalVolumeKg > WEIGHT_EPSILON
        ) {
            ((currentMonthTonnage.totalVolumeKg - previousMonthVolumeKg) / previousMonthVolumeKg) * 100.0
        } else {
            null
        }

        val exerciseLibrary = buildExerciseLibraryStats(
            timelines = timelines,
            recentPrMonth = currentMonth,
        )

        return AnalysisDashboardStats(
            diagnosis = DiagnosisTabStats(
                coachDiagnosis = coachDiagnosis,
                coreLifts = coreLifts,
                muscleStimulus = muscleStimulus,
                pushPullBalance = pushPullBalance,
                weeklyLoadWave = weeklyLoadWave,
            ),
            profileArchive = ProfileArchiveTabStats(
                trainingRhythm = trainingRhythm,
                repRangeProfile = repRangeProfile,
                currentMonth = currentMonth,
                recentPrs = recentPrs,
                totalExerciseCount = exerciseLibrary.items.size,
                currentMonthTonnage = currentMonthTonnage,
                currentMonthTonnageDeltaPercent = currentMonthTonnageDeltaPercent,
                monthlyArchive = monthlyArchive,
            ),
            exerciseLibrary = exerciseLibrary,
        )
    }

    fun computeMonthlyArchive(
        records: List<ParsedDiaryRecord>,
        catalog: List<ExerciseDefinition>,
    ): List<MonthlyTonnageItem> {
        val lookup = buildCatalogLookup(catalog)
        val trainingRecords = records
            .filter { isTrainingRecord(it) }
            .sortedBy { it.date }
        val monthlyAccumulators = HashMap<YearMonth, MonthlyAccumulator>()

        for (record in trainingRecords) {
            val localDate = LocalDate.parse(record.date.iso)
            val yearMonth = YearMonth.from(localDate)
            val monthAcc = monthlyAccumulators.getOrPut(yearMonth) { MonthlyAccumulator() }
            monthAcc.trainingDates.add(localDate)
            for (exercise in record.exercises) {
                val resolved = resolveExercise(exercise.rawName, lookup) ?: continue
                for (rawGroup in exercise.groups) {
                    val group = resolveEffectiveGroup(rawGroup, resolved.defaultBasis)
                    val setsCount = effectiveSetCount(group)
                    if (setsCount <= 0) continue
                    monthAcc.totalVolumeKg += groupVolumeKg(group)
                    monthAcc.totalEffectiveSets += setsCount
                }
            }
        }

        val timelines = buildExerciseTimelines(trainingRecords, lookup)
        val prCountByMonth = HashMap<YearMonth, Int>()
        for (timeline in timelines.values) {
            val monthsWithBreakthrough = timeline.breakthroughs
                .map { YearMonth.from(LocalDate.parse(it.date.iso)) }
                .distinct()
            for (ym in monthsWithBreakthrough) {
                prCountByMonth[ym] = (prCountByMonth[ym] ?: 0) + 1
            }
        }

        return monthlyAccumulators.entries
            .map { (ym, acc) ->
                MonthlyTonnageItem(
                    yearMonth = ym,
                    totalVolumeKg = acc.totalVolumeKg,
                    trainingDays = acc.trainingDates.size,
                    totalEffectiveSets = acc.totalEffectiveSets,
                    prBreakthroughCount = prCountByMonth[ym] ?: 0,
                )
            }
            .sortedByDescending { it.yearMonth }
    }

    fun computeExerciseLibrary(
        records: List<ParsedDiaryRecord>,
        catalog: List<ExerciseDefinition>,
        recentPrMonth: YearMonth = YearMonth.now(),
    ): ExerciseLibraryStats {
        val lookup = buildCatalogLookup(catalog)
        val trainingRecords = records
            .filter { isTrainingRecord(it) }
            .sortedBy { it.date }
        val timelines = buildExerciseTimelines(trainingRecords, lookup)
        return buildExerciseLibraryStats(timelines, recentPrMonth)
    }

    fun computeExerciseHistory(
        records: List<ParsedDiaryRecord>,
        catalog: List<ExerciseDefinition>,
        exerciseKey: String,
        range: ExerciseHistoryRange = ExerciseHistoryRange.ALL,
        today: LocalDate = LocalDate.now(),
        templates: List<TrainingTemplate> = emptyList(),
    ): ExerciseHistoryStats? {
        val lookup = buildCatalogLookup(catalog)
        val trainingRecords = records
            .filter { isTrainingRecord(it) }
            .sortedBy { it.date }

        val timelines = buildExerciseTimelines(
            sortedTrainingRecords = trainingRecords,
            lookup = lookup,
            targetExerciseKey = exerciseKey,
        )
        val timeline = timelines[exerciseKey] ?: return null
        val lastSession = timeline.sessions.lastOrNull() ?: return null

        val dominantAxis = basisToAxis(timeline.dominantBasis)
        val bestPr = selectBestPr(timeline.bestByAxis, dominantAxis)
        val estimated1RmKg = timeline.bestEstimated1RmByAxis[dominantAxis]
            ?: bestPr?.estimated1RmKg

        val cutoffDate = rangeCutoffDate(range, today)
        val filteredSessions = if (cutoffDate == null) {
            timeline.sessions
        } else {
            timeline.sessions.filter { !it.localDate.isBefore(cutoffDate) }
        }

        val points = filteredSessions.map { session ->
            val breakthroughs = timeline.breakthroughsByDate[session.date].orEmpty()
            val isPr = breakthroughs.isNotEmpty()
            val dayBest = selectDayBest(
                dayAxes = timeline.dayBestByDate[session.date].orEmpty(),
                preferredAxis = dominantAxis,
            )
            ExerciseHistoryPoint(
                date = session.date,
                maxWeightKg = dayBest?.displayWeightKg,
                sessionVolumeKg = session.volumeKg,
                isPr = isPr,
            )
        }

        val historyRecords = filteredSessions
            .asReversed()
            .map { session ->
                val breakthroughs = timeline.breakthroughsByDate[session.date].orEmpty()
                val isPr = breakthroughs.isNotEmpty()
                val bestSet = if (isPr) {
                    (breakthroughs.firstOrNull { it.axis == dominantAxis } ?: breakthroughs.first())
                        .toBestSetPerformance()
                } else {
                    selectDayBest(
                        dayAxes = timeline.dayBestByDate[session.date].orEmpty(),
                        preferredAxis = dominantAxis,
                    )?.toBestSetPerformance()
                }
                val focusLabel = session.focusTag?.let { tag ->
                    templates.findByTag(tag)?.name ?: tag
                }
                val noteSummary = session.note
                    .lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() }

                ExerciseHistoryRecord(
                    date = session.date,
                    focusLabel = focusLabel,
                    noteSummary = noteSummary,
                    groups = session.groups,
                    sessionVolumeKg = session.volumeKg,
                    isPr = isPr,
                    bestSet = bestSet,
                )
            }

        return ExerciseHistoryStats(
            exerciseKey = timeline.resolved.exerciseKey,
            exerciseId = timeline.resolved.exerciseId,
            name = timeline.resolved.name,
            primaryMuscle = timeline.resolved.primaryMuscle,
            dominantBasis = timeline.dominantBasis,
            lastDate = lastSession.date,
            totalSessions = timeline.sessions.size,
            bestPr = bestPr,
            estimated1RmKg = estimated1RmKg,
            lastSessionVolumeKg = lastSession.volumeKg,
            points = points,
            records = historyRecords,
        )
    }

    private fun computeCoreLifts(
        timelines: Map<String, ExerciseTimeline>,
        today: LocalDate,
        pinnedCoreLiftKeys: List<String>,
    ): List<CoreLiftTrendCard> {
        val windowStart = today.minusDays(CORE_LIFT_WINDOW_DAYS - 1)

        data class EligibleLift(
            val timeline: ExerciseTimeline,
            val points: List<CoreLiftPoint>,
            val recentSets: Int,
            val lastDate: LocalDate,
            val pinnedRank: Int,
            val priorityRank: Int,
        )

        val pinnedIndex = pinnedCoreLiftKeys.withIndex().associate { it.value to it.index }
        val priorityIndex = PRIORITY_CORE_LIFT_IDS.withIndex().associate { it.value to it.index }

        val eligible = timelines.values.mapNotNull { timeline ->
            if (timeline.dominantBasis != WeightBasis.TOTAL && timeline.dominantBasis != WeightBasis.PER_SIDE) {
                return@mapNotNull null
            }
            val dominantAxis = basisToAxis(timeline.dominantBasis)
            val points = ArrayList<CoreLiftPoint>()
            var recentSets = 0
            var lastDate: LocalDate? = null

            for (session in timeline.sessions) {
                if (session.localDate.isBefore(windowStart) || session.localDate.isAfter(today)) continue
                val e1rm = timeline.dayBestEstimated1RmByDate[session.date]?.get(dominantAxis) ?: continue
                points.add(CoreLiftPoint(date = session.date, estimated1RmKg = e1rm))
                recentSets += session.effectiveSets
                lastDate = session.localDate
            }

            if (points.isEmpty() || lastDate == null) return@mapNotNull null

            val pinnedRank = pinnedIndex[timeline.resolved.exerciseKey] ?: Int.MAX_VALUE
            val priorityRank = timeline.resolved.exerciseId?.value?.let { priorityIndex[it] } ?: Int.MAX_VALUE

            EligibleLift(
                timeline = timeline,
                points = points,
                recentSets = recentSets,
                lastDate = lastDate,
                pinnedRank = pinnedRank,
                priorityRank = priorityRank,
            )
        }

        return eligible
            .sortedWith(
                compareBy<EligibleLift> { it.pinnedRank }
                    .thenBy { it.priorityRank }
                    .thenByDescending { it.points.size }
                    .thenByDescending { it.recentSets }
                    .thenByDescending { it.lastDate }
                    .thenBy { it.timeline.resolved.name },
            )
            .take(CORE_LIFT_MAX_COUNT)
            .map { lift ->
                val latest = lift.points.last().estimated1RmKg
                val deltaPercent = if (lift.points.size >= 2) {
                    val first = lift.points.first().estimated1RmKg
                    if (first > WEIGHT_EPSILON) ((latest - first) / first) * 100.0 else null
                } else {
                    null
                }
                val direction = when {
                    deltaPercent == null -> LiftTrendDirection.FLAT
                    deltaPercent >= TREND_FLAT_THRESHOLD_PERCENT -> LiftTrendDirection.UP
                    deltaPercent <= -TREND_FLAT_THRESHOLD_PERCENT -> LiftTrendDirection.DOWN
                    else -> LiftTrendDirection.FLAT
                }
                CoreLiftTrendCard(
                    exerciseKey = lift.timeline.resolved.exerciseKey,
                    exerciseId = lift.timeline.resolved.exerciseId,
                    name = lift.timeline.resolved.name,
                    latestEstimated1RmKg = latest,
                    deltaPercent = deltaPercent,
                    trendDirection = direction,
                    points = lift.points,
                )
            }
    }

    private fun computeWeeklyLoadWave(
        currentWeekStart: LocalDate,
        weeklySetsByWeekStart: Map<LocalDate, Int>,
        targetSets: Int,
    ): WeeklyLoadWaveStats {
        val weeks = (WEEKLY_WAVE_COUNT - 1 downTo 0).map { offset ->
            val start = currentWeekStart.minusWeeks(offset.toLong())
            val sets = weeklySetsByWeekStart[start] ?: 0
            WeeklyLoadBar(
                weekStart = start,
                effectiveSets = sets,
                isCurrentWeek = offset == 0,
                meetsTarget = sets >= targetSets,
            )
        }

        var streak = 0
        val startIndex = if (weeks.last().meetsTarget) weeks.lastIndex else weeks.lastIndex - 1
        for (i in startIndex downTo 0) {
            if (weeks[i].meetsTarget) {
                streak += 1
            } else {
                break
            }
        }

        return WeeklyLoadWaveStats(
            targetSets = targetSets,
            consecutiveTargetWeeks = streak,
            weeks = weeks,
        )
    }

    private fun computeCoachDiagnosis(
        coreLifts: List<CoreLiftTrendCard>,
        muscleStimulus: List<MuscleStimulusItem>,
        pushPullBalance: PushPullBalance,
        weeklyLoadWave: WeeklyLoadWaveStats,
        today: LocalDate,
    ): CoachDiagnosis {
        val totalRecent7DaySets = muscleStimulus.sumOf { it.effectiveSets }
        if (totalRecent7DaySets == 0 && coreLifts.isEmpty()) {
            return CoachDiagnosis(
                headline = CoachHeadline.NO_RECENT_DATA,
                advice = null,
            )
        }

        val upCount = coreLifts.count { it.trendDirection == LiftTrendDirection.UP }
        val downCount = coreLifts.count { it.trendDirection == LiftTrendDirection.DOWN }
        val currentWeek = weeklyLoadWave.weeks.lastOrNull()
        val currentWeekSets = currentWeek?.effectiveSets ?: 0
        val dayOfWeekIndex = today.dayOfWeek.value
        val expectedSetsByToday = (weeklyLoadWave.targetSets * dayOfWeekIndex) / 7.0
        val weeklyOnTrack = currentWeek?.meetsTarget == true ||
            weeklyLoadWave.consecutiveTargetWeeks >= 2 ||
            currentWeekSets >= expectedSetsByToday * 0.85

        val headline = when {
            weeklyOnTrack && upCount >= 2 && downCount == 0 -> CoachHeadline.PROGRESSION_STRONG
            upCount >= 2 && downCount == 0 -> CoachHeadline.LIFT_TRENDING_UP
            weeklyOnTrack -> CoachHeadline.WEEKLY_VOLUME_ON_TRACK
            dayOfWeekIndex >= 4 && currentWeekSets < expectedSetsByToday * 0.6 -> CoachHeadline.VOLUME_LOW
            else -> CoachHeadline.STEADY
        }

        val neglectedMuscle = muscleStimulus
            .filter { it.isOverdue || (it.effectiveSets == 0 && it.daysSinceLastTrained != null) }
            .maxWithOrNull(
                compareBy<MuscleStimulusItem> { it.daysSinceLastTrained ?: -1 }
                    .thenBy { -it.effectiveSets },
            )

        val advice: CoachActionAdvice? = when {
            neglectedMuscle != null -> CoachActionAdvice.NeglectedMuscle(
                category = neglectedMuscle.category,
                daysSinceLastTrained = neglectedMuscle.daysSinceLastTrained,
            )
            pushPullBalance == PushPullBalance.PUSH_HEAVY || pushPullBalance == PushPullBalance.PULL_HEAVY -> {
                CoachActionAdvice.PushPullImbalance(balance = pushPullBalance)
            }
            else -> {
                val lowestBelowSweetSpot = muscleStimulus
                    .filter { it.zone == MuscleVolumeZone.LOW }
                    .minWithOrNull(
                        compareBy<MuscleStimulusItem> { it.effectiveSets }
                            .thenBy { AnalysisMuscleCategory.CORE_FIVE.indexOf(it.category) },
                    )
                lowestBelowSweetSpot?.let {
                    CoachActionAdvice.BelowSweetSpot(
                        category = it.category,
                        effectiveSets = it.effectiveSets,
                    )
                }
            }
        }

        return CoachDiagnosis(
            headline = headline,
            advice = advice,
        )
    }

    private fun computeTrainingRhythm(
        today: LocalDate,
        currentWeekStart: LocalDate,
        dailySetsByDate: Map<LocalDate, Int>,
        allWeeklySetsByWeekStart: Map<LocalDate, Int>,
        targetSets: Int,
    ): TrainingRhythmStats {
        val totalTrainingDays = dailySetsByDate.size
        val windowStart90d = today.minusDays(RHYTHM_AVG_WINDOW_DAYS - 1)
        val daysIn90d = dailySetsByDate.keys.count { !it.isBefore(windowStart90d) && !it.isAfter(today) }
        val weeklyAverage90d = daysIn90d / (RHYTHM_AVG_WINDOW_DAYS.toDouble() / 7.0)

        var bestStreak = 0
        if (allWeeklySetsByWeekStart.isNotEmpty()) {
            val sortedWeeks = allWeeklySetsByWeekStart.keys.sorted()
            var currentStreak = 0
            var previousTargetWeek: LocalDate? = null
            for (weekStart in sortedWeeks) {
                val sets = allWeeklySetsByWeekStart[weekStart] ?: 0
                if (sets >= targetSets) {
                    currentStreak = if (previousTargetWeek != null && previousTargetWeek.plusWeeks(1) == weekStart) {
                        currentStreak + 1
                    } else {
                        1
                    }
                    previousTargetWeek = weekStart
                    if (currentStreak > bestStreak) {
                        bestStreak = currentStreak
                    }
                } else {
                    currentStreak = 0
                    previousTargetWeek = null
                }
            }
        }

        val heatmapStartWeek = currentWeekStart.minusWeeks((RHYTHM_HEATMAP_WEEKS - 1).toLong())
        val heatmapLevels = ArrayList<Int>(RHYTHM_HEATMAP_WEEKS * 7)
        for (col in 0 until RHYTHM_HEATMAP_WEEKS) {
            val weekStart = heatmapStartWeek.plusWeeks(col.toLong())
            for (row in 0 until 7) {
                val date = weekStart.plusDays(row.toLong())
                val sets = if (date.isAfter(today)) 0 else (dailySetsByDate[date] ?: 0)
                val level = when {
                    sets <= 0 -> 0
                    sets <= 6 -> 1
                    sets <= 12 -> 2
                    sets <= 18 -> 3
                    else -> 4
                }
                heatmapLevels.add(level)
            }
        }

        val status = when {
            totalTrainingDays == 0 || daysIn90d == 0 -> TrainingRhythmStatus.NO_DATA
            weeklyAverage90d >= 3.0 -> TrainingRhythmStatus.CONSISTENT
            weeklyAverage90d >= 1.5 -> TrainingRhythmStatus.BUILDING
            else -> TrainingRhythmStatus.IRREGULAR
        }

        return TrainingRhythmStats(
            status = status,
            weeklyAverage90d = weeklyAverage90d,
            bestTargetStreakWeeks = bestStreak,
            totalTrainingDays = totalTrainingDays,
            heatmapLevels = heatmapLevels,
        )
    }

    private fun computeRepRangeProfile(
        strengthSets: Int,
        hypertrophySets: Int,
        enduranceSets: Int,
    ): RepRangeProfileStats {
        val total = strengthSets + hypertrophySets + enduranceSets
        if (total <= 0) {
            return RepRangeProfileStats(
                totalSets = 0,
                strengthSets = 0,
                hypertrophySets = 0,
                enduranceSets = 0,
                strengthPercent = 0,
                hypertrophyPercent = 0,
                endurancePercent = 0,
                focus = RepRangeFocus.NONE,
            )
        }

        val rawPercents = doubleArrayOf(
            strengthSets * 100.0 / total,
            hypertrophySets * 100.0 / total,
            enduranceSets * 100.0 / total,
        )
        val floored = IntArray(3) { floor(rawPercents[it]).toInt() }
        var remainder = 100 - floored.sum()
        val order = (0..2).sortedByDescending { rawPercents[it] - floored[it] }
        for (idx in order) {
            if (remainder <= 0) break
            floored[idx] += 1
            remainder -= 1
        }

        val strengthPct = floored[0]
        val hypertrophyPct = floored[1]
        val endurancePct = floored[2]
        val focus = when {
            hypertrophyPct >= 40 && hypertrophyPct > strengthPct && hypertrophyPct > endurancePct -> RepRangeFocus.HYPERTROPHY
            strengthPct >= 40 && strengthPct > hypertrophyPct && strengthPct > endurancePct -> RepRangeFocus.STRENGTH
            endurancePct >= 40 && endurancePct > strengthPct && endurancePct > hypertrophyPct -> RepRangeFocus.ENDURANCE
            else -> RepRangeFocus.BALANCED
        }

        return RepRangeProfileStats(
            totalSets = total,
            strengthSets = strengthSets,
            hypertrophySets = hypertrophySets,
            enduranceSets = enduranceSets,
            strengthPercent = strengthPct,
            hypertrophyPercent = hypertrophyPct,
            endurancePercent = endurancePct,
            focus = focus,
        )
    }

    private fun buildExerciseLibraryStats(
        timelines: Map<String, ExerciseTimeline>,
        recentPrMonth: YearMonth,
    ): ExerciseLibraryStats {
        val items = timelines.values.mapNotNull { timeline ->
            val lastSession = timeline.sessions.lastOrNull() ?: return@mapNotNull null
            val dominantAxis = basisToAxis(timeline.dominantBasis)
            val bestPr = selectBestPr(timeline.bestByAxis, dominantAxis)

            val lastDayBest = selectDayBest(
                dayAxes = timeline.dayBestByDate[lastSession.date].orEmpty(),
                preferredAxis = dominantAxis,
            )
            val lastBasis = lastDayBest?.originalBasis
                ?: lastSession.groups.firstOrNull()?.let { loadToBasis(it.load) }
                ?: timeline.resolved.defaultBasis
            val lastDisplayWeightKg = lastDayBest?.displayWeightKg
            val lastSetsSummary = buildSetsSummary(lastSession.groups)

            val isRecentPr = timeline.breakthroughs.any {
                YearMonth.from(LocalDate.parse(it.date.iso)) == recentPrMonth
            }

            ExerciseLibraryItem(
                exerciseKey = timeline.resolved.exerciseKey,
                exerciseId = timeline.resolved.exerciseId,
                name = timeline.resolved.name,
                aliases = timeline.resolved.aliases,
                primaryMuscle = timeline.resolved.primaryMuscle,
                category = AnalysisMuscleCategory.fromMuscleGroup(timeline.resolved.primaryMuscle),
                lastDate = lastSession.date,
                lastBasis = lastBasis,
                lastDisplayWeightKg = lastDisplayWeightKg,
                lastSetsSummary = lastSetsSummary,
                bestPr = bestPr,
                isRecentPr = isRecentPr,
            )
        }.sortedWith(
            compareByDescending<ExerciseLibraryItem> { it.lastDate }
                .thenBy { it.name },
        )

        val presentMuscles = items
            .mapNotNull { it.primaryMuscle }
            .sortedBy { it.ordinal }
            .distinctBy { AnalysisMuscleCategory.fromMuscleGroup(it) }
            .filter { AnalysisMuscleCategory.fromMuscleGroup(it) != AnalysisMuscleCategory.OTHER }
        val hasUnclassified = items.any { it.category == AnalysisMuscleCategory.OTHER }
        val availableMuscles: List<MuscleGroup?> = if (hasUnclassified) {
            presentMuscles + null
        } else {
            presentMuscles
        }

        return ExerciseLibraryStats(
            availableMuscles = availableMuscles,
            items = items,
        )
    }

    private fun buildCatalogLookup(catalog: List<ExerciseDefinition>): Map<String, ExerciseDefinition> {
        val map = LinkedHashMap<String, ExerciseDefinition>(catalog.size * 2)
        for (def in catalog) {
            val canonicalKey = normalizeLookupKey(def.canonicalName)
            if (canonicalKey.isNotEmpty()) {
                map.putIfAbsent(canonicalKey, def)
            }
        }
        for (def in catalog) {
            for (alias in def.aliases) {
                val aliasKey = normalizeLookupKey(alias)
                if (aliasKey.isNotEmpty()) {
                    map.putIfAbsent(aliasKey, def)
                }
            }
        }
        return map
    }

    private fun resolveExercise(
        rawName: String,
        lookup: Map<String, ExerciseDefinition>,
    ): ResolvedExercise? {
        val lookupKey = normalizeLookupKey(rawName)
        if (lookupKey.isEmpty()) return null
        val matched = lookup[lookupKey]
        return if (matched != null) {
            ResolvedExercise(
                exerciseKey = matched.id.value,
                exerciseId = matched.id,
                name = matched.canonicalName,
                aliases = matched.aliases,
                primaryMuscle = matched.primaryMuscle,
                defaultBasis = matched.defaultBasis,
            )
        } else {
            ResolvedExercise(
                exerciseKey = "unmatched:$lookupKey",
                exerciseId = null,
                name = rawName.trim(),
                aliases = emptyList(),
                primaryMuscle = null,
                defaultBasis = WeightBasis.TOTAL,
            )
        }
    }

    private fun resolveEffectiveGroup(
        group: SetGroup,
        defaultBasis: WeightBasis,
    ): SetGroup {
        val load = group.load
        if (load is Load.Weighted &&
            !load.explicitTotal &&
            load.basis == WeightBasis.TOTAL &&
            defaultBasis == WeightBasis.PER_SIDE
        ) {
            return group.copy(load = load.copy(basis = WeightBasis.PER_SIDE))
        }
        return group
    }

    private fun buildExerciseTimelines(
        sortedTrainingRecords: List<ParsedDiaryRecord>,
        lookup: Map<String, ExerciseDefinition>,
        targetExerciseKey: String? = null,
    ): Map<String, ExerciseTimeline> {
        val resolvedByKey = LinkedHashMap<String, ResolvedExercise>()
        val sessionsByKey = LinkedHashMap<String, LinkedHashMap<DiaryDate, MutableList<SetGroup>>>()
        val recordMetaByDate = HashMap<DiaryDate, ParsedDiaryRecord>()

        for (record in sortedTrainingRecords) {
            recordMetaByDate[record.date] = record
            for (exercise in record.exercises) {
                if (exercise.groups.none { effectiveSetCount(it) > 0 }) continue
                val resolved = resolveExercise(exercise.rawName, lookup) ?: continue
                if (targetExerciseKey != null && resolved.exerciseKey != targetExerciseKey) continue
                resolvedByKey.putIfAbsent(resolved.exerciseKey, resolved)
                val byDate = sessionsByKey.getOrPut(resolved.exerciseKey) { LinkedHashMap() }
                val groupList = byDate.getOrPut(record.date) { mutableListOf() }
                groupList.addAll(
                    exercise.groups.map { resolveEffectiveGroup(it, resolved.defaultBasis) },
                )
            }
        }

        val timelines = LinkedHashMap<String, ExerciseTimeline>(resolvedByKey.size)

        for ((exerciseKey, resolved) in resolvedByKey) {
            val byDate = sessionsByKey[exerciseKey] ?: continue
            val sessions = ArrayList<ExerciseSession>(byDate.size)
            val bestByAxis = LinkedHashMap<PrAxis, CandidateSet>()
            val dayBestByDate = LinkedHashMap<DiaryDate, Map<PrAxis, CandidateSet>>()
            val dayBestEstimated1RmByDate = LinkedHashMap<DiaryDate, Map<PrAxis, Double>>()
            val breakthroughsByDate = LinkedHashMap<DiaryDate, List<CandidateSet>>()
            val breakthroughs = mutableListOf<PrBreakthroughItem>()
            val basisCounts = LinkedHashMap<WeightBasis, Int>()
            var lastSeenBasis: WeightBasis = resolved.defaultBasis
            val bestEstimated1RmByAxis = LinkedHashMap<PrAxis, Double>()

            val orderedDates = byDate.keys.sorted()
            for (date in orderedDates) {
                val groups = byDate[date].orEmpty()
                val record = recordMetaByDate[date]
                val localDate = LocalDate.parse(date.iso)
                val volumeKg = groups.sumOf { groupVolumeKg(it) }
                val effectiveSets = groups.sumOf { effectiveSetCount(it) }

                sessions.add(
                    ExerciseSession(
                        date = date,
                        localDate = localDate,
                        focusTag = record?.focus?.tag,
                        note = record?.note.orEmpty(),
                        groups = groups,
                        volumeKg = volumeKg,
                        effectiveSets = effectiveSets,
                    ),
                )

                val dayBestMap = LinkedHashMap<PrAxis, CandidateSet>()
                val dayBestE1RmMap = LinkedHashMap<PrAxis, Double>()
                for (group in groups) {
                    val setsCount = effectiveSetCount(group)
                    if (setsCount > 0) {
                        val basis = loadToBasis(group.load)
                        basisCounts[basis] = (basisCounts[basis] ?: 0) + setsCount
                        lastSeenBasis = basis
                    }
                    for (candidate in extractCandidates(date, group)) {
                        val candidate1Rm = candidate.estimated1RmKg
                        if (candidate1Rm != null) {
                            val currentMax = bestEstimated1RmByAxis[candidate.axis]
                            if (currentMax == null || candidate1Rm > currentMax) {
                                bestEstimated1RmByAxis[candidate.axis] = candidate1Rm
                            }
                            val dayMax = dayBestE1RmMap[candidate.axis]
                            if (dayMax == null || candidate1Rm > dayMax) {
                                dayBestE1RmMap[candidate.axis] = candidate1Rm
                            }
                        }
                        val existing = dayBestMap[candidate.axis]
                        if (existing == null || isStrictlyBetter(candidate, existing)) {
                            dayBestMap[candidate.axis] = candidate
                        }
                    }
                }
                dayBestByDate[date] = dayBestMap
                dayBestEstimated1RmByDate[date] = dayBestE1RmMap

                val dayBreakthroughs = mutableListOf<CandidateSet>()
                for ((axis, dayBest) in dayBestMap) {
                    val priorBest = bestByAxis[axis]
                    if (priorBest == null) {
                        bestByAxis[axis] = dayBest
                    } else if (isStrictlyBetter(dayBest, priorBest)) {
                        bestByAxis[axis] = dayBest
                        dayBreakthroughs.add(dayBest)
                        breakthroughs.add(
                            PrBreakthroughItem(
                                exerciseKey = resolved.exerciseKey,
                                exerciseId = resolved.exerciseId,
                                exerciseName = resolved.name,
                                date = date,
                                bestSet = dayBest.toBestSetPerformance(),
                            ),
                        )
                    }
                }
                if (dayBreakthroughs.isNotEmpty()) {
                    breakthroughsByDate[date] = dayBreakthroughs
                }
            }

            val dominantBasis = basisCounts.entries
                .maxWithOrNull(
                    compareBy<Map.Entry<WeightBasis, Int>> { it.value }
                        .thenBy { if (it.key == lastSeenBasis) 1 else 0 },
                )
                ?.key
                ?: resolved.defaultBasis

            timelines[exerciseKey] = ExerciseTimeline(
                resolved = resolved,
                sessions = sessions,
                bestByAxis = bestByAxis,
                dayBestByDate = dayBestByDate,
                dayBestEstimated1RmByDate = dayBestEstimated1RmByDate,
                breakthroughsByDate = breakthroughsByDate,
                breakthroughs = breakthroughs,
                dominantBasis = dominantBasis,
                bestEstimated1RmByAxis = bestEstimated1RmByAxis,
            )
        }

        return timelines
    }

    private fun extractCandidates(date: DiaryDate, group: SetGroup): List<CandidateSet> {
        val repsList: List<Int> = when (val reps = group.reps) {
            is RepsSpec.Uniform -> {
                if (group.sets > 0 && reps.reps > 0) listOf(reps.reps) else emptyList()
            }

            is RepsSpec.PerSet -> reps.counts.filter { it > 0 }
        }
        if (repsList.isEmpty()) return emptyList()

        val originalBasis = loadToBasis(group.load)
        val axis = basisToAxis(originalBasis)
        val displayWeightKg: Double?
        val comparisonWeightKg: Double

        when (val load = group.load) {
            Load.Bodyweight -> {
                displayWeightKg = null
                comparisonWeightKg = 0.0
            }

            is Load.Weighted -> {
                val kg = toKg(load.amount.coerceAtLeast(0.0), load.unit)
                if (load.basis == WeightBasis.BODYWEIGHT) {
                    displayWeightKg = null
                    comparisonWeightKg = 0.0
                } else {
                    displayWeightKg = kg
                    comparisonWeightKg = kg
                }
            }
        }

        return repsList.map { reps ->
            CandidateSet(
                date = date,
                axis = axis,
                originalBasis = originalBasis,
                displayWeightKg = displayWeightKg,
                comparisonWeightKg = comparisonWeightKg,
                reps = reps,
                estimated1RmKg = computeEstimated1Rm(axis, comparisonWeightKg, reps),
            )
        }
    }

    private fun isStrictlyBetter(candidate: CandidateSet, current: CandidateSet): Boolean {
        val diff = candidate.comparisonWeightKg - current.comparisonWeightKg
        return when (candidate.axis) {
            PrAxis.TOTAL,
            PrAxis.PER_SIDE,
            PrAxis.BODYWEIGHT_PROGRESSION,
            -> {
                when {
                    diff > WEIGHT_EPSILON -> true
                    abs(diff) <= WEIGHT_EPSILON -> candidate.reps > current.reps
                    else -> false
                }
            }

            PrAxis.ASSISTED -> {
                when {
                    diff < -WEIGHT_EPSILON -> true
                    abs(diff) <= WEIGHT_EPSILON -> candidate.reps > current.reps
                    else -> false
                }
            }
        }
    }

    private fun computeEstimated1Rm(axis: PrAxis, weightKg: Double, reps: Int): Double? {
        if (axis != PrAxis.TOTAL && axis != PrAxis.PER_SIDE) return null
        if (weightKg <= 0.0 || reps !in 1..15) return null
        return if (reps == 1) {
            weightKg
        } else {
            weightKg * (1.0 + reps / 30.0)
        }
    }

    private fun selectBestPr(
        bestByAxis: Map<PrAxis, CandidateSet>,
        preferredAxis: PrAxis,
    ): BestSetPerformance? {
        val chosen = bestByAxis[preferredAxis] ?: bestByAxis.values.firstOrNull()
        return chosen?.toBestSetPerformance()
    }

    private fun selectDayBest(
        dayAxes: Map<PrAxis, CandidateSet>,
        preferredAxis: PrAxis,
    ): CandidateSet? = dayAxes[preferredAxis] ?: dayAxes.values.firstOrNull()

    private fun computePushPullBalance(pushSets: Int, pullSets: Int): PushPullBalance {
        if (pushSets == 0 && pullSets == 0) return PushPullBalance.INSUFFICIENT_DATA
        if (pullSets == 0) return PushPullBalance.PUSH_HEAVY
        if (pushSets == 0) return PushPullBalance.PULL_HEAVY
        val ratio = pushSets.toDouble() / pullSets.toDouble()
        return when {
            ratio in PUSH_PULL_MIN_RATIO..PUSH_PULL_MAX_RATIO -> PushPullBalance.BALANCED
            ratio > PUSH_PULL_MAX_RATIO -> PushPullBalance.PUSH_HEAVY
            else -> PushPullBalance.PULL_HEAVY
        }
    }

    private fun rangeCutoffDate(range: ExerciseHistoryRange, today: LocalDate): LocalDate? = when (range) {
        ExerciseHistoryRange.WEEK -> today.minusDays(6)
        ExerciseHistoryRange.MONTH -> today.minusMonths(1)
        ExerciseHistoryRange.THREE_MONTHS -> today.minusMonths(3)
        ExerciseHistoryRange.ALL -> null
    }

    private fun isTrainingRecord(record: ParsedDiaryRecord): Boolean =
        !record.isRestDay && record.exercises.any { exercise ->
            exercise.groups.any { effectiveSetCount(it) > 0 }
        }

    private fun effectiveSetCount(group: SetGroup): Int = when (val reps = group.reps) {
        is RepsSpec.Uniform -> group.sets.coerceAtLeast(0)
        is RepsSpec.PerSet -> if (reps.counts.isNotEmpty()) reps.counts.size else group.sets.coerceAtLeast(0)
    }

    private fun totalReps(group: SetGroup): Int = when (val reps = group.reps) {
        is RepsSpec.Uniform -> group.sets.coerceAtLeast(0) * reps.reps.coerceAtLeast(0)
        is RepsSpec.PerSet -> reps.counts.sumOf { it.coerceAtLeast(0) }
    }

    private fun groupVolumeKg(group: SetGroup): Double {
        val repsTotal = totalReps(group)
        if (repsTotal <= 0) return 0.0
        return when (val load = group.load) {
            Load.Bodyweight -> 0.0
            is Load.Weighted -> {
                val weightKg = toKg(load.amount.coerceAtLeast(0.0), load.unit)
                when (load.basis) {
                    WeightBasis.TOTAL -> weightKg * repsTotal
                    WeightBasis.PER_SIDE -> weightKg * 2.0 * repsTotal
                    WeightBasis.ADDED -> weightKg * repsTotal
                    WeightBasis.BODYWEIGHT, WeightBasis.ASSISTED -> 0.0
                }
            }
        }
    }

    private fun toKg(amount: Double, unit: WeightUnit): Double = when (unit) {
        WeightUnit.KG -> amount
        WeightUnit.LB -> amount * LB_TO_KG
    }

    private fun loadToBasis(load: Load): WeightBasis = when (load) {
        Load.Bodyweight -> WeightBasis.BODYWEIGHT
        is Load.Weighted -> load.basis
    }

    private fun basisToAxis(basis: WeightBasis): PrAxis = when (basis) {
        WeightBasis.TOTAL -> PrAxis.TOTAL
        WeightBasis.PER_SIDE -> PrAxis.PER_SIDE
        WeightBasis.BODYWEIGHT, WeightBasis.ADDED -> PrAxis.BODYWEIGHT_PROGRESSION
        WeightBasis.ASSISTED -> PrAxis.ASSISTED
    }

    private fun buildSetsSummary(groups: List<SetGroup>): SetsSummary {
        val activeGroups = groups.filter { effectiveSetCount(it) > 0 }
        if (activeGroups.isEmpty()) return SetsSummary.Empty
        if (activeGroups.size == 1) {
            val single = activeGroups.first()
            return when (val reps = single.reps) {
                is RepsSpec.Uniform -> SetsSummary.Uniform(effectiveSetCount(single), reps.reps)
                is RepsSpec.PerSet -> SetsSummary.PerSet(reps.counts)
            }
        }
        val uniformReps = activeGroups.mapNotNull { group ->
            (group.reps as? RepsSpec.Uniform)?.reps
        }
        val totalSets = activeGroups.sumOf { effectiveSetCount(it) }
        if (uniformReps.size == activeGroups.size && uniformReps.distinct().size == 1) {
            return SetsSummary.Uniform(totalSets, uniformReps.first())
        }
        return SetsSummary.MixedTotal(totalSets)
    }
}
