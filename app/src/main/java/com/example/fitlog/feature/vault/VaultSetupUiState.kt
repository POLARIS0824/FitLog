package com.example.fitlog.feature.vault

enum class VaultSetupError {
    INVALID_FOLDER,
    STORAGE_SETTINGS,
    PERMISSION_ALL_FILES,
    PERMISSION_STORAGE,
    UNAVAILABLE,
    GENERIC,
}

data class VaultSetupUiState(
    val isInitializing: Boolean = true,
    val currentFolderName: String? = null,
    val selectedFolderName: String? = null,
    val isBusy: Boolean = false,
    val error: VaultSetupError? = null,
    val connected: Boolean = false,
)
