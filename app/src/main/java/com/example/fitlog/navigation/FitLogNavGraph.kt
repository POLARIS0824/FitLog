package com.example.fitlog.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.fitlog.core.ui.components.FitLogDockTab
import com.example.fitlog.core.ui.components.LocalFitLogNavAnimatedContentScope
import com.example.fitlog.core.ui.components.FitLogLoadingPage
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

    if (root != null) {
        SideEffect(launchGate) {
            launchGate.release()
        }
    }
    if (root == null) {
        FitLogLoadingPage(
            modifier = modifier.background(FitLogTokens.colors.paperBg),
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

    val reducedMotion = FitLogMotion.isReduced
    val sharedEnterSpec = FitLogMotion.t2EnterSpec<Float>()
    val sharedExitSpec = FitLogMotion.t3ExitSpec<Float>()
    val pageOffsetSpec = FitLogMotion.t2OffsetSpec()
    val pageEnterFadeSpec = FitLogMotion.t2EnterSpec<Float>()
    val pageExitFadeSpec = FitLogMotion.t2ExitSpec<Float>()
    val predictivePopScaleSpec = FitLogMotion.t2FloatSpec()
    val sharedFadeTransform = remember(sharedEnterSpec, sharedExitSpec) {
        fadeIn(sharedEnterSpec) togetherWith fadeOut(sharedExitSpec)
    }
    val reducedFadeTransform = remember {
        fadeIn(FitLogMotion.reducedFadeTween()) togetherWith fadeOut(FitLogMotion.reducedFadeTween())
    }
    val fadeMetadata = remember(sharedFadeTransform) {
        metadata {
            put(NavDisplay.TransitionKey) { sharedFadeTransform }
            put(NavDisplay.PopTransitionKey) { sharedFadeTransform }
            put(NavDisplay.PredictivePopTransitionKey) { sharedFadeTransform }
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
                            backStack.size > 1 && backStack.firstOrNull() == FitLogRoute.Home -> {
                                backStack.removeLastOrNull()
                            }
                            backStack.lastOrNull() != FitLogRoute.Home -> {
                                backStack.clear()
                                backStack.add(FitLogRoute.Home)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Onboarding>(
                clazzContentKey = { "onboarding/${readyVault?.id?.value.orEmpty()}" },
                metadata = fadeMetadata,
            ) {
                OnboardingRoute(
                    viewModel = viewModel(
                        factory = OnboardingViewModel.factory(
                            app.vaults,
                            app.exerciseCatalog,
                            app.trainingTemplates,
                        ),
                    ),
                    onCompleted = {
                        readyVault?.let { templateCheck = it.rootPath to true }
                        backStack.clear()
                        backStack.add(FitLogRoute.Home)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Home>(
                clazzContentKey = { "home/${readyVault?.id?.value.orEmpty()}" },
                metadata = fadeMetadata,
            ) {
                HomeRoute(
                    viewModel = viewModel(
                        factory = HomeViewModel.factory(
                            app.vaults,
                            app.diaryFiles,
                            app.trainingTemplates,
                        ),
                    ),
                    onOpenDiary = { date ->
                        pushRoute(FitLogRoute.Today(date.iso))
                    },
                    onOpenToday = {
                        pushRoute(FitLogRoute.Today())
                    },
                    onOpenCalendar = {
                        pushRoute(FitLogRoute.Calendar)
                    },
                    onSelectDockTab = { tab ->
                        when (tab) {
                            FitLogDockTab.DIARY -> Unit
                            FitLogDockTab.ANALYSIS -> pushRoute(FitLogRoute.Analysis)
                            FitLogDockTab.TEMPLATES -> pushRoute(FitLogRoute.TemplateList)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Analysis>(
                clazzContentKey = { "analysis/${readyVault?.id?.value.orEmpty()}" },
                metadata = fadeMetadata,
            ) {
                AnalysisRoute(
                    viewModel = viewModel(
                        factory = AnalysisViewModel.factory(
                            vaults = app.vaults,
                            workoutIndex = app.workoutIndex,
                            exerciseCatalog = app.exerciseCatalog,
                            analysisPreferences = app.analysisPreferences,
                        ),
                    ),
                    onBack = onBack,
                    onSelectDockTab = { tab ->
                        when (tab) {
                            FitLogDockTab.DIARY -> {
                                backStack.clear()
                                backStack.add(FitLogRoute.Home)
                            }
                            FitLogDockTab.ANALYSIS -> Unit
                            FitLogDockTab.TEMPLATES -> pushRoute(FitLogRoute.TemplateList)
                        }
                    },
                    onNewLog = {
                        pushRoute(FitLogRoute.Today())
                    },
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
            entry<FitLogRoute.ExerciseLibrary>(
                clazzContentKey = { "exercise_library/${readyVault?.id?.value.orEmpty()}" },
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
                clazzContentKey = { "monthly_archive/${readyVault?.id?.value.orEmpty()}" },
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
                    "exercise_history/${readyVault?.id?.value.orEmpty()}/${route.exerciseKey}"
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
                        pushRoute(FitLogRoute.Today(date.iso))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Calendar>(
                clazzContentKey = { "calendar/${readyVault?.id?.value.orEmpty()}" },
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
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<FitLogRoute.Today>(
                clazzContentKey = { route ->
                    "today/${readyVault?.id?.value.orEmpty()}/${route.dateIso ?: "current"}/${route.origin.name}"
                },
                metadata = fadeMetadata,
            ) { route ->
                val targetDate = route.dateIso?.let { DiaryDate.parseOrNull(it) }
                    ?: DiaryDate(LocalDate.now().toString())
                val sharedTransitionSource = when (route.origin) {
                    TodayOrigin.Home -> DiaryTransitionSource.Home
                    TodayOrigin.Calendar -> DiaryTransitionSource.Calendar
                }
                TodayRoute(
                    viewModel = viewModel(
                        factory = TodayViewModel.factory(
                            vaults = app.vaults,
                            diaryFileStore = app.diaryFiles,
                            exerciseCatalogStore = app.exerciseCatalog,
                            trainingTemplateStore = app.trainingTemplates,
                            targetDate = targetDate,
                        ),
                    ),
                    onChangeVault = { pushRoute(FitLogRoute.VaultSetup) },
                    sharedTransitionDate = if (route.dateIso != null) targetDate else null,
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
                clazzContentKey = { "template_list/${readyVault?.id?.value.orEmpty()}" },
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
                    "template_edit/${readyVault?.id?.value.orEmpty()}/${route.templateId}"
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

    val directionMultiplier = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    SharedTransitionLayout(
        modifier = modifier
            .fillMaxSize()
            .background(FitLogTokens.colors.paperBg),
    ) {
        CompositionLocalProvider(LocalFitLogSharedTransitionScope provides this) {
            NavDisplay(
                sceneState = sceneState,
                navigationEventState = sceneBackState,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    when {
                        reducedMotion -> reducedFadeTransform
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

private fun Any.isHomeRoute(): Boolean =
    this is FitLogRoute.Home || (this is String && startsWith("home/"))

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
