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
    data object Analysis : FitLogRoute

    @Serializable
    data object Settings : FitLogRoute

    @Serializable
    data object ExerciseLibrary : FitLogRoute

    @Serializable
    data object MonthlyTonnageArchive : FitLogRoute

    @Serializable
    data class ExerciseHistory(val exerciseKey: String) : FitLogRoute

    @Serializable
    data object Calendar : FitLogRoute

    @Serializable
    data class Today(
        val dateIso: String? = null,
        val origin: TodayOrigin = TodayOrigin.Home,
    ) : FitLogRoute

    @Serializable
    data object TemplateList : FitLogRoute

    @Serializable
    data class TemplateEdit(val templateId: String) : FitLogRoute
}

@Serializable
enum class TodayOrigin {
    Home,
    Calendar,
    Other,
}

internal fun VaultStatus.rootRoute(hasSavedTemplates: Boolean? = null): FitLogRoute? = when (this) {
    VaultStatus.Checking -> null
    VaultStatus.None -> FitLogRoute.Onboarding
    is VaultStatus.Unavailable -> FitLogRoute.VaultSetup
    is VaultStatus.Ready -> when (hasSavedTemplates) {
        null -> null
        true -> FitLogRoute.Home
        false -> FitLogRoute.Onboarding
    }
}
