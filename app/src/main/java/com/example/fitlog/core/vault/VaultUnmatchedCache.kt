package com.example.fitlog.core.vault

import com.example.fitlog.core.model.Vault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VaultUnmatchedCache(
    diaryFiles: DiaryFileStore,
    scope: CoroutineScope,
    catalogStore: ExerciseCatalogStore? = null,
    templateStore: TrainingTemplateStore? = null,
) {
    private val reports = MutableStateFlow<Map<String, VaultUnmatchedReport>>(emptyMap())
    private val _invalidations = MutableSharedFlow<String>(extraBufferCapacity = 64)

    init {
        scope.launch {
            diaryFiles.changes.collect { event ->
                reports.update { it - event.vaultKey }
                _invalidations.tryEmit(event.vaultKey)
            }
        }
        if (catalogStore != null) {
            scope.launch {
                catalogStore.changes.collect { vaultKey ->
                    reports.update { it - vaultKey }
                    _invalidations.tryEmit(vaultKey)
                }
            }
        }
        if (templateStore != null) {
            scope.launch {
                templateStore.changes.collect { vaultKey ->
                    reports.update { it - vaultKey }
                    _invalidations.tryEmit(vaultKey)
                }
            }
        }
    }

    fun observeInvalidations(vault: Vault): Flow<Unit> {
        val key = canonicalVaultKey(vault)
        return _invalidations.filter { it == key }.map { }
    }

    fun observe(vault: Vault): Flow<VaultUnmatchedReport?> {
        val key = canonicalVaultKey(vault)
        return reports.map { it[key] }
    }

    fun get(vault: Vault): VaultUnmatchedReport? = reports.value[canonicalVaultKey(vault)]

    fun put(vault: Vault, report: VaultUnmatchedReport) {
        reports.update { it + (canonicalVaultKey(vault) to report) }
    }

    fun invalidate(vault: Vault) {
        val key = canonicalVaultKey(vault)
        reports.update { it - key }
        _invalidations.tryEmit(key)
    }
}
