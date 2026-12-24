package com.example.fitlog.core.vault

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import java.io.File

class VaultStorageAccess(context: Context) {
    private val appContext = context.applicationContext

    fun hasAccess(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        LEGACY_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun resolveVaultDirectory(uri: Uri): File? {
        if (uri.authority != EXTERNAL_STORAGE_AUTHORITY) return null
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val volume = documentId.substringBefore(':')
        val relativePath = documentId.substringAfter(':', "")
        if (!volume.equals(PRIMARY_VOLUME, ignoreCase = true) || relativePath.isBlank()) return null
        val root = storageRoot() ?: return null
        return runCatching { File(root, relativePath).canonicalFile }
            .getOrNull()
            ?.takeIf { it.isStrictlyInside(root) }
    }

    fun isOutsidePrimaryStorage(uri: Uri): Boolean {
        if (uri.authority != EXTERNAL_STORAGE_AUTHORITY) return false
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return false
        val volume = documentId.substringBefore(':')
        val relativePath = documentId.substringAfter(':', "")
        return !volume.equals(PRIMARY_VOLUME, ignoreCase = true) || relativePath.isBlank()
    }

    fun problemWith(directory: File): VaultProblem? {
        if (!hasAccess()) return VaultProblem.NoPermission
        val root = storageRoot() ?: return VaultProblem.NotMounted
        val storageState = Environment.getExternalStorageState()
        if (!root.exists() || (storageState != Environment.MEDIA_MOUNTED && !root.canWrite())) {
            return VaultProblem.NotMounted
        }
        val canonical = runCatching { directory.canonicalFile }.getOrNull() ?: return VaultProblem.Missing
        if (!canonical.isStrictlyInside(root)) return VaultProblem.OutsidePrimaryStorage
        if (!canonical.isDirectory) return VaultProblem.Missing
        if (!canonical.canRead() || !canonical.canWrite()) return VaultProblem.NotReadWritable
        return null
    }

    fun defaultVaultDirectory(): File? =
        storageRoot()?.let { File(it, DEFAULT_VAULT_RELATIVE_PATH) }

    fun relativeDisplayPath(directory: File): String {
        val root = storageRoot() ?: return directory.path
        val canonical = runCatching { directory.canonicalFile }.getOrNull() ?: directory
        return if (canonical.toPath().startsWith(root.toPath())) {
            val rel = root.toPath().relativize(canonical.toPath()).toString()
            if (rel.isEmpty()) "/" else "/$rel"
        } else {
            canonical.path
        }
    }

    fun ensureWritableDirectory(directory: File): VaultProblem? {
        if (!hasAccess()) return VaultProblem.NoPermission
        val root = storageRoot() ?: return VaultProblem.NotMounted
        val storageState = Environment.getExternalStorageState()
        if (!root.exists() || (storageState != Environment.MEDIA_MOUNTED && !root.canWrite())) {
            return VaultProblem.NotMounted
        }
        val canonical = runCatching { directory.canonicalFile }.getOrNull() ?: return VaultProblem.Missing
        if (!canonical.isStrictlyInside(root)) return VaultProblem.OutsidePrimaryStorage
        if (!canonical.exists()) {
            canonical.mkdirs()
        }
        return problemWith(canonical)
    }

    private fun storageRoot(): File? = runCatching {
        Environment.getExternalStorageDirectory().canonicalFile
    }.getOrNull()

    private fun File.isStrictlyInside(root: File): Boolean = this != root && toPath().startsWith(root.toPath())

    companion object {
        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
        private const val PRIMARY_VOLUME = "primary"
        const val DEFAULT_VAULT_RELATIVE_PATH = "Documents/FitLog"

        val LEGACY_PERMISSIONS: Array<String> = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
    }
}
