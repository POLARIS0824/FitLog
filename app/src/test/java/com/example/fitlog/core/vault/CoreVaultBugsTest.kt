package com.example.fitlog.core.vault

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.model.WeightBasis
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoreVaultBugsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newVault(name: String): Vault {
        val dir = tempFolder.newFolder(name)
        return Vault(id = VaultId(name), rootPath = dir.absolutePath)
    }

    @Test
    fun saveOrClearDraftChecked_forceOverwriteBlankDraftWithExternalChange_deletesFile() = runBlocking {
        val vault = newVault("force-clear")
        val store = DiaryFileStore()
        val date = DiaryDate("2026-06-01")
        val file = File(vault.rootPath, "${date.iso}.md")
        val initialDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("bench"),
                    canonicalName = "卧推",
                    groups = listOf(SetGroup(load = Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(10))),
                ),
            ),
        )
        val saved = store.saveOrClearDraftChecked(
            vault = vault,
            draft = initialDraft,
            expectedExistingContent = null,
        )
        assertNotNull(saved.content)

        file.writeText(saved.content + "\n- 外部补充", Charsets.UTF_8)

        val cleared = store.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(date = date),
            expectedExistingContent = saved.content,
            forceOverwrite = true,
        )

        assertFalse(file.exists())
        assertNull(cleared.content)
    }

    @Test
    fun saveOrClearDraftChecked_externalDeletion_reportsConflictInsteadOfResurrectingFile() = runBlocking {
        val vault = newVault("external-delete")
        val store = DiaryFileStore()
        val date = DiaryDate("2026-06-02")
        val file = File(vault.rootPath, "${date.iso}.md")
        val initialDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.BACK_BICEPS,
            note = "初始随记",
        )
        val saved = store.saveOrClearDraftChecked(
            vault = vault,
            draft = initialDraft,
            expectedExistingContent = null,
        )
        assertTrue(file.delete())

        val result = store.saveOrClearDraftChecked(
            vault = vault,
            draft = initialDraft.copy(note = "继续编辑"),
            expectedExistingContent = saved.content,
        )

        assertNotNull(result.conflictExternalContent)
        assertFalse(file.exists())
    }

    @Test
    fun listDiarySummaries_sameTimestampAndByteSizeWrite_invalidatesSummaryCache() = runBlocking {
        val vault = newVault("same-ts-cache")
        val store = DiaryFileStore()
        val date = DiaryDate("2026-06-03")
        val file = File(vault.rootPath, "${date.iso}.md")

        store.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(date = date, focus = TrainingFocus.CHEST_TRICEPS),
            expectedExistingContent = null,
        )
        val fixedTimestamp = 1_750_000_000_000L
        file.setLastModified(fixedTimestamp)
        val firstSize = file.length()
        val firstSummaries = store.listDiarySummaries(vault)
        assertEquals(TrainingFocus.CHEST_TRICEPS, firstSummaries.single().focus)

        store.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(date = date, focus = TrainingFocus.BACK_BICEPS),
            expectedExistingContent = file.readText(Charsets.UTF_8),
        )
        file.setLastModified(fixedTimestamp)
        assertEquals(firstSize, file.length())

        val refreshedSummaries = store.listDiarySummaries(vault)
        assertEquals(TrainingFocus.BACK_BICEPS, refreshedSummaries.single().focus)
    }

    @Test
    fun exerciseCatalogStore_corruptedJsonAfterValidSave_recoversWithoutCrashing() = runBlocking {
        val vault = newVault("corrupt-catalog")
        val store = ExerciseCatalogStore()
        val custom = ExerciseDefinition(
            id = ExerciseId("custom_press"),
            canonicalName = "定制推举",
            primaryMuscle = MuscleGroup.SHOULDERS,
            defaultBasis = WeightBasis.TOTAL,
        )
        store.save(vault, listOf(custom))

        val freshStore = ExerciseCatalogStore()
        val file = File(vault.rootPath, ".fitlog/exercises.json")
        file.writeText("<<<<<<< HEAD\n{corrupt json", Charsets.UTF_8)

        val recovered = freshStore.ensureInitialized(vault)
        assertTrue(recovered.any { it.id == custom.id })
    }

    @Test
    fun trainingTemplateStore_corruptedJsonAfterValidSave_recoversWithoutCrashing() = runBlocking {
        val vault = newVault("corrupt-templates")
        val store = TrainingTemplateStore()
        val customTemplate = TrainingTemplate(
            id = TrainingTemplateId("tpl_custom"),
            name = "我的胸背日",
            exerciseIds = listOf(ExerciseId("bench")),
        )
        store.save(vault, listOf(customTemplate))

        val freshStore = TrainingTemplateStore()
        val file = File(vault.rootPath, ".fitlog/templates.json")
        file.writeText("<<<<<<< HEAD\n[broken", Charsets.UTF_8)

        val recovered = freshStore.ensureInitialized(vault)
        assertTrue(recovered.any { it.id == customTemplate.id })
    }

    @Test
    fun appendReview_blankTextForNonExistentFile_doesNotCreateEmptyFile() = runBlocking {
        val vault = newVault("blank-review")
        val store = DiaryFileStore()
        val date = DiaryDate("2026-06-04")
        val file = File(vault.rootPath, "${date.iso}.md")

        store.appendReview(vault, date, date, "   ")

        assertFalse(file.exists())
    }
}
