package com.example.fitlog.core.model

import java.util.Locale

object TemplateNameConstraints {
    const val MAX_LENGTH: Int = 16
    const val MAX_TEMPLATES: Int = 20
    const val MAX_EXERCISES_PER_TEMPLATE: Int = 30
    const val MIN_TEMPLATES: Int = 1
}

object ExerciseNameConstraints {
    const val MAX_LENGTH: Int = 24
}

sealed interface NameValidationError {
    data object Blank : NameValidationError
    data class TooLong(val maxLength: Int) : NameValidationError
    data object InvalidCharacters : NameValidationError
    data object ReservedName : NameValidationError
    data class Duplicate(val name: String) : NameValidationError
}

sealed interface NameValidationResult {
    data class Valid(val normalized: String) : NameValidationResult
    data class Invalid(val error: NameValidationError) : NameValidationResult
}

private val FORBIDDEN_TEMPLATE_YAML_CHARS: Set<Char> = setOf(
    '#',
    ':',
    '[',
    ']',
    '{',
    '}',
    ',',
    '"',
    '\'',
    '\\',
)

private val RESERVED_TEMPLATE_NAME_KEYS: Set<String> = buildSet {
    add(normalizeLookupKey(TrainingFocusPreset.REST.tag))
    TrainingFocusPreset.REST.legacyTags.forEach { add(normalizeLookupKey(it)) }
    TrainingFocusPreset.entries.forEach { preset ->
        preset.legacyTags.forEach { add(normalizeLookupKey(it)) }
    }
}

fun normalizeDisplayName(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val sb = StringBuilder(trimmed.length)
    var inWhitespace = false
    for (ch in trimmed) {
        if (ch.isWhitespace()) {
            if (!inWhitespace) {
                sb.append(' ')
                inWhitespace = true
            }
        } else {
            sb.append(ch)
            inWhitespace = false
        }
    }
    return sb.toString()
}

fun normalizeLookupKey(raw: String): String =
    normalizeDisplayName(raw)
        .replace('（', '(')
        .replace('）', ')')
        .lowercase(Locale.ROOT)

private fun isForbiddenControlChar(ch: Char): Boolean =
    ch == '\n' || ch == '\r' || ch == '\t' || ch.isISOControl()

fun validateTemplateName(
    raw: String,
    existingTemplates: List<TrainingTemplate>,
    excludeId: TrainingTemplateId? = null,
): NameValidationResult {
    if (raw.any { isForbiddenControlChar(it) || it in FORBIDDEN_TEMPLATE_YAML_CHARS }) {
        return NameValidationResult.Invalid(NameValidationError.InvalidCharacters)
    }
    val normalized = normalizeDisplayName(raw)
    if (normalized.isEmpty()) {
        return NameValidationResult.Invalid(NameValidationError.Blank)
    }
    if (normalized.length > TemplateNameConstraints.MAX_LENGTH) {
        return NameValidationResult.Invalid(NameValidationError.TooLong(TemplateNameConstraints.MAX_LENGTH))
    }
    val lookupKey = normalizeLookupKey(normalized)
    if (lookupKey in RESERVED_TEMPLATE_NAME_KEYS) {
        return NameValidationResult.Invalid(NameValidationError.ReservedName)
    }
    val hasDuplicate = existingTemplates.any { template ->
        template.id != excludeId && (
            normalizeLookupKey(template.name) == lookupKey ||
                template.aliases.any { normalizeLookupKey(it) == lookupKey }
            )
    }
    if (hasDuplicate) {
        return NameValidationResult.Invalid(NameValidationError.Duplicate(normalized))
    }
    return NameValidationResult.Valid(normalized)
}

fun validateExerciseName(raw: String): NameValidationResult {
    if (raw.any { isForbiddenControlChar(it) || it == '*' }) {
        return NameValidationResult.Invalid(NameValidationError.InvalidCharacters)
    }
    val normalized = normalizeDisplayName(raw)
    if (normalized.isEmpty()) {
        return NameValidationResult.Invalid(NameValidationError.Blank)
    }
    if (normalized.length > ExerciseNameConstraints.MAX_LENGTH) {
        return NameValidationResult.Invalid(NameValidationError.TooLong(ExerciseNameConstraints.MAX_LENGTH))
    }
    return NameValidationResult.Valid(normalized)
}
