package com.example.fitlog.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ParsedExerciseRecord(
    val rawName: String,
    val groups: List<SetGroup>,
)

@Serializable
data class ParsedDiaryRecord(
    val date: DiaryDate,
    val focus: TrainingFocus? = null,
    val isRestDay: Boolean = false,
    val note: String = "",
    val exercises: List<ParsedExerciseRecord> = emptyList(),
)
