package com.example.fitlog.feature.vault

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File

/**
 * 选择文件夹时的完整流程
 * 1. 没有权限时先申请。Android 11 及以上跳到「所有文件访问」设置页，更低版本弹出权限请求。
 * 2. 有权限后打开系统的文件夹选择器。
 * 3. 把选中的目录交给调用方。
 */
@Composable
fun rememberVaultFolderChooser(
    storage: VaultStorageAccess,
    onPicked: (File) -> Unit,
    onError: (VaultSetupError) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnError by rememberUpdatedState(onError)
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val directory = storage.resolveVaultDirectory(uri)
        if (directory != null) currentOnPicked(directory) else currentOnError(VaultSetupError.INVALID_FOLDER)
    }
    val missingAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        VaultSetupError.PERMISSION_ALL_FILES
    } else {
        VaultSetupError.PERMISSION_STORAGE
    }
    val afterPermission = {
        if (storage.hasAccess()) folderPicker.launch(null) else currentOnError(missingAccess)
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { afterPermission() }
    val legacyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { afterPermission() }

    return remember(context, storage, folderPicker, settingsLauncher, legacyLauncher) {
        {
            when {
                storage.hasAccess() -> folderPicker.launch(null)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val appSettings = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                        .setData(Uri.parse("package:${context.packageName}"))
                    try {
                        settingsLauncher.launch(appSettings)
                    } catch (_: ActivityNotFoundException) {
                        try {
                            settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        } catch (_: ActivityNotFoundException) {
                            currentOnError(VaultSetupError.STORAGE_SETTINGS)
                        }
                    }
                }
                else -> legacyLauncher.launch(VaultStorageAccess.LEGACY_PERMISSIONS)
            }
        }
    }
}

@Composable
fun rememberVaultPermissionRequester(
    storage: VaultStorageAccess,
    onResult: (Boolean) -> Unit,
    onError: (VaultSetupError) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnError by rememberUpdatedState(onError)
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { currentOnResult(storage.hasAccess()) }
    val legacyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { currentOnResult(storage.hasAccess()) }

    return remember(context, storage, settingsLauncher, legacyLauncher) {
        {
            when {
                storage.hasAccess() -> currentOnResult(true)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val appSettings = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                        .setData(Uri.parse("package:${context.packageName}"))
                    try {
                        settingsLauncher.launch(appSettings)
                    } catch (_: ActivityNotFoundException) {
                        try {
                            settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        } catch (_: ActivityNotFoundException) {
                            currentOnError(VaultSetupError.STORAGE_SETTINGS)
                        }
                    }
                }
                else -> legacyLauncher.launch(VaultStorageAccess.LEGACY_PERMISSIONS)
            }
        }
    }
}
