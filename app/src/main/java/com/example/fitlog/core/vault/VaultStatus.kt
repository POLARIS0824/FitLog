package com.example.fitlog.core.vault

import com.example.fitlog.core.model.Vault

enum class VaultProblem { NoPermission, NotMounted, OutsidePrimaryStorage, Missing, NotReadWritable }

sealed interface VaultStatus {
    data object Checking : VaultStatus
    data object None : VaultStatus
    data class Ready(val vault: Vault) : VaultStatus
    data class Unavailable(val vault: Vault, val problem: VaultProblem) : VaultStatus
}
