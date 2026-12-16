package com.example.fitlog.core.model

data class DiarySummary(
    val date: DiaryDate,
    val focus: TrainingFocus?,
    val exerciseCount: Int,
    val isRestDay: Boolean,
    val hasNote: Boolean,
)
