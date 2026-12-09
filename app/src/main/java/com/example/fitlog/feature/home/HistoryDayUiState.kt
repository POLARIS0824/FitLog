package com.example.fitlog.feature.home

data class HistoryDayUiState(
    val dateIso: String,
    val isLoading: Boolean = true,
    val content: String = "",
    val fileExists: Boolean = false,
    val isAppendingReview: Boolean = false,
    val errorMessage: String? = null,
    val reviewErrorMessage: String? = null,
)
