package com.example.fitlog.core.vault

import com.example.fitlog.core.model.Vault
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object VaultWriteCoordinator {
    private val gates = ConcurrentHashMap<String, Mutex>()

    suspend fun <T> write(vault: Vault, block: suspend () -> T): T {
        val key = canonicalVaultKey(vault)
        return withContext(Dispatchers.IO + NonCancellable) {
            gates.computeIfAbsent(key) { Mutex() }.withLock {
                block()
            }
        }
    }
}

internal fun canonicalVaultKey(vault: Vault): String =
    runCatching { File(vault.rootPath).canonicalPath }.getOrElse { vault.rootPath }

internal fun writeTextAtomically(target: File, content: String): File {
    val parent = target.parentFile ?: error("Target file has no parent directory: ${target.path}")
    if (!parent.exists() && !parent.mkdirs()) {
        throw IOException("Failed to create parent directory: ${parent.path}")
    }
    val temp = File.createTempFile(".${target.name}.", ".tmp", parent)
    try {
        FileOutputStream(temp).use { fos ->
            fos.write(content.toByteArray(Charsets.UTF_8))
            fos.fd.sync()
        }
        try {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    } catch (t: Throwable) {
        temp.delete()
        throw t
    }
    return target
}
