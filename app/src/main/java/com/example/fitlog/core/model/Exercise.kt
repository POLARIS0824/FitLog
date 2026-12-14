package com.example.fitlog.core.model

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class ExerciseId(val value: String)

@Serializable
enum class WeightUnit {
    KG,
    LB,
}

@Serializable
enum class WeightBasis {
    TOTAL,
    PER_SIDE,
    BODYWEIGHT,
    ADDED,
    ASSISTED,
}

@Serializable
enum class WeightMode {
    TOTAL,
    PER_SIDE,
    BODYWEIGHT,
    ;

    fun toWeightBasis(): WeightBasis = when (this) {
        TOTAL -> WeightBasis.TOTAL
        PER_SIDE -> WeightBasis.PER_SIDE
        BODYWEIGHT -> WeightBasis.BODYWEIGHT
    }

    companion object {
        fun fromLoad(load: Load): WeightMode = when (load) {
            Load.Bodyweight -> BODYWEIGHT
            is Load.Weighted -> fromBasis(load.basis)
        }

        fun fromBasis(basis: WeightBasis): WeightMode = when (basis) {
            WeightBasis.TOTAL -> TOTAL
            WeightBasis.PER_SIDE -> PER_SIDE
            WeightBasis.BODYWEIGHT, WeightBasis.ADDED, WeightBasis.ASSISTED -> BODYWEIGHT
        }
    }
}

@Serializable
enum class MuscleGroup(
    val displayNameZh: String,
    val searchTerms: List<String>,
) {
    CHEST("胸部", listOf("胸", "胸部", "胸肌", "胸大肌", "上胸", "中胸", "下胸", "chest", "pec", "pecs")),
    BACK("背部", listOf("背", "背部", "背阔肌", "上背", "斜方肌", "菱形肌", "back", "lat", "lats")),
    LEGS("腿部", listOf("腿", "腿部", "下肢", "股四头肌", "腘绳肌", "大腿", "小腿", "legs", "leg", "quad", "quads", "hamstring")),
    GLUTES("臀部", listOf("臀", "臀部", "臀腿", "臀大肌", "glute", "glutes", "hip")),
    SHOULDERS("肩部", listOf("肩", "肩部", "三角肌", "前束", "中束", "后束", "shoulder", "shoulders", "delt", "delts")),
    BICEPS("肱二头肌", listOf("二头", "肱二头肌", "手臂", "大臂", "bicep", "biceps", "arm", "arms")),
    TRICEPS("肱三头肌", listOf("三头", "肱三头肌", "手臂", "大臂", "tricep", "triceps", "arm", "arms")),
    CORE("核心", listOf("核心", "腹", "腹肌", "腹部", "腹直肌", "腰腹", "core", "abs", "ab")),
    CARDIO("有氧", listOf("有氧", "心肺", "减脂", "跑步", "cardio", "conditioning")),
}

@Serializable
enum class Equipment(
    val displayNameZh: String,
    val searchTerms: List<String>,
) {
    BARBELL("杠铃", listOf("杠铃", "自由重量", "barbell", "bb")),
    DUMBBELL("哑铃", listOf("哑铃", "自由重量", "dumbbell", "db")),
    CABLE("绳索", listOf("绳索", "龙门架", "滑轮", "cable")),
    MACHINE("器械", listOf("器械", "固定器械", "史密斯", "machine")),
    BODYWEIGHT("自重", listOf("自重", "徒手", "双杠", "单杠", "bodyweight", "bw")),
    CARDIO_MACHINE("有氧器械", listOf("有氧器械", "跑步机", "椭圆机", "划船机", "单车", "cardio")),
}

@Serializable
data class ExerciseDefinition(
    val id: ExerciseId,
    val canonicalName: String,
    val aliases: List<String> = emptyList(),
    val primaryMuscle: MuscleGroup? = null,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val equipment: Equipment? = null,
    val defaultBasis: WeightBasis = WeightBasis.TOTAL,
    val defaultUnit: WeightUnit = WeightUnit.KG,
)
