package com.example.fitlog.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.metadata
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.compose.NavigationBackHandler
import com.example.fitlog.FitLogApp
import com.example.fitlog.LaunchGate
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogBottomDock
import com.example.fitlog.core.ui.components.FitLogDockTab
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.LocalFitLogNavAnimatedContentScope
import com.example.fitlog.core.ui.components.LocalFitLogSharedTransitionScope
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.feature.analysis.AnalysisRoute
import com.example.fitlog.feature.analysis.AnalysisViewModel
import com.example.fitlog.feature.analysis.ExerciseHistoryRoute
import com.example.fitlog.feature.analysis.ExerciseHistoryViewModel
import com.example.fitlog.feature.analysis.ExerciseLibraryRoute
import com.example.fitlog.feature.analysis.ExerciseLibraryViewModel
import com.example.fitlog.feature.analysis.MonthlyArchiveRoute
import com.example.fitlog.feature.analysis.MonthlyArchiveViewModel
import com.example.fitlog.feature.calendar.CalendarRoute
import com.example.fitlog.feature.calendar.CalendarViewModel
import com.example.fitlog.feature.home.HomeRoute
import com.example.fitlog.feature.home.HomeViewModel
import com.example.fitlog.feature.onboarding.OnboardingRoute
import com.example.fitlog.feature.onboarding.OnboardingViewModel
import com.example.fitlog.feature.settings.SettingsRoute
import com.example.fitlog.feature.settings.SettingsViewModel
import com.example.fitlog.feature.template.TemplateEditRoute
import com.example.fitlog.feature.template.TemplateEditViewModel
import com.example.fitlog.feature.template.TemplateListRoute
import com.example.fitlog.feature.template.TemplateListViewModel
import com.example.fitlog.feature.today.TodayRoute
import com.example.fitlog.feature.today.TodayViewModel
import com.example.fitlog.feature.vault.VaultSetupRoute
import com.example.fitlog.feature.vault.VaultSetupViewModel
import java.time.LocalDate

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FitLogNavGraph(
    app: FitLogApp,
    launchGate: LaunchGate,
    modifier: Modifier = Modifier,
) {
    val status by app.vaults.status.collectAsStateWithLifecycle()
    val readyVault = (status as? VaultStatus.Ready)?.vault
    var templateCheck by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(readyVault?.rootPath) {
        if (readyVault == null) {
            templateCheck = null
        } else {
            templateCheck = readyVault.rootPath to app.trainingTemplates.hasSavedTemplates(readyVault)
        }
    }
    val hasSavedTemplates = if (readyVault != null && templateCheck?.first == readyVault.rootPath) {
        templateCheck?.second
    } else {
        null
    }
    val root = status.rootRoute(hasSavedTemplates)
    var initializedRoot by remember { mutableStateOf<FitLogRoute?>(null) }
    if (initializedRoot == null && root != null) {
        initializedRoot = root
    }

    if (root != null) {
        SideEffect(launchGate) {
            launchGate.release()
        }
    }
    val startRoute = initializedRoot
    if (startRoute == null) {
        FitLogLoadingPage(
            modifier = modifier.background(FitLogTokens.colors.paperBg),
            loading = launchGate.isReleased,
        )
        return
    }

    val backStack = rememberNavBackStack(startRoute)

    LaunchedEffect(root) {
        when {
            root == FitLogRoute.VaultSetup &&
                (backStack.size != 1 || backStack.lastOrNull() != FitLogRoute.VaultSetup) -> {
                backStack.clear()
                backStack.add(FitLogRoute.VaultSetup)
            }
            root == FitLogRoute.Onboarding &&
                (backStack.size != 1 || backStack.lastOrNull() != FitLogRoute.Onboarding) -> {
                backStack.clear()
                backStack.add(FitLogRoute.Onboarding)
            }
            root == FitLogRoute.Home &&
                backStack.size == 1 &&
                backStack.firstOrNull() == FitLogRoute.VaultSetup -> {
                backStack.clear()
                backStack.add(FitLogRoute.Home)
            }
        }
    }

    val vaultKey = readyVault?.id?.value.orEmpty()
    val homeViewModel: HomeViewModel = viewModel(
        key = "top_home/$vaultKey",
        factory = HomeViewModel.factory(
            vaults = app.vaults,
            diaryFileStore = app.diaryFiles,
            trainingTemplateStore = app.trainingTemplates,
            workoutIndex = app.workoutIndex,
            resources = app.resources,
            exerciseCatalog = app.exerciseCatalog,
        ),
    )
    val analysisViewModel: AnalysisViewModel = viewModel(
        key = "top_analysis/$vaultKey",
        factory = AnalysisViewModel.factory(
            vaults = app.vaults,
            workoutIndex = app.workoutIndex,
            exerciseCatalog = app.exerciseCatalog,
            analysisPreferences = app.analysisPreferences,
        ),
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        key = "top_settings/$vaultKey",
        factory = SettingsViewModel.factory(
            vaults = app.vaults,
            templateStore = app.trainingTemplates,
            catalogStore = app.exerciseCatalog,
            unmatchedCache = app.unmatchedCache,
            appPreferences = app.appPreferences,
            analysisPreferences = app.analysisPreferences,
        ),
    )

    val reducedMotion = FitLogMotion.isReduced
    val sharedFadeSpec = FitLogMotion.t2EnterSpec<Float>()
    val tabFadeSpec = FitLogMotion.t3EnterSpec<Float>()
    val pageOffsetSpec = FitLogMotion.t2OffsetSpec()
    val pageEnterFadeSpec = FitLogMotion.t2EnterSpec<Float>()
    val pageExitFadeSpec = FitLogMotion.t2ExitSpec<Float>()
    val predictivePopScaleSpec = FitLogMotion.t2FloatSpec()
    val sharedFadeTransform = remember(sharedFadeSpec) {
        fadeIn(sharedFadeSpec) togetherWith fadeOut(sharedFadeSpec)
    }
    val tabFadeTransform = remember(tabFadeSpec) {
        fadeIn(tabFadeSpec) togetherWith fadeOut(tabFadeSpec)
    }
    val reducedFadeTransform = remember {
        fadeIn(FitLogMotion.reducedFadeTween()) togetherWith fadeOut(FitLogMotion.reducedFadeTween())
    }
    val tabMetadata = remember(tabFadeTransform, reducedMotion) {
        val transform = if (reducedMotion) reducedFadeTransform else tabFadeTransform
        metadata {
            put(NavDisplay.TransitionKey) { transform }
            put(NavDisplay.PopTransitionKey) { transform }
            put(NavDisplay.PredictivePopTransitionKey) { transform }
        }
    }
    val fadeMetadata = remember(sharedFadeTransform, reducedMotion) {
        val transform = if (reducedMotion) reducedFadeTransform else sharedFadeTransform
        metadata {
            put(NavDisplay.TransitionKey) { transform }
            put(NavDisplay.PopTransitionKey) { transform }
            put(NavDisplay.PredictivePopTransitionKey) { transform }
        }
    }

    val pushRoute: (FitLogRoute) -> Unit = { target ->
        if (backStack.lastOrNull() != target) {
            backStack.add(target)
        }
    }

    val selectDockTab: (FitLogDockTab) -> Unit = { tab ->
        val target = when (tab) {
            FitLogDockTab.DIARY -> FitLogRoute.Home
            FitLogDockTab.ANALYSIS -> FitLogRoute.Analysis
            FitLogDockTab.SETTINGS -> FitLogRoute.Settings
        }
        if (backStack.lastOrNull() != target) {
            backStack.clear()
            backStack.add(FitLogRoute.Home)
            if (target != FitLogRoute.Home) {
                backStack.add(target)
            }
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
    val sharedTransitionScopeDecorator = remember {
        NavEntryDecorator<NavKey>(
            decorate = { entry ->
                val animatedScope = LocalNavAnimatedContentScope.current
                CompositionLocalProvider(LocalFitLogNavAnimatedContentScope provides animatedScope) {
                    entry.Content()
                }
            },
        )
    }
    val entryDecorators = remember(saveableStateHolderDecorator, viewModelStoreDecorator, sharedTransitionScopeDecorator) {
        listOf(saveableStateHolderDecorator, viewModelStoreDecorator, sharedTransitionScopeDecorator)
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
                        when {
                            hasSavedTemplates == false -> {
                                backStack.clear()
                                backStack.add(FitLogRoute.Onboarding)
                            }
                            backStack.size > 1 -> {
                                backStack.removeLastOrNull()
                            }
                            backStack.lastOrNull() != FitLogRoute.Home -> {
                                backStack.clear()
                                backStack.add(FitLogRoute.Home)
                            }
                        }
                    },
                    onBack = if (backStack.size > 1) onBack else null,
                    canCompleteNavigation = hasSavedTemplates != null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Onboarding>(
                clazzContentKey = { "onboarding" },
                metadata = fadeMetadata,
            ) {
                OnboardingRoute(
                    viewModel = viewModel(
                        factory = OnboardingViewModel.factory(
                            vaults = app.vaults,
                            catalogStore = app.exerciseCatalog,
                            templateStore = app.trainingTemplates,
                            storage = app.vaultStorage,
                            appPreferences = app.appPreferences,
                            analysisPreferences = app.analysisPreferences,
                        ),
                    ),
                    storage = app.vaultStorage,
                    onCompleted = {
                        val currentVault = (app.vaults.status.value as? VaultStatus.Ready)?.vault
                        currentVault?.let { templateCheck = it.rootPath to true }
                        backStack.clear()
                        backStack.add(FitLogRoute.Home)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Home>(
                clazzContentKey = { "home/$vaultKey" },
                metadata = tabMetadata,
            ) {
                HomeRoute(
                    viewModel = homeViewModel,
                    onOpenDiary = { date ->
                        pushRoute(FitLogRoute.Today(date.iso, TodayOrigin.Home))
                    },
                    onOpenToday = {
                        pushRoute(FitLogRoute.Today(origin = TodayOrigin.Other))
                    },
                    onOpenCalendar = {
                        pushRoute(FitLogRoute.Calendar)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Analysis>(
                clazzContentKey = { "analysis/$vaultKey" },
                metadata = tabMetadata,
            ) {
                AnalysisRoute(
                    viewModel = analysisViewModel,
                    onOpenExerciseHistory = { exerciseKey ->
                        pushRoute(FitLogRoute.ExerciseHistory(exerciseKey))
                    },
                    onOpenExerciseLibrary = {
                        pushRoute(FitLogRoute.ExerciseLibrary)
                    },
                    onOpenMonthlyTonnageArchive = {
                        pushRoute(FitLogRoute.MonthlyTonnageArchive)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Settings>(
                clazzContentKey = { "settings/$vaultKey" },
                metadata = tabMetadata,
            ) {
                SettingsRoute(
                    viewModel = settingsViewModel,
                    onOpenTemplates = {
                        pushRoute(FitLogRoute.TemplateList)
                    },
                    onOpenVaultSetup = {
                        pushRoute(FitLogRoute.VaultSetup)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.ExerciseLibrary>(
                clazzContentKey = { "exercise_library/$vaultKey" },
            ) {
                ExerciseLibraryRoute(
                    viewModel = viewModel(
                        factory = ExerciseLibraryViewModel.factory(
                            vaults = app.vaults,
                            workoutIndex = app.workoutIndex,
                            exerciseCatalog = app.exerciseCatalog,
                        ),
                    ),
                    onBack = onBack,
                    onOpenExerciseHistory = { exerciseKey ->
                        pushRoute(FitLogRoute.ExerciseHistory(exerciseKey))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.MonthlyTonnageArchive>(
                clazzContentKey = { "monthly_archive/$vaultKey" },
            ) {
                MonthlyArchiveRoute(
                    viewModel = viewModel(
                        factory = MonthlyArchiveViewModel.factory(
                            vaults = app.vaults,
                            workoutIndex = app.workoutIndex,
                            exerciseCatalog = app.exerciseCatalog,
                        ),
                    ),
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.ExerciseHistory>(
                clazzContentKey = { route ->
                    "exercise_history/$vaultKey/${route.exerciseKey}"
                },
            ) { route ->
                ExerciseHistoryRoute(
                    viewModel = viewModel(
                        factory = ExerciseHistoryViewModel.factory(
                            exerciseKey = route.exerciseKey,
                            vaults = app.vaults,
                            workoutIndex = app.workoutIndex,
                            exerciseCatalog = app.exerciseCatalog,
                            trainingTemplates = app.trainingTemplates,
                        ),
                    ),
                    onBack = onBack,
                    onOpenDiaryDate = { date ->
                        pushRoute(FitLogRoute.Today(date.iso, TodayOrigin.Other))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Calendar>(
                clazzContentKey = { "calendar/$vaultKey" },
            ) {
                CalendarRoute(
                    viewModel = viewModel(
                        factory = CalendarViewModel.factory(
                            vaults = app.vaults,
                            diaryFileStore = app.diaryFiles,
                            trainingTemplateStore = app.trainingTemplates,
                            exerciseCatalogStore = app.exerciseCatalog,
                        ),
                    ),
                    onBack = onBack,
                    onOpenRecord = { date ->
                        pushRoute(FitLogRoute.Today(date.iso, TodayOrigin.Calendar))
                    },
                    onBackfillDate = { date ->
                        pushRoute(FitLogRoute.Today(date.iso, TodayOrigin.Other))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Today>(
                clazzContentKey = { route ->
                    "today/$vaultKey/${route.dateIso ?: "current"}/${route.origin.name}"
                },
            ) { route ->
                val targetDate = route.dateIso?.let { DiaryDate.parseOrNull(it) }
                    ?: DiaryDate(LocalDate.now().toString())
                val sharedTransitionSource = when (route.origin) {
                    TodayOrigin.Home -> DiaryTransitionSource.Home
                    TodayOrigin.Calendar -> DiaryTransitionSource.Calendar
                    TodayOrigin.Other -> DiaryTransitionSource.Home
                }
                val enableShared = route.dateIso != null && route.origin != TodayOrigin.Other
                TodayRoute(
                    viewModel = viewModel(
                        factory = TodayViewModel.factory(
                            vaults = app.vaults,
                            diaryFileStore = app.diaryFiles,
                            exerciseCatalogStore = app.exerciseCatalog,
                            trainingTemplateStore = app.trainingTemplates,
                            targetDate = targetDate,
                            appPreferences = app.appPreferences,
                        ),
                    ),
                    onChangeVault = { pushRoute(FitLogRoute.VaultSetup) },
                    sharedTransitionDate = if (enableShared) targetDate else null,
                    sharedTransitionSource = sharedTransitionSource,
                    onManageTemplates = { pushRoute(FitLogRoute.TemplateList) },
                    onEditTemplate = { templateId ->
                        pushRoute(FitLogRoute.TemplateEdit(templateId.value))
                    },
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.TemplateList>(
                clazzContentKey = { "template_list/$vaultKey" },
            ) {
                TemplateListRoute(
                    viewModel = viewModel(
                        factory = TemplateListViewModel.factory(
                            app.vaults,
                            app.trainingTemplates,
                            app.exerciseCatalog,
                            app.diaryFiles,
                            app.unmatchedCache,
                        ),
                    ),
                    onBack = onBack,
                    onOpenTemplate = { templateId ->
                        pushRoute(FitLogRoute.TemplateEdit(templateId.value))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.TemplateEdit>(
                clazzContentKey = { route ->
                    "template_edit/$vaultKey/${route.templateId}"
                },
            ) { route ->
                TemplateEditRoute(
                    viewModel = viewModel(
                        factory = TemplateEditViewModel.factory(
                            templateId = TrainingTemplateId(route.templateId),
                            vaults = app.vaults,
                            templateStore = app.trainingTemplates,
                            catalogStore = app.exerciseCatalog,
                        ),
                    ),
                    onBack = onBack,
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

    val activeDockTab = when (backStack.lastOrNull()) {
        FitLogRoute.Home -> FitLogDockTab.DIARY
        FitLogRoute.Analysis -> FitLogDockTab.ANALYSIS
        FitLogRoute.Settings -> FitLogDockTab.SETTINGS
        else -> null
    }
    var lastDockTab by remember { mutableStateOf(FitLogDockTab.DIARY) }
    if (activeDockTab != null) {
        lastDockTab = activeDockTab
    }

    val directionMultiplier = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FitLogTokens.colors.paperBg),
    ) {
        SharedTransitionLayout(
            modifier = Modifier.fillMaxSize(),
        ) {
            CompositionLocalProvider(LocalFitLogSharedTransitionScope provides this) {
                NavDisplay(
                    sceneState = sceneState,
                    navigationEventState = sceneBackState,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        when {
                            reducedMotion -> reducedFadeTransform
                            isTopTabTransition() -> tabFadeTransform
                            isSharedElementTransition() -> sharedFadeTransform
                            else -> slideInHorizontally(
                                animationSpec = pageOffsetSpec,
                                initialOffsetX = { directionMultiplier * it },
                            ) togetherWith (
                                slideOutHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    targetOffsetX = { directionMultiplier * -it / 4 },
                                ) + fadeOut(pageExitFadeSpec)
                            )
                        }
                    },
                    popTransitionSpec = {
                        when {
                            reducedMotion -> reducedFadeTransform
                            isTopTabTransition() -> tabFadeTransform
                            isSharedElementTransition() -> sharedFadeTransform
                            else -> (
                                slideInHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    initialOffsetX = { directionMultiplier * -it / 4 },
                                ) + fadeIn(pageEnterFadeSpec)
                            ) togetherWith slideOutHorizontally(
                                animationSpec = pageOffsetSpec,
                                targetOffsetX = { directionMultiplier * it },
                            )
                        }
                    },
                    predictivePopTransitionSpec = {
                        when {
                            reducedMotion -> reducedFadeTransform
                            isTopTabTransition() -> tabFadeTransform
                            isSharedElementTransition() -> sharedFadeTransform
                            else -> (
                                slideInHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    initialOffsetX = { directionMultiplier * -it / 4 },
                                ) + fadeIn(pageEnterFadeSpec)
                            ) togetherWith (
                                slideOutHorizontally(
                                    animationSpec = pageOffsetSpec,
                                    targetOffsetX = { directionMultiplier * it },
                                ) + scaleOut(
                                    targetScale = 0.92f,
                                    animationSpec = predictivePopScaleSpec,
                                )
                            )
                        }
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = activeDockTab != null,
            enter = fadeIn(FitLogMotion.t3EnterSpec()) + slideInVertically(
                animationSpec = FitLogMotion.t2OffsetSpec(),
                initialOffsetY = { it / 2 },
            ),
            exit = fadeOut(FitLogMotion.t3ExitSpec()) + slideOutVertically(
                animationSpec = FitLogMotion.t2OffsetSpec(),
                targetOffsetY = { it / 2 },
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FitLogBottomDock(
                selectedTab = activeDockTab ?: lastDockTab,
                onSelectTab = selectDockTab,
                onNewLog = { pushRoute(FitLogRoute.Today(origin = TodayOrigin.Other)) },
            )
        }
    }
}

private fun AnimatedContentTransitionScope<Scene<NavKey>>.isTopTabTransition(): Boolean {
    val from = initialState.key
    val to = targetState.key
    return from.isTopTabRoute() && to.isTopTabRoute()
}

private fun AnimatedContentTransitionScope<Scene<NavKey>>.isSharedElementTransition(): Boolean {
    val from = initialState.key
    val to = targetState.key
    val isHomeToday = (from.isHomeRoute() && to.isTodayRoute(TodayOrigin.Home)) ||
        (from.isTodayRoute(TodayOrigin.Home) && to.isHomeRoute())
    val isCalendarToday = (from.isCalendarRoute() && to.isTodayRoute(TodayOrigin.Calendar)) ||
        (from.isTodayRoute(TodayOrigin.Calendar) && to.isCalendarRoute())
    val isOnboarding = from.isOnboardingRoute() || to.isOnboardingRoute()
    val isTemplateListEdit = (from.isTemplateListRoute() && to.isTemplateEditRoute()) ||
        (from.isTemplateEditRoute() && to.isTemplateListRoute())
    return isHomeToday || isCalendarToday || isOnboarding || isTemplateListEdit
}

private fun Any.isTopTabRoute(): Boolean =
    isHomeRoute() || isAnalysisRoute() || isSettingsRoute()

private fun Any.isHomeRoute(): Boolean =
    this is FitLogRoute.Home || (this is String && startsWith("home/"))

private fun Any.isAnalysisRoute(): Boolean =
    this is FitLogRoute.Analysis || (this is String && startsWith("analysis/"))

private fun Any.isSettingsRoute(): Boolean =
    this is FitLogRoute.Settings || (this is String && startsWith("settings/"))

private fun Any.isCalendarRoute(): Boolean =
    this is FitLogRoute.Calendar || (this is String && startsWith("calendar/"))

private fun Any.isOnboardingRoute(): Boolean =
    this is FitLogRoute.Onboarding || (this is String && startsWith("onboarding/"))

private fun Any.isTodayRoute(origin: TodayOrigin): Boolean =
    (this is FitLogRoute.Today && this.origin == origin) ||
        (this is String && startsWith("today/") && endsWith("/${origin.name}"))

private fun Any.isTemplateListRoute(): Boolean =
    this is FitLogRoute.TemplateList || (this is String && startsWith("template_list/"))

private fun Any.isTemplateEditRoute(): Boolean =
    this is FitLogRoute.TemplateEdit || (this is String && startsWith("template_edit/"))
