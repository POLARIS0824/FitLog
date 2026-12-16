package com.example.fitlog.navigation

import android.content.res.Configuration
import com.example.fitlog.R
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.vault.TodayPreferencesStore
import com.example.fitlog.core.vault.VaultProblem
import com.example.fitlog.core.vault.VaultStatus
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class FitLogRouteTest {
    @Test
    fun rootRoute_resolvesVaultSetupOnboardingAndToday() {
        val vault = Vault(VaultId("vault-1"), "/storage/emulated/0/FitLog")

        assertNull(VaultStatus.Checking.rootRoute())
        assertEquals(FitLogRoute.VaultSetup, VaultStatus.None.rootRoute())
        assertEquals(
            FitLogRoute.VaultSetup,
            VaultStatus.Unavailable(vault, VaultProblem.NoPermission).rootRoute(),
        )
        assertNull(VaultStatus.Ready(vault).rootRoute(hasSavedTemplates = null))
        assertEquals(
            FitLogRoute.Onboarding,
            VaultStatus.Ready(vault).rootRoute(hasSavedTemplates = false),
        )
        assertEquals(
            FitLogRoute.Today,
            VaultStatus.Ready(vault).rootRoute(hasSavedTemplates = true),
        )
    }

    @Test
    fun localizedStrings_resolveInBothEnglishAndChinese() {
        val app = RuntimeEnvironment.getApplication()
        val enConfig = Configuration(app.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val zhConfig = Configuration(app.resources.configuration).apply { setLocale(Locale.SIMPLIFIED_CHINESE) }

        val enContext = app.createConfigurationContext(enConfig)
        val zhContext = app.createConfigurationContext(zhConfig)

        assertEquals("No training planned", enContext.getString(R.string.today_pick_focus))
        assertEquals("今日尚未安排训练", zhContext.getString(R.string.today_pick_focus))

        assertEquals(
            listOf("Great", "Steady", "Tired"),
            TodayPreferencesStore(enContext).defaultMoodLabels(),
        )
        assertEquals(
            listOf("状态很好", "平平淡淡", "有点疲惫"),
            TodayPreferencesStore(zhContext).defaultMoodLabels(),
        )
    }
}
