package com.example.fitlog.feature.vault.api

import androidx.compose.runtime.Composable
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File

typealias VaultSetupError = com.example.fitlog.feature.vault.VaultSetupError

@Composable
fun vaultErrorText(error: VaultSetupError?): String =
    com.example.fitlog.feature.vault.vaultErrorText(error)

@Composable
fun rememberVaultFolderChooser(
    storage: VaultStorageAccess,
    onPicked: (File) -> Unit,
    onError: (VaultSetupError) -> Unit,
): () -> Unit = com.example.fitlog.feature.vault.rememberVaultFolderChooser(
    storage = storage,
    onPicked = onPicked,
    onError = onError,
)

@Composable
fun rememberVaultPermissionRequester(
    storage: VaultStorageAccess,
    onResult: (Boolean) -> Unit,
    onError: (VaultSetupError) -> Unit,
): () -> Unit = com.example.fitlog.feature.vault.rememberVaultPermissionRequester(
    storage = storage,
    onResult = onResult,
    onError = onError,
)
