package com.example.fitlog.feature.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.vault.VaultProblem
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Selection {
    data object None : Selection
    data class Pending(val directory: File) : Selection
    data class Connecting(val directory: File) : Selection
}

private data class LocalState(
    val selection: Selection = Selection.None,
    val error: VaultSetupError? = null,
    val connectedPath: String? = null,
) {
    fun isLocked(status: VaultStatus): Boolean {
        val readyPath = (status as? VaultStatus.Ready)?.vault?.rootPath
        val stillConnected = connectedPath != null && readyPath == connectedPath
        return stillConnected || selection is Selection.Connecting
    }
}

class VaultSetupViewModel(private val vaults: VaultRepository) : ViewModel() {
    private val local = MutableStateFlow(LocalState())

    val uiState: StateFlow<VaultSetupUiState> = combine(
        vaults.status, local, ::toUiState
    ).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        toUiState(vaults.status.value, local.value),
    )

    init {
        viewModelScope.launch {
            vaults.status.collect { status ->
                val readyPath = (status as? VaultStatus.Ready)?.vault?.rootPath
                local.update { state ->
                    if (state.connectedPath != null && readyPath != state.connectedPath) {
                        state.copy(connectedPath = null)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun onFolderPicked(directory: File) {
        val status = vaults.status.value
        local.update {
            if (it.isLocked(status)) {
                it
            } else {
                it.copy(selection = Selection.Pending(directory), error = null, connectedPath = null)
            }
        }
    }

    fun showError(error: VaultSetupError) {
        val status = vaults.status.value
        local.update {
            if (it.isLocked(status)) it else it.copy(error = error, connectedPath = null)
        }
    }

    fun clearError() {
        local.update { it.copy(error = null) }
    }

    fun confirm() {
        val status = vaults.status.value
        val state = local.value
        if (state.isLocked(status)) return
        when (val selection = state.selection) {
            is Selection.Pending -> connect(selection.directory)
            Selection.None -> (status as? VaultStatus.Ready)?.let { ready ->
                local.update { it.copy(connectedPath = ready.vault.rootPath) }
            }
            is Selection.Connecting -> Unit
        }
    }

    private fun connect(directory: File) {
        local.update { it.copy(selection = Selection.Connecting(directory), error = null) }
        viewModelScope.launch {
            var connectError: VaultSetupError? = null
            val connectedPath = try {
                val problem = vaults.connect(directory)
                if (problem == null) {
                    withContext(Dispatchers.IO) { directory.canonicalPath }
                } else {
                    connectError = problem.toSetupError()
                    null
                }
            } catch (_: IOException) {
                connectError = VaultSetupError.GENERIC
                null
            }
            local.update {
                if (connectedPath != null) {
                    it.copy(selection = Selection.None, connectedPath = connectedPath)
                } else {
                    it.copy(
                        selection = Selection.Pending(directory),
                        error = connectError ?: VaultSetupError.GENERIC,
                    )
                }
            }
        }
    }

    private fun VaultProblem.toSetupError(): VaultSetupError = when (this) {
        VaultProblem.NoPermission -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            VaultSetupError.PERMISSION_ALL_FILES
        } else {
            VaultSetupError.PERMISSION_STORAGE
        }
        VaultProblem.NotMounted -> VaultSetupError.NOT_MOUNTED
        VaultProblem.Missing -> VaultSetupError.MISSING
        VaultProblem.NotReadWritable -> VaultSetupError.NOT_READ_WRITABLE
        VaultProblem.OutsidePrimaryStorage -> VaultSetupError.OUTSIDE_PRIMARY_STORAGE
    }

    companion object {
        fun factory(vaults: VaultRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { VaultSetupViewModel(vaults) }
        }
    }
}

private fun VaultProblem.toUnavailableSetupError(): VaultSetupError = when (this) {
    VaultProblem.NoPermission -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        VaultSetupError.PERMISSION_ALL_FILES
    } else {
        VaultSetupError.PERMISSION_STORAGE
    }
    VaultProblem.NotMounted -> VaultSetupError.NOT_MOUNTED
    VaultProblem.Missing -> VaultSetupError.MISSING
    VaultProblem.NotReadWritable -> VaultSetupError.NOT_READ_WRITABLE
    VaultProblem.OutsidePrimaryStorage -> VaultSetupError.OUTSIDE_PRIMARY_STORAGE
}

private fun toUiState(status: VaultStatus, local: LocalState): VaultSetupUiState {
    val selected = when (val selection = local.selection) {
        is Selection.Pending -> selection.directory
        is Selection.Connecting -> selection.directory
        Selection.None -> null
    }
    val ready = (status as? VaultStatus.Ready)?.vault
    val unavailable = status as? VaultStatus.Unavailable
    return VaultSetupUiState(
        isInitializing = status is VaultStatus.Checking,
        currentFolderName = ready?.name ?: unavailable?.vault?.name,
        selectedFolderName = selected?.name,
        isBusy = local.selection is Selection.Connecting,
        error = local.error
            ?: unavailable?.takeIf { selected == null }?.problem?.toUnavailableSetupError(),
        connected = local.connectedPath != null && ready?.rootPath == local.connectedPath,
    )
}
