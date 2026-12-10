package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class ExerciseCatalogStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val listSerializer = ListSerializer(ExerciseDefinition.serializer())
    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val changes: SharedFlow<String> = _changes.asSharedFlow()

    fun observe(vault: Vault): Flow<List<ExerciseDefinition>> {
        val key = canonicalVaultKey(vault)
        return flow {
            emit(ensureInitialized(vault))
            changes.filter { it == key }.collect {
                emit(load(vault))
            }
        }
    }

    suspend fun load(vault: Vault): List<ExerciseDefinition> = withContext(Dispatchers.IO) {
        decodeOrNull(catalogFile(vault)).orEmpty()
    }

    suspend fun ensureInitialized(vault: Vault): List<ExerciseDefinition> {
        var seeded = false
        val result = VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            decodeOrNull(file) ?: run {
                writeTextAtomically(file, json.encodeToString(listSerializer, DEFAULT_EXERCISES))
                seeded = true
                DEFAULT_EXERCISES
            }
        }
        if (seeded) {
            _changes.tryEmit(canonicalVaultKey(vault))
        }
        return result
    }

    suspend fun save(vault: Vault, exercises: List<ExerciseDefinition>) {
        VaultWriteCoordinator.write(vault) {
            writeTextAtomically(catalogFile(vault), json.encodeToString(listSerializer, exercises))
        }
        _changes.tryEmit(canonicalVaultKey(vault))
    }

    suspend fun addCustomIfAbsent(
        vault: Vault,
        rawName: String,
        defaultBasis: WeightBasis = WeightBasis.TOTAL,
        defaultUnit: WeightUnit = WeightUnit.KG,
        focusTags: List<String> = emptyList(),
    ): Pair<ExerciseDefinition, List<ExerciseDefinition>> {
        val trimmed = rawName.trim()
        require(trimmed.isNotEmpty()) { "Exercise name must not be blank" }
        var created = false
        lateinit var outcome: Pair<ExerciseDefinition, List<ExerciseDefinition>>
        VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            val current = decodeOrNull(file) ?: DEFAULT_EXERCISES.also {
                writeTextAtomically(file, json.encodeToString(listSerializer, it))
            }
            val existing = current.firstOrNull { def ->
                def.canonicalName.equals(trimmed, ignoreCase = true) ||
                    def.aliases.any { it.equals(trimmed, ignoreCase = true) }
            }
            if (existing != null) {
                outcome = existing to current
            } else {
                val existingIds = current.mapTo(HashSet()) { it.id.value }
                var candidate: String
                do {
                    candidate = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                } while (candidate in existingIds)
                val definition = ExerciseDefinition(
                    id = ExerciseId(candidate),
                    canonicalName = trimmed,
                    aliases = emptyList(),
                    defaultBasis = defaultBasis,
                    defaultUnit = defaultUnit,
                    focusTags = focusTags,
                )
                val updated = current + definition
                writeTextAtomically(file, json.encodeToString(listSerializer, updated))
                created = true
                outcome = definition to updated
            }
        }
        if (created) {
            _changes.tryEmit(canonicalVaultKey(vault))
        }
        return outcome
    }

    private fun decodeOrNull(file: File): List<ExerciseDefinition>? {
        if (!file.isFile) return null
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return null
        return json.decodeFromString(listSerializer, raw)
    }

    private fun catalogFile(vault: Vault): File =
        File(File(vault.rootPath, METADATA_DIR), EXERCISES_FILE_NAME)

    companion object {
        private const val METADATA_DIR = ".fitlog"
        private const val EXERCISES_FILE_NAME = "exercises.json"

        private val CHEST = TrainingFocusPreset.CHEST_TRICEPS.tag
        private val BACK = TrainingFocusPreset.BACK_BICEPS.tag
        private val LEGS = TrainingFocusPreset.LEGS_CORE.tag
        private val SHOULDERS = TrainingFocusPreset.SHOULDERS.tag
        private val FULL = TrainingFocusPreset.FULL_BODY.tag

        val DEFAULT_EXERCISES: List<ExerciseDefinition> = listOf(
            ExerciseDefinition(
                id = ExerciseId("barbell_bench_press"),
                canonicalName = "杠铃卧推",
                aliases = listOf("平板杠铃卧推", "卧推"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(CHEST, FULL),
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_flat_bench_press"),
                canonicalName = "哑铃平板卧推",
                aliases = listOf("平板哑铃卧推", "哑铃卧推", "平板卧推"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(CHEST),
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_incline_bench_press"),
                canonicalName = "哑铃上斜卧推",
                aliases = listOf("上斜哑铃卧推", "哑铃上斜"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(CHEST),
            ),
            ExerciseDefinition(
                id = ExerciseId("barbell_incline_bench_press"),
                canonicalName = "杠铃上斜卧推",
                aliases = listOf("上斜杠铃卧推", "史密斯上斜卧推"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(CHEST),
            ),
            ExerciseDefinition(
                id = ExerciseId("cable_triceps_pushdown"),
                canonicalName = "绳索下拉",
                aliases = listOf("三头绳索下压", "绳索下压", "龙门架下压"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(CHEST),
            ),
            ExerciseDefinition(
                id = ExerciseId("parallel_bar_dips"),
                canonicalName = "双杠臂屈伸",
                aliases = listOf("臂屈伸", "双杠撑"),
                defaultBasis = WeightBasis.BODYWEIGHT,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(CHEST),
            ),
            ExerciseDefinition(
                id = ExerciseId("bodyweight_pull_up"),
                canonicalName = "自重引体向上",
                aliases = listOf("引体向上", "正手引体向上", "宽距引体向上"),
                defaultBasis = WeightBasis.BODYWEIGHT,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(BACK, FULL),
            ),
            ExerciseDefinition(
                id = ExerciseId("machine_row"),
                canonicalName = "器械划船",
                aliases = listOf("坐姿划船", "固定器械划船", "坐姿器械划船"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(BACK),
            ),
            ExerciseDefinition(
                id = ExerciseId("lat_pulldown"),
                canonicalName = "高位下拉",
                aliases = listOf("宽距高位下拉", "对握高位下拉", "窄距高位下拉"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(BACK),
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_alternating_curl"),
                canonicalName = "哑铃交替弯举",
                aliases = listOf("交替哑铃弯举", "哑铃弯举", "二头弯举"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(BACK),
            ),
            ExerciseDefinition(
                id = ExerciseId("dumbbell_hammer_curl"),
                canonicalName = "哑铃锤举",
                aliases = listOf("锤式弯举", "哑铃锤式弯举", "交替锤举"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(BACK),
            ),
            ExerciseDefinition(
                id = ExerciseId("seated_dumbbell_shoulder_press"),
                canonicalName = "坐姿哑铃推肩",
                aliases = listOf("哑铃推肩", "坐姿推肩", "哑铃肩推"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(SHOULDERS, FULL),
            ),
            ExerciseDefinition(
                id = ExerciseId("lateral_raise"),
                canonicalName = "侧平举",
                aliases = listOf("哑铃侧平举", "绳索侧平举", "站姿侧平举"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(SHOULDERS),
            ),
            ExerciseDefinition(
                id = ExerciseId("face_pull"),
                canonicalName = "面拉",
                aliases = listOf("绳索面拉", "高位面拉"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(SHOULDERS, BACK),
            ),
            ExerciseDefinition(
                id = ExerciseId("barbell_squat"),
                canonicalName = "杠铃深蹲",
                aliases = listOf("深蹲", "后蹲"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(LEGS, FULL),
            ),
            ExerciseDefinition(
                id = ExerciseId("bulgarian_split_squat"),
                canonicalName = "剪刀腿深蹲",
                aliases = listOf("保加利亚分腿蹲", "分腿蹲", "哑铃分腿蹲"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(LEGS),
            ),
            ExerciseDefinition(
                id = ExerciseId("barbell_deadlift"),
                canonicalName = "传统硬拉",
                aliases = listOf("硬拉", "杠铃硬拉"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
                focusTags = listOf(LEGS, FULL),
            ),
        )
    }
}
