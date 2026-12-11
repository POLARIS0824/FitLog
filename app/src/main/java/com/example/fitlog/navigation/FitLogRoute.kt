package com.example.fitlog.navigation

import androidx.navigation3.runtime.NavKey
import com.example.fitlog.core.vault.VaultStatus
import kotlinx.serialization.Serializable

@Serializable
sealed interface FitLogRoute : NavKey {
    @Serializable
    data object VaultSetup : FitLogRoute

    @Serializable
    data object Today : FitLogRoute
}

internal fun VaultStatus.rootRoute(): FitLogRoute? = when (this) {
    VaultStatus.Checking -> null
    VaultStatus.None, is VaultStatus.Unavailable -> FitLogRoute.VaultSetup
    is VaultStatus.Ready -> FitLogRoute.Today
}
