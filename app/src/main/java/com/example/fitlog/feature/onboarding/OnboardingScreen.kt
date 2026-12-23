package com.example.fitlog.feature.onboarding

import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.vault.AppThemeMode
import com.example.fitlog.core.vault.VaultStorageAccess
import com.example.fitlog.feature.onboarding.components.OnboardingExercisesStep
import com.example.fitlog.feature.onboarding.components.OnboardingKeyboardSpotlightOverlay
import com.example.fitlog.feature.onboarding.components.OnboardingKeyboardStep
import com.example.fitlog.feature.onboarding.components.OnboardingMarkdownStep
import com.example.fitlog.feature.onboarding.components.OnboardingPreferencesStep
import com.example.fitlog.feature.onboarding.components.OnboardingSpotlightState
import com.example.fitlog.feature.onboarding.components.OnboardingTemplatesStep
import com.example.fitlog.feature.onboarding.components.OnboardingVaultStep
import com.example.fitlog.feature.onboarding.components.OnboardingWelcomeStep
import com.example.fitlog.feature.today.api.EntryField
import com.example.fitlog.feature.vault.api.VaultSetupError
import com.example.fitlog.feature.vault.api.rememberVaultFolderChooser
import com.example.fitlog.feature.vault.api.rememberVaultPermissionRequester

