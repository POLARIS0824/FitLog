package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class ExerciseCatalogStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val listSerializer = ListSerializer(ExerciseDefinition.serializer())

    suspend fun load(vault: Vault): List<ExerciseDefinition> = withContext(Dispatchers.IO) {
        val file = catalogFile(vault)
        if (!file.isFile) return@withContext emptyList()
        json.decodeFromString(listSerializer, file.readText(Charsets.UTF_8))
    }

    suspend fun ensureInitialized(vault: Vault): List<ExerciseDefinition> =
        VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            if (file.isFile) {
                json.decodeFromString(listSerializer, file.readText(Charsets.UTF_8))
            } else {
                writeTextAtomically(file, json.encodeToString(listSerializer, DEFAULT_EXERCISES))
                DEFAULT_EXERCISES
            }
        }

    suspend fun save(vault: Vault, exercises: List<ExerciseDefinition>) {
        VaultWriteCoordinator.write(vault) {
            writeTextAtomically(catalogFile(vault), json.encodeToString(listSerializer, exercises))
        }
    }

    private fun catalogFile(vault: Vault): File =
        File(File(vault.rootPath, METADATA_DIR), EXERCISES_FILE_NAME)

    companion object {
        private const val METADATA_DIR = ".fitlog"
        private const val EXERCISES_FILE_NAME = "exercises.json"

        val DEFAULT_EXERCISES: List<ExerciseDefinition> = listOf(
            ExerciseDefinition(
                id = ExerciseId("dumbbell_flat_bench_press"),
                canonicalName = "哑铃平板卧推",
                aliases = listOf("平板哑铃卧推", "哑铃卧推", "平板卧推"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_incline_bench_press"),
                canonicalName = "哑铃上斜卧推",
                aliases = listOf("上斜哑铃卧推", "哑铃上斜"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("barbell_incline_bench_press"),
                canonicalName = "杠铃上斜卧推",
                aliases = listOf("上斜杠铃卧推", "史密斯上斜卧推"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("bodyweight_pull_up"),
                canonicalName = "自重引体向上",
                aliases = listOf("引体向上", "正手引体向上", "宽距引体向上"),
                defaultBasis = WeightBasis.BODYWEIGHT,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("machine_row"),
                canonicalName = "器械划船",
                aliases = listOf("坐姿划船", "固定器械划船", "坐姿器械划船"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("lat_pulldown"),
                canonicalName = "高位下拉",
                aliases = listOf("宽距高位下拉", "对握高位下拉", "窄距高位下拉"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_alternating_curl"),
                canonicalName = "哑铃交替弯举",
                aliases = listOf("交替哑铃弯举", "哑铃弯举", "二头弯举"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_hammer_curl"),
                canonicalName = "哑铃锤举",
                aliases = listOf("锤式弯举", "哑铃锤式弯举", "交替锤举"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("seated_dumbbell_shoulder_press"),
                canonicalName = "坐姿哑铃推肩",
                aliases = listOf("哑铃推肩", "坐姿推肩", "哑铃肩推"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("lateral_raise"),
                canonicalName = "侧平举",
                aliases = listOf("哑铃侧平举", "绳索侧平举", "站姿侧平举"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("cable_triceps_pushdown"),
                canonicalName = "绳索下拉",
                aliases = listOf("三头绳索下压", "绳索下压", "龙门架下压"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("face_pull"),
                canonicalName = "面拉",
                aliases = listOf("绳索面拉", "高位面拉"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("bulgarian_split_squat"),
                canonicalName = "剪刀腿深蹲",
                aliases = listOf("保加利亚分腿蹲", "分腿蹲", "哑铃分腿蹲"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
        )
    }
}
