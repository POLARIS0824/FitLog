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
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

object AnalysisEngine {

    private const val LB_TO_KG = 0.45359237
    private const val WEIGHT_EPSILON = 1e-6
    private const val PUSH_PULL_MIN_RATIO = 0.75
    private const val PUSH_PULL_MAX_RATIO = 1.33
    private const val MIN_WEEKLY_GOAL_DAYS = 1
    private const val MAX_WEEKLY_GOAL_DAYS = 7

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
        val breakthroughsByDate: Map<DiaryDate, List<CandidateSet>>,
        val breakthroughs: List<PrBreakthroughItem>,
        val dominantBasis: WeightBasis,
        val bestEstimated1RmByAxis: Map<PrAxis, Double>,
    )

    fun resolveWeekStart(
        selectedYearMonth: YearMonth,
        today: LocalDate = LocalDate.now(),
        weekStartOverride: LocalDate? = null,
    ): LocalDate {
        if (weekStartOverride != null) {
            return weekStartOverride.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        val anchorDate = if (selectedYearMonth == YearMonth.from(today)) {
            today
        } else {
            selectedYearMonth.atEndOfMonth()
        }
        return anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    fun computeOverview(
        records: List<ParsedDiaryRecord>,
        catalog: List<ExerciseDefinition>,
        selectedYearMonth: YearMonth,
        weeklyGoalDays: Int,
        today: LocalDate = LocalDate.now(),
        weekStartOverride: LocalDate? = null,
    ): MonthlyOverviewStats {
        val lookup = buildCatalogLookup(catalog)
        val trainingRecords = records
            .filter { isTrainingRecord(it) }
            .sortedBy { it.date }

        val trainingDates = HashSet<LocalDate>(trainingRecords.size)
        var monthlyVolumeKg = 0.0

        val weekStart = resolveWeekStart(selectedYearMonth, today, weekStartOverride)
        val weekEnd = weekStart.plusDays(6)

        val weeklyCategorySets = LinkedHashMap<AnalysisMuscleCategory, Int>()
        var weeklyPushSets = 0
        var weeklyPullSets = 0

        for (record in trainingRecords) {
            val localDate = LocalDate.parse(record.date.iso)
            trainingDates.add(localDate)

            val inSelectedMonth = YearMonth.from(localDate) == selectedYearMonth
            val inSelectedWeek = !localDate.isBefore(weekStart) && !localDate.isAfter(weekEnd)

            if (inSelectedMonth || inSelectedWeek) {
                for (exercise in record.exercises) {
                    val resolved = resolveExercise(exercise.rawName, lookup) ?: continue
                    if (inSelectedMonth) {
                        monthlyVolumeKg += exercise.groups.sumOf { groupVolumeKg(it) }
                    }
                    if (inSelectedWeek) {
                        val sets = exercise.groups.sumOf { effectiveSetCount(it) }
                        if (sets > 0) {
                            val category = AnalysisMuscleCategory.fromMuscleGroup(resolved.primaryMuscle)
                            weeklyCategorySets[category] = (weeklyCategorySets[category] ?: 0) + sets
                            when (resolved.primaryMuscle) {
                                MuscleGroup.CHEST,
                                MuscleGroup.SHOULDERS,
                                MuscleGroup.TRICEPS,
                                -> weeklyPushSets += sets

                                MuscleGroup.BACK,
                                MuscleGroup.BICEPS,
                                -> weeklyPullSets += sets

                                else -> Unit
                            }
                        }
                    }
                }
            }
        }

        val weekDates = (0L..6L).map { weekStart.plusDays(it) }
        val dayTrained = weekDates.map { it in trainingDates }
        val weeklyRhythm = WeeklyRhythmStats(
            weekStart = weekStart,
            completedDays = dayTrained.count { it },
            targetDays = weeklyGoalDays.coerceIn(MIN_WEEKLY_GOAL_DAYS, MAX_WEEKLY_GOAL_DAYS),
            dayTrained = dayTrained,
            todayIndex = weekDates.indexOf(today).takeIf { it >= 0 },
        )

        val maxWeeklySets = weeklyCategorySets.values.maxOrNull() ?: 0
        val weeklyMuscleSets = weeklyCategorySets.entries
            .filter { it.value > 0 }
            .sortedWith(
                compareByDescending<Map.Entry<AnalysisMuscleCategory, Int>> { it.value }
                    .thenBy { it.key.ordinal },
            )
            .map { (category, sets) ->
                MuscleGroupSetStat(
                    category = category,
                    effectiveSets = sets,
                    ratio = if (maxWeeklySets > 0) {
                        (sets.toFloat() / maxWeeklySets.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                )
            }

        val pushPullBalance = computePushPullBalance(weeklyPushSets, weeklyPullSets)

        val timelines = buildExerciseTimelines(trainingRecords, lookup)
        val recentPrs = timelines.values
            .mapNotNull { timeline ->
                timeline.breakthroughs
                    .filter { YearMonth.from(LocalDate.parse(it.date.iso)) == selectedYearMonth }
                    .maxWithOrNull(
                        compareBy<PrBreakthroughItem> { it.date }
                            .thenBy { if (it.bestSet.axis == basisToAxis(timeline.dominantBasis)) 1 else 0 },
                    )
            }
            .sortedWith(
                compareByDescending<PrBreakthroughItem> { it.date }
                    .thenBy { it.exerciseName },
            )

        val monthlyTrainingDays = trainingDates.count { YearMonth.from(it) == selectedYearMonth }

        return MonthlyOverviewStats(
            yearMonth = selectedYearMonth,
            totalVolumeKg = monthlyVolumeKg,
            trainingDays = monthlyTrainingDays,
            prBreakthroughCount = recentPrs.size,
            weeklyRhythm = weeklyRhythm,
            weeklyMuscleSets = weeklyMuscleSets,
            pushPullBalance = pushPullBalance,
            recentPrs = recentPrs,
        )
    }

    fun computeExerciseLibrary(
        records: List<ParsedDiaryRecord>,
        catalog: List<ExerciseDefinition>,
        selectedYearMonth: YearMonth,
    ): ExerciseLibraryStats {
        val lookup = buildCatalogLookup(catalog)
        val trainingRecords = records
            .filter { isTrainingRecord(it) }
            .sortedBy { it.date }

        val timelines = buildExerciseTimelines(trainingRecords, lookup)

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
            val lastSetsSummary = formatSetsSummary(lastSession.groups)

            val isRecentPr = timeline.breakthroughs.any {
                YearMonth.from(LocalDate.parse(it.date.iso)) == selectedYearMonth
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

        val presentMuscles = items.mapNotNull { it.primaryMuscle }.distinct().sortedBy { it.ordinal }
        val hasUnclassified = items.any { it.primaryMuscle == null }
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

        val timelines = buildExerciseTimelines(trainingRecords, lookup)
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

    private fun buildExerciseTimelines(
        sortedTrainingRecords: List<ParsedDiaryRecord>,
        lookup: Map<String, ExerciseDefinition>,
    ): Map<String, ExerciseTimeline> {
        val resolvedByKey = LinkedHashMap<String, ResolvedExercise>()
        val sessionsByKey = LinkedHashMap<String, LinkedHashMap<DiaryDate, MutableList<SetGroup>>>()
        val recordMetaByDate = HashMap<DiaryDate, ParsedDiaryRecord>()

        for (record in sortedTrainingRecords) {
            recordMetaByDate[record.date] = record
            for (exercise in record.exercises) {
                if (exercise.groups.none { effectiveSetCount(it) > 0 }) continue
                val resolved = resolveExercise(exercise.rawName, lookup) ?: continue
                resolvedByKey.putIfAbsent(resolved.exerciseKey, resolved)
                val byDate = sessionsByKey.getOrPut(resolved.exerciseKey) { LinkedHashMap() }
                val groupList = byDate.getOrPut(record.date) { mutableListOf() }
                groupList.addAll(exercise.groups)
            }
        }

        val timelines = LinkedHashMap<String, ExerciseTimeline>(resolvedByKey.size)

        for ((exerciseKey, resolved) in resolvedByKey) {
            val byDate = sessionsByKey[exerciseKey] ?: continue
            val sessions = ArrayList<ExerciseSession>(byDate.size)
            val bestByAxis = LinkedHashMap<PrAxis, CandidateSet>()
            val dayBestByDate = LinkedHashMap<DiaryDate, Map<PrAxis, CandidateSet>>()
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

                sessions.add(
                    ExerciseSession(
                        date = date,
                        localDate = localDate,
                        focusTag = record?.focus?.tag,
                        note = record?.note.orEmpty(),
                        groups = groups,
                        volumeKg = volumeKg,
                    ),
                )

                val dayBestMap = LinkedHashMap<PrAxis, CandidateSet>()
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
                        }
                        val existing = dayBestMap[candidate.axis]
                        if (existing == null || isStrictlyBetter(candidate, existing)) {
                            dayBestMap[candidate.axis] = candidate
                        }
                    }
                }
                dayBestByDate[date] = dayBestMap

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

    private fun formatSetsSummary(groups: List<SetGroup>): String {
        val activeGroups = groups.filter { effectiveSetCount(it) > 0 }
        if (activeGroups.isEmpty()) return ""
        if (activeGroups.size == 1) {
            val single = activeGroups.first()
            return when (val reps = single.reps) {
                is RepsSpec.Uniform -> "${effectiveSetCount(single)}×${reps.reps}"
                is RepsSpec.PerSet -> reps.counts.joinToString("/")
            }
        }
        val uniformReps = activeGroups.mapNotNull { group ->
            (group.reps as? RepsSpec.Uniform)?.reps
        }
        val totalSets = activeGroups.sumOf { effectiveSetCount(it) }
        if (uniformReps.size == activeGroups.size && uniformReps.distinct().size == 1) {
            return "${totalSets}×${uniformReps.first()}"
        }
        return "${totalSets}组"
    }
}