@Composable
fun OnboardingRoute(
    viewModel: OnboardingViewModel,
    storage: VaultStorageAccess,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val missingPermissionError = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        VaultSetupError.PERMISSION_ALL_FILES
    } else {
        VaultSetupError.PERMISSION_STORAGE
    }
    val chooseFolder = rememberVaultFolderChooser(
        storage = storage,
        onPicked = viewModel::onFolderPicked,
        onError = viewModel::showVaultError,
    )
    val requestPermission = rememberVaultPermissionRequester(
        storage = storage,
        onResult = { granted -> viewModel.onPermissionResult(granted, missingPermissionError) },
        onError = viewModel::showVaultError,
    )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshStoragePermission()
    }

    LaunchedEffect(uiState.completed) {
        if (uiState.completed) {
            currentOnCompleted()
        }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = uiState.isSaving || uiState.isConnectingVault || uiState.canGoBack,
        onBackCompleted = {
            if (!uiState.isSaving && !uiState.isConnectingVault && uiState.canGoBack) {
                viewModel.previousStep()
            }
        },
    )

    OnboardingScreen(
        state = uiState,
        onBack = viewModel::previousStep,
        onSkip = viewModel::skipCurrentPhase,
        onPrimaryAction = {
            if (uiState.step == OnboardingStep.VaultConnect && !uiState.hasStoragePermission) {
                viewModel.clearVaultError()
                requestPermission()
            } else {
                viewModel.nextStep()
            }
        },
        onChangeFolder = {
            viewModel.clearVaultError()
            chooseFolder()
        },
        onAdvanceTour = viewModel::advanceKeyboardTour,
        onDismissTour = viewModel::dismissKeyboardTour,
        onRestartTour = viewModel::restartKeyboardTour,
        onSandboxSelectExercise = viewModel::onSandboxSelectExercise,
        onSandboxSelectGroup = viewModel::onSandboxSelectGroup,
        onSandboxRemoveGroup = viewModel::onSandboxRemoveGroup,
        onSandboxSetExercisePickerOpen = viewModel::onSandboxSetExercisePickerOpen,
        onSandboxSwitchExercise = viewModel::onSandboxSwitchExercise,
        onSandboxSelectLoadMode = viewModel::onSandboxSelectLoadMode,
        onSandboxFocusField = viewModel::onSandboxFocusField,
        onSandboxAddSetGroup = viewModel::onSandboxAddSetGroup,
        onSandboxInputDigit = viewModel::onSandboxInputDigit,
        onSandboxInputDecimal = viewModel::onSandboxInputDecimal,
        onSandboxBackspace = viewModel::onSandboxBackspace,
        onSandboxClearField = viewModel::onSandboxClearField,
        onSandboxStepField = viewModel::onSandboxStepField,
        onSandboxFinish = viewModel::onSandboxFinish,
        onTogglePreset = viewModel::togglePreset,
        onSelectTemplateTab = viewModel::selectTemplateTab,
        onToggleExercise = viewModel::toggleExercise,
        onSelectExerciseWeightMode = viewModel::setExerciseWeightMode,
        onSelectThemeMode = viewModel::selectThemeMode,
        onSelectWeightUnit = viewModel::selectDefaultWeightUnit,
        onSelectWeeklyTargetSets = viewModel::selectWeeklyTargetSets,
        modifier = modifier,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onPrimaryAction: () -> Unit,
    onChangeFolder: () -> Unit,
    onAdvanceTour: () -> Unit,
    onDismissTour: () -> Unit,
    onRestartTour: () -> Unit,
    onSandboxSelectExercise: (String) -> Unit,
    onSandboxSelectGroup: (String, Int) -> Unit,
    onSandboxRemoveGroup: (String, Int) -> Unit,
    onSandboxSetExercisePickerOpen: (Boolean) -> Unit,
    onSandboxSwitchExercise: (ExerciseDefinition) -> Unit,
    onSandboxSelectLoadMode: (WeightMode) -> Unit,
    onSandboxFocusField: (EntryField) -> Unit,
    onSandboxAddSetGroup: () -> Unit,
    onSandboxInputDigit: (Char) -> Unit,
    onSandboxInputDecimal: () -> Unit,
    onSandboxBackspace: () -> Unit,
    onSandboxClearField: () -> Unit,
    onSandboxStepField: (Int) -> Unit,
    onSandboxFinish: () -> Unit,
    onTogglePreset: (TrainingTemplateId) -> Unit,
    onSelectTemplateTab: (TrainingTemplateId) -> Unit,
    onToggleExercise: (TrainingTemplateId, ExerciseId) -> Unit,
    onSelectExerciseWeightMode: (ExerciseId, WeightMode) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
    onSelectWeeklyTargetSets: (Int) -> Unit,
    modifier: Modifier = Modifier,
    keyboardScrollState: ScrollState = rememberScrollState(),
) {
    val colors = FitLogTokens.colors
    val layoutDirection = LocalLayoutDirection.current
    val reducedMotion = FitLogMotion.isReduced
    val spotlightState = remember { OnboardingSpotlightState() }

    FitLogPopoverHost(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { spotlightState.updateRoot(it) },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.paperBg,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        start = innerPadding.calculateStartPadding(layoutDirection),
                        end = innerPadding.calculateEndPadding(layoutDirection),
                        bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    )
                    .consumeWindowInsets(innerPadding)
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = PageMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = pageMargin()),
            ) {
                OnboardingTopBar(
                    step = state.step,
                    onSkip = onSkip,
                    enabled = !state.isSaving && !state.isConnectingVault,
                )

                AnimatedContent(
                    targetState = state.step,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { spotlightState.updateViewport(it) },
                    transitionSpec = {
                        FitLogMotion.directionalContentTransform(
                            forward = targetState.ordinal >= initialState.ordinal,
                            reduced = reducedMotion,
                        )
                    },
                    label = "onboarding_step_content",
                ) { currentStep ->
                    when (currentStep) {
                        OnboardingStep.Welcome -> OnboardingWelcomeStep()
                        OnboardingStep.KeyboardDemo -> OnboardingKeyboardStep(
                            sandbox = state.sandbox,
                            tourStep = state.tourStep,
                            isTourActive = state.isTourActive,
                            spotlightState = spotlightState,
                            onAdvanceTour = onAdvanceTour,
                            onDismissTour = onDismissTour,
                            onRestartTour = onRestartTour,
                            onSelectExercise = onSandboxSelectExercise,
                            onSelectGroup = onSandboxSelectGroup,
                            onRemoveGroup = onSandboxRemoveGroup,
                            onSetExercisePickerOpen = onSandboxSetExercisePickerOpen,
                            onSwitchExercise = onSandboxSwitchExercise,
                            onSelectLoadMode = onSandboxSelectLoadMode,
                            onFocusField = onSandboxFocusField,
                            onAddSetGroup = onSandboxAddSetGroup,
                            onInputDigit = onSandboxInputDigit,
                            onInputDecimal = onSandboxInputDecimal,
                            onBackspace = onSandboxBackspace,
                            onClearField = onSandboxClearField,
                            onStepField = onSandboxStepField,
                            onFinish = onSandboxFinish,
                            scrollState = keyboardScrollState,
                        )
                        OnboardingStep.MarkdownPreview -> OnboardingMarkdownStep(
                            sandbox = state.sandbox,
                        )
                        OnboardingStep.VaultConnect -> OnboardingVaultStep(
                            targetDisplayPath = state.targetDisplayPath,
                            hasStoragePermission = state.hasStoragePermission,
                            isConnecting = state.isConnectingVault,
                            error = state.vaultError,
                            onChangeFolder = onChangeFolder,
                        )
                        OnboardingStep.SelectTemplates -> OnboardingTemplatesStep(
                            presets = state.presets,
                            selectedIds = state.selectedIds,
                            enabled = !state.isSaving,
                            onTogglePreset = onTogglePreset,
                        )
                        OnboardingStep.ConfirmExercises -> {
                            val activeTemplate = state.activeTemplateForExerciseStep
                            val selectedExerciseIds = activeTemplate?.let { template ->
                                state.selectedExercisesByTemplate[template.id] ?: template.exerciseIds.toSet()
                            }.orEmpty()
                            OnboardingExercisesStep(
                                selectedTemplates = state.selectedTemplatesInOrder,
                                activeTemplate = activeTemplate,
                                selectedExerciseIds = selectedExerciseIds,
                                exerciseCatalog = state.exerciseCatalog,
                                weightModeOverrides = state.weightModeOverrides,
                                enabled = !state.isSaving,
                                onSelectTab = onSelectTemplateTab,
                                onToggleExercise = onToggleExercise,
                                onSelectWeightMode = onSelectExerciseWeightMode,
                            )
                        }
                        OnboardingStep.Preferences -> OnboardingPreferencesStep(
                            themeMode = state.themeMode,
                            defaultWeightUnit = state.defaultWeightUnit,
                            weeklyTargetSets = state.weeklyTargetSets,
                            error = state.error,
                            onSelectThemeMode = onSelectThemeMode,
                            onSelectWeightUnit = onSelectWeightUnit,
                            onSelectWeeklyTargetSets = onSelectWeeklyTargetSets,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OnboardingBottomControls(
                    state = state,
                    onBack = onBack,
                    onPrimaryAction = onPrimaryAction,
                )
            }
        }

        AnimatedVisibility(
            visible = state.step == OnboardingStep.KeyboardDemo &&
                state.isTourActive &&
                !state.sandbox.isExercisePickerOpen,
            enter = fadeIn(FitLogMotion.t3EnterSpec()),
            exit = fadeOut(FitLogMotion.t3ExitSpec()),
            modifier = Modifier.matchParentSize(),
        ) {
            OnboardingKeyboardSpotlightOverlay(
                tourStep = state.tourStep,
                spotlightState = spotlightState,
            )
        }
    }
}

