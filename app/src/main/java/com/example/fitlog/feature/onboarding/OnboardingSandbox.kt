package com.example.fitlog.feature.onboarding

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.feature.today.api.EntryField
import com.example.fitlog.feature.today.api.formatField
import com.example.fitlog.feature.today.api.stepped
import com.example.fitlog.feature.today.api.withFieldBuffer
import com.example.fitlog.feature.today.api.withLoadMode

internal const val SANDBOX_BENCH_LOCAL_ID = "sandbox_bench"
internal const val SANDBOX_INCLINE_LOCAL_ID = "sandbox_incline"

internal fun defaultSandboxExercises(unit: WeightUnit): List<ExerciseEntry> = listOf(
    ExerciseEntry(
        localId = SANDBOX_BENCH_LOCAL_ID,
        exerciseId = ExerciseId("barbell_bench_press"),
        canonicalName = "平板杠铃卧推",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(50.0, unit, WeightBasis.TOTAL),
                sets = 2,
                reps = RepsSpec.Uniform(8),
            ),
            SetGroup(
                load = Load.Weighted(60.0, unit, WeightBasis.TOTAL),
                sets = 4,
                reps = RepsSpec.Uniform(8),
            ),
        ),
    ),
    ExerciseEntry(
        localId = SANDBOX_INCLINE_LOCAL_ID,
        exerciseId = ExerciseId("dumbbell_incline_bench_press"),
        canonicalName = "上斜哑铃卧推",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(22.5, unit, WeightBasis.TOTAL),
                sets = 4,
                reps = RepsSpec.Uniform(10),
            ),
        ),
    ),
)

internal fun defaultSandboxSuggestions(): List<ExerciseDefinition> = listOf(
    ExerciseDefinition(
        id = ExerciseId("barbell_bench_press"),
        canonicalName = "平板杠铃卧推",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("dumbbell_incline_bench_press"),
        canonicalName = "上斜哑铃卧推",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.PER_SIDE,
    ),
    ExerciseDefinition(
        id = ExerciseId("pec_deck_fly"),
        canonicalName = "蝴蝶机夹胸",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("cable_triceps_pushdown"),
        canonicalName = "绳索下压",
        primaryMuscle = MuscleGroup.TRICEPS,
        defaultBasis = WeightBasis.TOTAL,
    ),
)

internal fun OnboardingSandboxState.formatMarkdownPreview(): String {
    val draft = DiaryDraft(
        date = demoDate,
        focus = TrainingFocus.Custom(focusLabel),
        exercises = exercises,
    )
    return DiaryMarkdownFormatter.formatDraft(draft)
        .lineSequence()
        .filterNot { line ->
            val trimmed = line.trim()
            trimmed == DiaryMarkdownFormatter.WORKOUT_START_MARKER ||
                trimmed == DiaryMarkdownFormatter.WORKOUT_END_MARKER
        }
        .joinToString("\n")
        .trimEnd()
}

internal fun OnboardingSandboxState.withWeightUnit(unit: WeightUnit): OnboardingSandboxState {
    if (defaultUnit == unit) return this
    val updated = exercises.map { entry ->
        entry.copy(
            groups = entry.groups.map { group ->
                when (val load = group.load) {
                    Load.Bodyweight -> group
                    is Load.Weighted -> group.copy(load = load.copy(unit = unit))
                }
            },
        )
    }
    return copy(exercises = updated, defaultUnit = unit)
}

internal fun OnboardingSandboxState.selectExercise(localId: String): OnboardingSandboxState {
    val target = exercises.firstOrNull { it.localId == localId } ?: return this
    return copy(
        activeExerciseId = target.localId,
        activeGroupIndex = target.groups.lastIndex.coerceAtLeast(0),
        fieldInputBuffer = "",
        isExercisePickerOpen = false,
    )
}

internal fun OnboardingSandboxState.selectGroup(
    localId: String,
    groupIndex: Int,
): OnboardingSandboxState {
    val target = exercises.firstOrNull { it.localId == localId } ?: return this
    return copy(
        activeExerciseId = target.localId,
        activeGroupIndex = groupIndex.coerceIn(0, target.groups.lastIndex.coerceAtLeast(0)),
        fieldInputBuffer = "",
        isExercisePickerOpen = false,
    )
}

internal fun OnboardingSandboxState.removeGroup(
    localId: String,
    groupIndex: Int,
): OnboardingSandboxState {
    val target = exercises.firstOrNull { it.localId == localId } ?: return this
    if (target.groups.size <= 1 || groupIndex !in target.groups.indices) return this
    val nextGroups = target.groups.toMutableList().apply { removeAt(groupIndex) }
    val updatedExercises = exercises.map { entry ->
        if (entry.localId == localId) entry.copy(groups = nextGroups) else entry
    }
    val nextIndex = if (activeExerciseId == localId) {
        safeActiveGroupIndex.coerceAtMost(nextGroups.lastIndex)
    } else {
        activeGroupIndex
    }
    return copy(
        exercises = updatedExercises,
        activeGroupIndex = nextIndex,
        fieldInputBuffer = "",
    )
}

