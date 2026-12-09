package com.example.fitlog.feature.home

import com.example.fitlog.core.model.DiaryFileEntry

data class HomeUiState(
    val vaultName: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val diaries: List<DiaryFileEntry> = emptyList(),
    val errorMessage: String? = null,
)
