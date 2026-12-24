package com.example.fitlog.feature.vault

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class VaultSetupAndPreferencesBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDirA: File
    private lateinit var vaultDirB: File
    private lateinit var storage: VaultStorageAccess
    private lateinit var vaults: VaultRepository

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val extRoot = Environment.getExternalStorageDirectory()
        extRoot.mkdirs()
        vaultDirA = File(extRoot, "fitlog_vault_a_${UUID.randomUUID()}").apply { mkdirs() }
        vaultDirB = File(extRoot, "fitlog_vault_b_${UUID.randomUUID()}").apply { mkdirs() }
        storage = VaultStorageAccess(app)
        vaults = VaultRepository(app, storage, scope)
    }

    @After
    fun tearDown() {
        scope.cancel()
        vaultDirA.deleteRecursively()
        vaultDirB.deleteRecursively()
    }

    @Test
    fun vaultSetup_afterConnectedVaultBecomesUnavailable_unlocksForNewSelection() = runBlocking {
        val vm = VaultSetupViewModel(vaults)
        val collector = launch { vm.uiState.collect {} }
        try {
            vm.onFolderPicked(vaultDirA)
            vm.confirm()
            waitUntil { vm.uiState.value.connected }

            vaultDirA.deleteRecursively()
            vaults.refresh()
            waitUntil { vaults.status.value is VaultStatus.Unavailable }

            vm.onFolderPicked(vaultDirB)
            waitUntil { vm.uiState.value.selectedFolderName == vaultDirB.name }
            assertFalse(vm.uiState.value.connected)
            assertEquals(vaultDirB.name, vm.uiState.value.selectedFolderName)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun vaultSetup_whenVaultUnavailableDueToMissing_preservesFolderNameAndMapsMissingError() = runBlocking {
        val vm = VaultSetupViewModel(vaults)
        val collector = launch { vm.uiState.collect {} }
        try {
            vm.onFolderPicked(vaultDirA)
            vm.confirm()
            waitUntil { vm.uiState.value.connected }

            vaultDirA.deleteRecursively()
            vaults.refresh()
            waitUntil { vaults.status.value is VaultStatus.Unavailable }
            waitUntil { vm.uiState.value.error != null }

            assertEquals(vaultDirA.name, vm.uiState.value.currentFolderName)
            assertEquals(VaultSetupError.MISSING, vm.uiState.value.error)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun vaultSetup_whenVaultUnavailableDueToNoPermission_preservesFolderNameAndMapsPermissionError() = runBlocking {
        val vm = VaultSetupViewModel(vaults)
        val collector = launch { vm.uiState.collect {} }
        try {
            vm.onFolderPicked(vaultDirA)
            vm.confirm()
            waitUntil { vm.uiState.value.connected }

            shadowOf(app).denyPermissions(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            )
            vaults.refresh()
            waitUntil { vaults.status.value is VaultStatus.Unavailable }
            waitUntil { vm.uiState.value.error != null }

            assertEquals(vaultDirA.name, vm.uiState.value.currentFolderName)
            assertEquals(VaultSetupError.PERMISSION_STORAGE, vm.uiState.value.error)
        } finally {
            collector.cancel()
        }
    }

    private suspend fun waitUntil(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (predicate()) return
            delay(20.milliseconds)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("Timed out after ${timeoutMs}ms waiting for condition", predicate())
    }
}
