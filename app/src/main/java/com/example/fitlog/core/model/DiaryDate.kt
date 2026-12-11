package com.example.fitlog.core.model

import java.time.LocalDate
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class DiaryDate(val iso: String) : Comparable<DiaryDate> {
    init {
        require(ISO_DATE_REGEX.matches(iso) && isValidCalendarDate(iso)) {
            "DiaryDate must be a valid YYYY-MM-DD date, got: $iso"
        }
    }

    override fun compareTo(other: DiaryDate): Int = iso.compareTo(other.iso)

    companion object {
        private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
        private const val MARKDOWN_SUFFIX = ".md"

        fun parseOrNull(iso: String): DiaryDate? = runCatching { DiaryDate(iso) }.getOrNull()

        fun fromFileName(fileName: String): DiaryDate? {
            val name = fileName.substringAfterLast('/').substringAfterLast('\\')
            if (!name.endsWith(MARKDOWN_SUFFIX, ignoreCase = true)) return null
            return parseOrNull(name.dropLast(MARKDOWN_SUFFIX.length))
        }

        private fun isValidCalendarDate(iso: String): Boolean =
            runCatching { LocalDate.parse(iso) }.isSuccess
    }
}
