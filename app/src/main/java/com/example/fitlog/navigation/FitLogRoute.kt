package com.example.fitlog.navigation

import androidx.navigation3.runtime.NavKey
import com.example.fitlog.core.vault.VaultStatus
import kotlinx.serialization.Serializable

@Serializable
sealed interface FitLogRoute : NavKey {
    @Serializable
    data object VaultSetup : FitLogRoute

    @Serializable
    data object Onboarding : FitLogRoute

    @Serializable
    data object Home : FitLogRoute

    @Serializable
    data class Today(val dateIso: String? = null) : FitLogRoute

    @Serializable
    data object TemplateList : FitLogRoute

    @Serializable
    data class TemplateEdit(val templateId: String) : FitLogRoute
}

internal fun VaultStatus.rootRoute(hasSavedTemplates: Boolean? = null): FitLogRoute? = when (this) {
    VaultStatus.Checking -> null
    VaultStatus.None, is VaultStatus.Unavailable -> FitLogRoute.VaultSetup
    is VaultStatus.Ready -> when (hasSavedTemplates) {
        null -> null
        true -> FitLogRoute.Home
        false -> FitLogRoute.Onboarding
    }
}
