package com.example.fitlog.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NameNormalizationTest {

    @Test
    fun normalizeDisplayName_trimsAndCollapsesWhitespace() {
        assertEquals("", normalizeDisplayName(""))
        assertEquals("", normalizeDisplayName("   \t  \n  "))
        assertEquals("Push Day", normalizeDisplayName("  Push   Day  "))
        assertEquals("胸肌 与 三头", normalizeDisplayName("  胸肌\u3000\u3000与   三头 "))
    }

    @Test
    fun normalizeLookupKey_normalizesParenthesesCaseAndWhitespace() {
        assertEquals(
            "bench press (barbell)",
            normalizeLookupKey("  Bench   Press （Barbell） "),
        )
        assertEquals(
            normalizeLookupKey("哑铃卧推(平板)"),
            normalizeLookupKey("  哑铃卧推（平板）  "),
        )
        assertEquals("", normalizeLookupKey("   "))
    }

    @Test
    fun validateTemplateName_checksBlankLengthCharactersReservedAndDuplicates() {
        val existing = listOf(
            TrainingTemplate(
                id = TrainingTemplateId("t1"),
                name = "推举日 (上肢)",
            ),
            TrainingTemplate(
                id = TrainingTemplateId("t2"),
                name = "Pull Day",
            ),
        )

        assertEquals(
            NameValidationResult.Invalid(NameValidationError.Blank),
            validateTemplateName("", existing),
        )
        assertEquals(
            NameValidationResult.Invalid(NameValidationError.Blank),
            validateTemplateName("     ", existing),
        )

        val exact16 = "一二三四五六七八九十一二三四五六"
        assertEquals(16, exact16.length)
        assertEquals(
            NameValidationResult.Valid(exact16),
            validateTemplateName("  $exact16  ", existing),
        )

        val length17 = exact16 + "七"
        assertEquals(17, length17.length)
        assertEquals(
            NameValidationResult.Invalid(NameValidationError.TooLong(TemplateNameConstraints.MAX_LENGTH)),
            validateTemplateName(length17, existing),
        )

        val forbiddenSamples = listOf(
            "胸肌\n三头",
            "胸肌\r三头",
            "胸肌\t三头",
            "胸肌\u0000三头",
            "胸肌#三头",
            "胸肌:三头",
            "胸肌[三头]",
            "胸肌]三头",
            "胸肌{三头}",
            "胸肌}三头",
            "胸肌,三头",
            "胸肌\"三头",
            "胸肌'三头",
            "胸肌\\三头",
        )
        for (sample in forbiddenSamples) {
            assertEquals(
                NameValidationResult.Invalid(NameValidationError.InvalidCharacters),
                validateTemplateName(sample, existing),
            )
        }

        val reservedSamples = buildList {
            add(TrainingFocusPreset.REST.tag)
            addAll(TrainingFocusPreset.REST.legacyTags)
            add("胸➕三头")
            add("背➕二头")
            add("腿➕肩")
            add("全身训练")
            TrainingFocusPreset.entries.forEach { addAll(it.legacyTags) }
        }.distinct()
        for (reserved in reservedSamples) {
            assertEquals(
                NameValidationResult.Invalid(NameValidationError.ReservedName),
                validateTemplateName(reserved, existing),
            )
        }

        assertEquals(
            NameValidationResult.Invalid(NameValidationError.Duplicate("推举日 （上肢）")),
            validateTemplateName("  推举日   （上肢） ", existing),
        )
        assertEquals(
            NameValidationResult.Invalid(NameValidationError.Duplicate("pull day")),
            validateTemplateName("  pull   day ", existing),
        )

        assertEquals(
            NameValidationResult.Valid("推举日 （上肢）"),
            validateTemplateName("  推举日   （上肢） ", existing, excludeId = TrainingTemplateId("t1")),
        )
        assertEquals(
            NameValidationResult.Valid("pull day"),
            validateTemplateName("pull day", existing, excludeId = TrainingTemplateId("t2")),
        )
    }

    @Test
    fun validateExerciseName_checksBlankLengthAndForbiddenCharacters() {
        assertEquals(
            NameValidationResult.Invalid(NameValidationError.Blank),
            validateExerciseName(""),
        )
        assertEquals(
            NameValidationResult.Invalid(NameValidationError.Blank),
            validateExerciseName("   "),
        )

        val exact24 = "123456789012345678901234"
        assertEquals(24, exact24.length)
        assertEquals(
            NameValidationResult.Valid(exact24),
            validateExerciseName("  $exact24  "),
        )

        val length25 = exact24 + "5"
        assertEquals(25, length25.length)
        assertEquals(
            NameValidationResult.Invalid(NameValidationError.TooLong(ExerciseNameConstraints.MAX_LENGTH)),
            validateExerciseName(length25),
        )

        val forbiddenSamples = listOf(
            "卧推\n杠铃",
            "卧推\r杠铃",
            "卧推\t杠铃",
            "卧推\u0000杠铃",
            "**杠铃卧推**",
            "杠铃*卧推",
        )
        for (sample in forbiddenSamples) {
            assertEquals(
                NameValidationResult.Invalid(NameValidationError.InvalidCharacters),
                validateExerciseName(sample),
            )
        }

        assertEquals(
            NameValidationResult.Valid("哑铃平板卧推 (单边)"),
            validateExerciseName("  哑铃平板卧推   (单边)  "),
        )
    }
}
