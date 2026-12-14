package com.example.fitlog.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.metadata
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.compose.NavigationBackHandler
import com.example.fitlog.FitLogApp
import com.example.fitlog.LaunchGate
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.feature.today.TodayRoute
import com.example.fitlog.feature.today.TodayViewModel
import com.example.fitlog.feature.vault.VaultSetupRoute
import com.example.fitlog.feature.vault.VaultSetupViewModel

@Composable
fun FitLogNavGraph(
    app: FitLogApp,
    launchGate: LaunchGate,
    modifier: Modifier = Modifier,
) {
    val status by app.vaults.status.collectAsStateWithLifecycle()
    val root = status.rootRoute()
    val readyVault = (status as? VaultStatus.Ready)?.vault

    if (root != null) {
        SideEffect(launchGate) {
            launchGate.release()
        }
    }
    if (root == null) {
        FitLogLoadingPage(
            modifier = modifier.background(FitLogTokens.colors.page),
            loading = launchGate.isReleased,
        )
        return
    }

    val backStack = rememberNavBackStack(root)

    SideEffect(root) {
        when {
            root == FitLogRoute.VaultSetup &&
                (backStack.size != 1 || backStack.lastOrNull() != FitLogRoute.VaultSetup) -> {
                backStack.clear()
                backStack.add(FitLogRoute.VaultSetup)
            }
            root == FitLogRoute.Today &&
                backStack.size == 1 &&
                backStack.firstOrNull() == FitLogRoute.VaultSetup -> {
                backStack.clear()
                backStack.add(FitLogRoute.Today)
            }
        }
    }

    val motion = MaterialTheme.motionScheme
    val fadeMetadata = remember(motion) {
        metadata {
            put(NavDisplay.TransitionKey) {
                fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
            }
            put(NavDisplay.PopTransitionKey) {
                fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
            }
            put(NavDisplay.PredictivePopTransitionKey) {
                fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
            }
        }
    }

    val pushRoute: (FitLogRoute) -> Unit = { target ->
        if (backStack.lastOrNull() != target) {
            backStack.add(target)
        }
    }

    val onBack = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        Unit
    }

    val saveableStateHolderDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>()
    val viewModelStoreDecorator = rememberViewModelStoreNavEntryDecorator<NavKey>()
    val entryDecorators = remember(saveableStateHolderDecorator, viewModelStoreDecorator) {
        listOf(saveableStateHolderDecorator, viewModelStoreDecorator)
    }

    val entries = rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = entryDecorators,
        entryProvider = entryProvider {
            entry<FitLogRoute.VaultSetup> {
                VaultSetupRoute(
                    viewModel = viewModel(
                        factory = VaultSetupViewModel.factory(app.vaults),
                    ),
                    storage = app.vaultStorage,
                    onConnected = {
                        if (backStack.size > 1 && backStack.firstOrNull() == FitLogRoute.Today) {
                            backStack.removeLastOrNull()
                        } else if (backStack.lastOrNull() != FitLogRoute.Today) {
                            backStack.clear()
                            backStack.add(FitLogRoute.Today)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Today>(
                clazzContentKey = { "today/${readyVault?.id?.value.orEmpty()}" },
                metadata = fadeMetadata,
            ) {
                TodayRoute(
                    viewModel = viewModel(
                        factory = TodayViewModel.factory(
                            app.vaults,
                            app.diaryFiles,
                            app.exerciseCatalog,
                            app.todayPreferences,
                        ),
                    ),
                    onChangeVault = { pushRoute(FitLogRoute.VaultSetup) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
    )

    val sceneStrategies = remember { listOf(SinglePaneSceneStrategy<NavKey>()) }
    val sceneState = rememberSceneState(
        entries = entries,
        sceneStrategies = sceneStrategies,
        onBack = onBack,
    )
    val sceneBackState = rememberNavigationEventState(sceneState)
    NavigationBackHandler(
        state = sceneBackState,
        isBackEnabled = backStack.size > 1,
        onBackCompleted = onBack,
    )

    val directionMultiplier = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    NavDisplay(
        sceneState = sceneState,
        navigationEventState = sceneBackState,
        modifier = modifier
            .fillMaxSize()
            .background(FitLogTokens.colors.page),
        transitionSpec = {
            slideInHorizontally(
                animationSpec = motion.defaultSpatialSpec(),
                initialOffsetX = { directionMultiplier * it },
            ) togetherWith (
                slideOutHorizontally(
                    animationSpec = motion.defaultSpatialSpec(),
                    targetOffsetX = { directionMultiplier * -it / 4 },
                ) + fadeOut(motion.defaultEffectsSpec())
            )
        },
        popTransitionSpec = {
            (
                slideInHorizontally(
                    animationSpec = motion.defaultSpatialSpec(),
                    initialOffsetX = { directionMultiplier * -it / 4 },
                ) + fadeIn(motion.defaultEffectsSpec())
            ) togetherWith slideOutHorizontally(
                animationSpec = motion.defaultSpatialSpec(),
                targetOffsetX = { directionMultiplier * it },
            )
        },
        predictivePopTransitionSpec = {
            (
                slideInHorizontally(
                    animationSpec = motion.defaultSpatialSpec(),
                    initialOffsetX = { directionMultiplier * -it / 4 },
                ) + fadeIn(motion.defaultEffectsSpec())
            ) togetherWith (
                slideOutHorizontally(
                    animationSpec = motion.defaultSpatialSpec(),
                    targetOffsetX = { directionMultiplier * it },
                ) + scaleOut(
                    targetScale = 0.92f,
                    animationSpec = motion.defaultSpatialSpec(),
                )
            )
        },
    )
}
