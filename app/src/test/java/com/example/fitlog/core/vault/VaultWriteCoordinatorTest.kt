package com.example.fitlog.core.vault

import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import java.io.File
import java.util.Collections
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultWriteCoordinatorTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun write_serializesConcurrentWritesToSameDirectoryAcrossDifferentVaultIds() = runBlocking {
        val vaultDir = tempFolder.newFolder("shared-vault")
        val aliasDir = File(vaultDir, ".").path
        val vaultA = Vault(id = VaultId("vault-a"), rootPath = vaultDir.absolutePath)
        val vaultB = Vault(id = VaultId("vault-b"), rootPath = aliasDir)
        val events = Collections.synchronizedList(mutableListOf<String>())
        val firstEntered = CompletableDeferred<Unit>()

        val first = async {
            VaultWriteCoordinator.write(vaultA) {
                events += "A-start"
                firstEntered.complete(Unit)
                delay(120.milliseconds)
                events += "A-end"
            }
        }
        firstEntered.await()
        val second = async {
            VaultWriteCoordinator.write(vaultB) {
                events += "B-start"
                events += "B-end"
            }
        }

        first.await()
        second.await()

        assertEquals(listOf("A-start", "A-end", "B-start", "B-end"), events.toList())
    }
}
