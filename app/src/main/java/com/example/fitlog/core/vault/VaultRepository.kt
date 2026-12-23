package com.example.fitlog.core.vault

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "fitlog_vault_settings")

class VaultRepository(
    context: Context,
    private val storage: VaultStorageAccess,
    scope: CoroutineScope,
) {
    private val dataStore = context.applicationContext.vaultDataStore
    private val refreshes = MutableStateFlow(0)

    val currentVault: Flow<Vault?> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.activeVault() }
        .distinctUntilChanged()

    val status: StateFlow<VaultStatus> = combine(currentVault, refreshes) { vault, _ -> statusOf(vault) }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.Eagerly, VaultStatus.Checking)

    fun refresh() {
        refreshes.update { it + 1 }
    }

    suspend fun connect(
        directory: File,
        createIfMissing: Boolean = false,
    ): VaultProblem? = withContext(Dispatchers.IO) {
        val problem = if (createIfMissing) {
            storage.ensureWritableDirectory(directory)
        } else {
            storage.problemWith(directory)
        }
        problem?.let { return@withContext it }
        val path = directory.canonicalPath
        dataStore.edit { preferences ->
            val idKey = idKeyFor(path)
            preferences[idKey] = preferences[idKey] ?: UUID.randomUUID().toString()
            preferences[ACTIVE_PATH] = path
        }
        null
    }

    suspend fun requireCurrentVault(): Vault = withContext(Dispatchers.IO) {
        val status = statusOf(currentVault.first())
        (status as? VaultStatus.Ready)?.vault ?: error("vault is not ready: $status")
    }

    private fun statusOf(vault: Vault?): VaultStatus {
        if (vault == null) return VaultStatus.None
        val problem = storage.problemWith(File(vault.rootPath)) ?: return VaultStatus.Ready(vault)
        return VaultStatus.Unavailable(vault, problem)
    }

    private fun Preferences.activeVault(): Vault? {
        val path = this[ACTIVE_PATH] ?: return null
        val id = this[idKeyFor(path)] ?: return null
        return Vault(VaultId(id), path)
    }

    private companion object {
        val ACTIVE_PATH = stringPreferencesKey("active_vault_path")
        fun idKeyFor(path: String) = stringPreferencesKey("vault_id_for:$path")
    }
}
