package com.example.fitlog.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrainingFocusPreset(
    val displayName: String,
    val subtitle: String,
    val tag: String,
    val legacyTags: List<String> = emptyList(),
) {
    CHEST_TRICEPS("胸肌与三头", "卧推 夹胸 臂屈伸", "胸肌与三头", listOf("胸➕三头")),
    BACK_BICEPS("背部与二头", "引体 划船 弯举", "背部与二头", listOf("背➕二头")),
    LEGS_CORE("腿部与核心", "深蹲 硬拉 核心稳定", "腿部与核心", listOf("腿➕肩")),
    SHOULDERS("肩部专练", "推举 侧平举 面拉", "肩部专练"),
    FULL_BODY("全身复合", "三大项 复合动作", "全身复合", listOf("全身训练")),
    REST("休息与恢复", "拉伸 仅记录随记", "休息与恢复", listOf("休息日", "有氧恢复"));

    val isRestDay: Boolean
        get() = this == REST

    companion object {
        fun fromTagOrName(raw: String): TrainingFocusPreset? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            return entries.firstOrNull { preset ->
                preset.displayName == trimmed ||
                    preset.tag == trimmed ||
                    trimmed in preset.legacyTags
            }
        }
    }
}

@Serializable
sealed interface TrainingFocus {
    val label: String
    val tag: String
    val isRestDay: Boolean

    @Serializable
    data class Preset(val preset: TrainingFocusPreset) : TrainingFocus {
        override val label: String get() = preset.displayName
        override val tag: String get() = preset.tag
        override val isRestDay: Boolean get() = preset.isRestDay
    }

    @Serializable
    data class Custom(override val label: String) : TrainingFocus {
        override val tag: String get() = label.trim()
        override val isRestDay: Boolean get() = false
    }

    companion object {
        val CHEST_TRICEPS: TrainingFocus = Preset(TrainingFocusPreset.CHEST_TRICEPS)
        val BACK_BICEPS: TrainingFocus = Preset(TrainingFocusPreset.BACK_BICEPS)
        val LEGS_CORE: TrainingFocus = Preset(TrainingFocusPreset.LEGS_CORE)
        val SHOULDERS: TrainingFocus = Preset(TrainingFocusPreset.SHOULDERS)
        val FULL_BODY: TrainingFocus = Preset(TrainingFocusPreset.FULL_BODY)
        val REST: TrainingFocus = Preset(TrainingFocusPreset.REST)

        fun fromTag(raw: String): TrainingFocus? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val preset = TrainingFocusPreset.fromTagOrName(trimmed)
            return if (preset != null) Preset(preset) else Custom(trimmed)
        }
    }
}

@Serializable
sealed interface Load {
    @Serializable
    data object Bodyweight : Load

    @Serializable
    data class Weighted(
        val amount: Double,
        val unit: WeightUnit = WeightUnit.KG,
        val basis: WeightBasis = WeightBasis.TOTAL,
    ) : Load
}

@Serializable
sealed interface RepsSpec {
    @Serializable
    data class Uniform(val reps: Int) : RepsSpec

    @Serializable
    data class PerSet(val counts: List<Int>) : RepsSpec
}

@Serializable
data class SetGroup(
    val load: Load,
    val sets: Int,
    val reps: RepsSpec,
)

@Serializable
data class ExerciseEntry(
    val localId: String,
    val exerciseId: ExerciseId,
    val canonicalName: String,
    val groups: List<SetGroup>,
    val completed: Boolean = false,
)

@Serializable
data class DiaryDraft(
    val date: DiaryDate,
    val focus: TrainingFocus? = null,
    val mood: String? = null,
    val exercises: List<ExerciseEntry> = emptyList(),
    val note: String = "",
    val extraFrontmatterLines: List<String> = emptyList(),
    val preservedExternalLines: List<String> = emptyList(),
) {
    val isRestDay: Boolean
        get() = focus?.isRestDay == true

    val isEffectivelyEmpty: Boolean
        get() = focus == null &&
            mood.isNullOrBlank() &&
            exercises.isEmpty() &&
            note.isBlank() &&
            extraFrontmatterLines.isEmpty() &&
            preservedExternalLines.isEmpty()
}
