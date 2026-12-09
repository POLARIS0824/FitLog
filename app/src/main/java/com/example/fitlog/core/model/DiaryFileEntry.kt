package com.example.fitlog.core.model

data class DiaryFileEntry(
    val date: DiaryDate,
    val fileName: String,
    val absolutePath: String,
    val lastModifiedMillis: Long,
    val sizeBytes: Long,
    val preview: String,
)