@Composable
private fun OnboardingTopBar(
    step: OnboardingStep,
    onSkip: () -> Unit,
    enabled: Boolean,
) {
    val colors = FitLogTokens.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
    ) {
        FitLogPill(
            text = stringResource(
                R.string.onboarding_step_fraction,
                step.stepNumber,
                OnboardingStep.entries.size,
            ),
            tone = FitLogPillTone.Neutral,
            modifier = Modifier.align(Alignment.Center),
        )

        AnimatedVisibility(
            visible = step.showSkip,
            enter = fadeIn(FitLogMotion.t3EnterSpec()),
            exit = fadeOut(FitLogMotion.t3ExitSpec()),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onSkip,
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_skip),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.inkSub,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingBottomControls(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OnboardingStep.entries.forEach { step ->
                val isCurrent = step == state.step
                val dotWidth by animateDpAsState(
                    targetValue = if (isCurrent) 22.dp else 6.dp,
                    animationSpec = FitLogMotion.t2SpringSpec(),
                    label = "onboarding_dot_width",
                )
                val dotColor by animateColorAsState(
                    targetValue = if (isCurrent) colors.primary else colors.keyMuted,
                    animationSpec = FitLogMotion.t3EnterSpec(),
                    label = "onboarding_dot_color",
                )
                Box(
                    modifier = Modifier
                        .size(width = dotWidth, height = 6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.canGoBack) {
                FitLogFloatingIconButton(
                    onClick = onBack,
                    enabled = !state.isSaving && !state.isConnectingVault,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back_24px),
                        contentDescription = stringResource(R.string.common_back),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            val buttonLabel = when (state.step) {
                OnboardingStep.VaultConnect -> when {
                    state.isConnectingVault -> stringResource(R.string.vault_setup_connecting)
                    state.hasStoragePermission -> stringResource(R.string.onboarding_vault_connect_continue)
                    else -> stringResource(R.string.onboarding_vault_authorize_continue)
                }
                OnboardingStep.SelectTemplates -> if (state.selectedIds.isEmpty()) {
                    stringResource(R.string.onboarding_confirm_empty)
                } else {
                    stringResource(R.string.onboarding_continue)
                }
                OnboardingStep.Preferences -> if (state.isSaving) {
                    stringResource(R.string.onboarding_saving)
                } else {
                    stringResource(R.string.onboarding_finish)
                }
                else -> stringResource(R.string.onboarding_continue)
            }
            val showTrailingIcon = !state.isSaving && !state.isConnectingVault &&
                !(state.step == OnboardingStep.SelectTemplates && state.selectedIds.isEmpty())
            val isFinishStep = state.step == OnboardingStep.Preferences

            Button(
                onClick = onPrimaryAction,
                enabled = state.canAdvanceCurrentStep,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = scheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .then(
                        if (state.canAdvanceCurrentStep) {
                            Modifier.fitLogShadow(FitLogShadow.PrimaryBlue, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showTrailingIcon) {
                        if (isFinishStep) {
                            Icon(
                                painter = painterResource(R.drawable.check_24px),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back_24px),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = 180f },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val PreviewCatalog = listOf(
    ExerciseDefinition(
        id = ExerciseId("barbell_bench_press"),
        canonicalName = "平板杠铃卧推",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("dumbbell_incline_bench_press"),
        canonicalName = "上斜哑铃卧推",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.PER_SIDE,
    ),
    ExerciseDefinition(
        id = ExerciseId("cable_triceps_pushdown"),
        canonicalName = "绳索下压",
        primaryMuscle = MuscleGroup.TRICEPS,
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("parallel_bar_dips"),
        canonicalName = "双杠臂屈伸",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.BODYWEIGHT,
    ),
)

private val PreviewTemplates = listOf(
    TrainingTemplate(
        id = TrainingTemplateId("preset_chest_triceps"),
        name = "胸肌与三头",
        muscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS),
        exerciseIds = PreviewCatalog.map { it.id },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_back_biceps"),
        name = "背部与二头",
        muscleGroups = listOf(MuscleGroup.BACK, MuscleGroup.BICEPS),
        exerciseIds = PreviewCatalog.take(3).map { it.id },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_legs_core"),
        name = "腿部与核心",
        muscleGroups = listOf(MuscleGroup.LEGS, MuscleGroup.GLUTES, MuscleGroup.CORE),
        exerciseIds = PreviewCatalog.take(3).map { it.id },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_shoulders"),
        name = "肩部专练",
        muscleGroups = listOf(MuscleGroup.SHOULDERS),
        exerciseIds = PreviewCatalog.take(2).map { it.id },
    ),
)

private fun previewStateFor(step: OnboardingStep): OnboardingUiState = OnboardingUiState(
    step = step,
    presets = PreviewTemplates,
    selectedIds = setOf(
        TrainingTemplateId("preset_chest_triceps"),
        TrainingTemplateId("preset_back_biceps"),
        TrainingTemplateId("preset_legs_core"),
    ),
    selectedExercisesByTemplate = mapOf(
        TrainingTemplateId("preset_chest_triceps") to setOf(
            ExerciseId("barbell_bench_press"),
            ExerciseId("dumbbell_incline_bench_press"),
            ExerciseId("cable_triceps_pushdown"),
        ),
    ),
    activeTemplateTabId = TrainingTemplateId("preset_chest_triceps"),
    exerciseCatalog = PreviewCatalog,
)

@Composable
private fun OnboardingPreviewHost(
    state: OnboardingUiState,
    darkTheme: Boolean = false,
    initialScrollPx: Int = 0,
) {
    FitLogTheme(darkTheme = darkTheme) {
        OnboardingScreen(
            state = state,
            onBack = {},
            onSkip = {},
            onPrimaryAction = {},
            onChangeFolder = {},
            onAdvanceTour = {},
            onDismissTour = {},
            onRestartTour = {},
            onSandboxSelectExercise = {},
            onSandboxSelectGroup = { _, _ -> },
            onSandboxRemoveGroup = { _, _ -> },
            onSandboxSetExercisePickerOpen = {},
            onSandboxSwitchExercise = {},
            onSandboxSelectLoadMode = {},
            onSandboxFocusField = {},
            onSandboxAddSetGroup = {},
            onSandboxInputDigit = {},
            onSandboxInputDecimal = {},
            onSandboxBackspace = {},
            onSandboxClearField = {},
            onSandboxStepField = {},
            onSandboxFinish = {},
            onTogglePreset = {},
            onSelectTemplateTab = {},
            onToggleExercise = { _, _ -> },
            onSelectExerciseWeightMode = { _, _ -> },
            onSelectThemeMode = {},
            onSelectWeightUnit = {},
            onSelectWeeklyTargetSets = {},
            keyboardScrollState = rememberScrollState(initial = initialScrollPx),
        )
    }
}

@Preview(name = "1_Welcome_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep1WelcomeLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.Welcome))
}

@Preview(
    name = "1_Welcome_ZH_Dark",
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun PreviewStep1WelcomeDark() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.Welcome), darkTheme = true)
}

@Preview(name = "1_Welcome_EN_360", showBackground = true, widthDp = 360, heightDp = 800, locale = "en")
@Composable
private fun PreviewStep1WelcomeEn() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.Welcome))
}

@Preview(name = "2_Keyboard_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep2KeyboardLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.KeyboardDemo))
}

@Preview(
    name = "2_Keyboard_ZH_Dark",
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun PreviewStep2KeyboardDark() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.KeyboardDemo), darkTheme = true)
}

@Preview(name = "2_Keyboard_Short_Top", showBackground = true, widthDp = 360, heightDp = 640, locale = "zh-rCN")
@Composable
private fun PreviewStep2KeyboardShortTop() {
    OnboardingPreviewHost(
        state = previewStateFor(OnboardingStep.KeyboardDemo).copy(tourStep = KeyboardTourStep.StepWeight),
        initialScrollPx = 0,
    )
}

@Preview(name = "2_Keyboard_Short_Scrolled", showBackground = true, widthDp = 360, heightDp = 640, locale = "zh-rCN")
@Composable
private fun PreviewStep2KeyboardShortScrolled() {
    OnboardingPreviewHost(
        state = previewStateFor(OnboardingStep.KeyboardDemo).copy(tourStep = KeyboardTourStep.FinishKey),
        initialScrollPx = 420,
    )
}

@Preview(name = "2_Keyboard_EN_Wrapped3Groups", showBackground = true, widthDp = 390, heightDp = 844, locale = "en")
@Composable
private fun PreviewStep2KeyboardEnWrapped() {
    val baseState = previewStateFor(OnboardingStep.KeyboardDemo)
    val bench = baseState.sandbox.exercises.first()
    val wrappedBench = bench.copy(
        groups = listOf(
            com.example.fitlog.core.model.SetGroup(
                load = com.example.fitlog.core.model.Load.Weighted(50.0, com.example.fitlog.core.model.WeightUnit.KG, WeightBasis.TOTAL),
                sets = 2,
                reps = com.example.fitlog.core.model.RepsSpec.Uniform(8),
            ),
            com.example.fitlog.core.model.SetGroup(
                load = com.example.fitlog.core.model.Load.Weighted(12.0, com.example.fitlog.core.model.WeightUnit.KG, WeightBasis.TOTAL),
                sets = 4,
                reps = com.example.fitlog.core.model.RepsSpec.Uniform(5),
            ),
            com.example.fitlog.core.model.SetGroup(
                load = com.example.fitlog.core.model.Load.Weighted(15.0, com.example.fitlog.core.model.WeightUnit.KG, WeightBasis.PER_SIDE),
                sets = 4,
                reps = com.example.fitlog.core.model.RepsSpec.Uniform(5),
            ),
        ),
    )
    OnboardingPreviewHost(
        state = baseState.copy(
            tourStep = KeyboardTourStep.LoadMode,
            sandbox = baseState.sandbox.copy(
                exercises = listOf(wrappedBench) + baseState.sandbox.exercises.drop(1),
                activeGroupIndex = 2,
            ),
        ),
    )
}

@Preview(name = "3_Markdown_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep3MarkdownLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.MarkdownPreview))
}

@Preview(name = "4_Vault_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep4VaultLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.VaultConnect))
}

@Preview(name = "5_Templates_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep5TemplatesLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.SelectTemplates))
}

@Preview(name = "6_Exercises_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep6ExercisesLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.ConfirmExercises))
}

@Preview(name = "7_Prefs_ZH_Light", showBackground = true, widthDp = 412, heightDp = 892, locale = "zh-rCN")
@Composable
private fun PreviewStep7PrefsLight() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.Preferences))
}

@Preview(
    name = "7_Prefs_ZH_Dark",
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun PreviewStep7PrefsDark() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.Preferences), darkTheme = true)
}

@Preview(name = "7_Prefs_EN_360", showBackground = true, widthDp = 360, heightDp = 800, locale = "en")
@Composable
private fun PreviewStep7PrefsEn() {
    OnboardingPreviewHost(previewStateFor(OnboardingStep.Preferences))
}
