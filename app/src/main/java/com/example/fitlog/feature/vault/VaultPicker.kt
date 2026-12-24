package com.example.fitlog.feature.vault

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppDetailsSettings(
    context: Context,
    launcher: androidx.activity.result.ActivityResultLauncher<Intent>,
    onError: (VaultSetupError) -> Unit,
) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))
    try {
        launcher.launch(intent)
    } catch (_: ActivityNotFoundException) {
        onError(VaultSetupError.STORAGE_SETTINGS)
    }
}

@Composable
fun rememberVaultFolderChooser(
    storage: VaultStorageAccess,
    onPicked: (File) -> Unit,
    onError: (VaultSetupError) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnError by rememberUpdatedState(onError)
    var askedLegacyPermission by remember { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val directory = storage.resolveVaultDirectory(uri)
        when {
            directory != null -> currentOnPicked(directory)
            storage.isOutsidePrimaryStorage(uri) -> currentOnError(VaultSetupError.OUTSIDE_PRIMARY_STORAGE)
            else -> currentOnError(VaultSetupError.INVALID_FOLDER)
        }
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
    ) {
        askedLegacyPermission = true
        afterPermission()
    }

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
                else -> {
                    val activity = context.findActivity()
                    val permanentlyDenied = askedLegacyPermission && activity != null &&
                        VaultStorageAccess.LEGACY_PERMISSIONS.none {
                            ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
                        }
                    if (permanentlyDenied) {
                        openAppDetailsSettings(context, settingsLauncher, currentOnError)
                    } else {
                        legacyLauncher.launch(VaultStorageAccess.LEGACY_PERMISSIONS)
                    }
                }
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
    var askedLegacyPermission by remember { mutableStateOf(false) }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { currentOnResult(storage.hasAccess()) }
    val legacyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        askedLegacyPermission = true
        currentOnResult(storage.hasAccess())
    }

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
                else -> {
                    val activity = context.findActivity()
                    val permanentlyDenied = askedLegacyPermission && activity != null &&
                        VaultStorageAccess.LEGACY_PERMISSIONS.none {
                            ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
                        }
                    if (permanentlyDenied) {
                        openAppDetailsSettings(context, settingsLauncher, currentOnError)
                    } else {
                        legacyLauncher.launch(VaultStorageAccess.LEGACY_PERMISSIONS)
                    }
                }
            }
        }
    }
}