internal fun OnboardingSandboxState.selectLoadMode(mode: WeightMode): OnboardingSandboxState =
    updateActiveGroup { group -> group.withLoadMode(mode, defaultUnit) }
        .copy(fieldInputBuffer = "")

internal fun OnboardingSandboxState.focusField(field: EntryField): OnboardingSandboxState =
    copy(activeField = field, fieldInputBuffer = "")

internal fun OnboardingSandboxState.addSetGroup(): OnboardingSandboxState {
    val current = activeExercise
    val sourceGroup = activeGroup
    val nextGroups = current.groups + sourceGroup
    val updatedExercises = exercises.map { entry ->
        if (entry.localId == current.localId) entry.copy(groups = nextGroups) else entry
    }
    return copy(
        exercises = updatedExercises,
        activeGroupIndex = nextGroups.lastIndex,
        fieldInputBuffer = "",
    )
}

internal fun OnboardingSandboxState.inputDigit(digit: Char): OnboardingSandboxState {
    if (!digit.isDigit()) return this
    val currentBuffer = fieldInputBuffer
    val nextBuffer = when (activeField) {
        EntryField.WEIGHT -> {
            val candidate = if (currentBuffer == "0") digit.toString() else currentBuffer + digit
            val parts = candidate.split('.')
            val intPart = parts.getOrNull(0).orEmpty()
            val decPart = parts.getOrNull(1)
            if (intPart.length > 4 || (decPart != null && decPart.length > 2)) {
                return this
            }
            candidate
        }
        EntryField.REPS -> {
            val candidate = (currentBuffer + digit).trimStart('0').ifEmpty { digit.toString() }
            if (candidate.length > 3) return this
            candidate
        }
        EntryField.SETS -> {
            val candidate = (currentBuffer + digit).trimStart('0').ifEmpty { digit.toString() }
            if (candidate.length > 2) return this
            candidate
        }
    }
    return updateActiveGroup { group -> group.withFieldBuffer(activeField, nextBuffer, defaultUnit) }
        .copy(fieldInputBuffer = nextBuffer)
}

internal fun OnboardingSandboxState.inputDecimal(): OnboardingSandboxState {
    if (activeField != EntryField.WEIGHT) return this
    if ('.' in fieldInputBuffer) return this
    val nextBuffer = if (fieldInputBuffer.isEmpty()) "0." else "$fieldInputBuffer."
    return copy(fieldInputBuffer = nextBuffer)
}

internal fun OnboardingSandboxState.backspace(): OnboardingSandboxState {
    val base = fieldInputBuffer.ifEmpty { activeGroup.formatField(activeField) }
    val nextBuffer = base.dropLast(1)
    if (nextBuffer.isEmpty()) {
        return updateActiveGroup { group -> group.withFieldBuffer(activeField, "0", defaultUnit) }
            .copy(fieldInputBuffer = "")
    }
    return updateActiveGroup { group -> group.withFieldBuffer(activeField, nextBuffer, defaultUnit) }
        .copy(fieldInputBuffer = nextBuffer)
}

internal fun OnboardingSandboxState.clearField(): OnboardingSandboxState =
    updateActiveGroup { group -> group.withFieldBuffer(activeField, "0", defaultUnit) }
        .copy(fieldInputBuffer = "")

internal fun OnboardingSandboxState.stepField(direction: Int): OnboardingSandboxState =
    updateActiveGroup { group -> group.stepped(activeField, direction, defaultUnit) }
        .copy(fieldInputBuffer = "")

internal fun OnboardingSandboxState.switchActiveExercise(
    definition: ExerciseDefinition,
): OnboardingSandboxState {
    val existing = exercises.firstOrNull { it.exerciseId == definition.id }
    if (existing != null) {
        return selectExercise(existing.localId)
    }
    val updated = exercises.map { entry ->
        if (entry.localId == activeExercise.localId) {
            entry.copy(
                exerciseId = definition.id,
                canonicalName = definition.canonicalName,
            )
        } else {
            entry
        }
    }
    return copy(
        exercises = updated,
        isExercisePickerOpen = false,
        fieldInputBuffer = "",
    )
}

internal fun OnboardingSandboxState.finishActiveCycle(): OnboardingSandboxState {
    val nextField = when (activeField) {
        EntryField.WEIGHT -> EntryField.REPS
        EntryField.REPS -> EntryField.SETS
        EntryField.SETS -> EntryField.WEIGHT
    }
    return copy(activeField = nextField, fieldInputBuffer = "", isExercisePickerOpen = false)
}

private fun OnboardingSandboxState.updateActiveGroup(
    transform: (SetGroup) -> SetGroup,
): OnboardingSandboxState {
    val targetId = activeExercise.localId
    val groupIdx = safeActiveGroupIndex
    val updatedExercises = exercises.map { entry ->
        if (entry.localId != targetId || groupIdx !in entry.groups.indices) {
            entry
        } else {
            val nextGroups = entry.groups.toMutableList()
            nextGroups[groupIdx] = transform(nextGroups[groupIdx])
            entry.copy(groups = nextGroups)
        }
    }
    return copy(exercises = updatedExercises)
}
