package com.example.fitlog.feature.onboarding

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

@Composable
fun OnboardingRoute(
    viewModel: OnboardingViewModel,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnCompleted by rememberUpdatedState(onCompleted)

    LaunchedEffect(uiState.completed) {
        if (uiState.completed) {
            currentOnCompleted()
        }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = uiState.isSaving,
        onBackCompleted = {},
    )

    OnboardingScreen(
        state = uiState,
        onTogglePreset = viewModel::togglePreset,
        onConfirm = viewModel::confirm,
        modifier = modifier,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onTogglePreset: (TrainingTemplateId) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.paperBg,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                )
                .consumeWindowInsets(innerPadding)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = pageMargin()),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 24.dp, bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_title),
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.inkSub,
                )
                Spacer(modifier = Modifier.height(24.dp))
                FitLogCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        state.presets.forEachIndexed { index, preset ->
                            if (index > 0) {
                                FitLogDivider()
                            }
                            OnboardingPresetRow(
                                name = preset.name,
                                exerciseCount = preset.exerciseIds.size,
                                selected = preset.id in state.selectedIds,
                                enabled = !state.isSaving,
                                onToggle = { onTogglePreset(preset.id) },
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = state.error,
                    enter = fadeIn(motion.defaultEffectsSpec()),
                    exit = fadeOut(motion.fastEffectsSpec()),
                ) {
                    FitLogErrorBanner(
                        message = stringResource(R.string.onboarding_error_generic),
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            FitLogSheetPrimaryButton(
                text = when {
                    state.isSaving -> stringResource(R.string.onboarding_saving)
                    state.selectedIds.isEmpty() -> stringResource(R.string.onboarding_confirm_empty)
                    else -> stringResource(R.string.onboarding_confirm, state.selectedIds.size)
                },
                onClick = onConfirm,
                enabled = state.canConfirm,
            )
        }
    }
}

@Composable
private fun OnboardingPresetRow(
    name: String,
    exerciseCount: Int,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val labelColor = animateColorAsState(
        targetValue = if (selected) selectedColor else colors.ink,
        animationSpec = motion.fastEffectsSpec(),
        label = "onboarding_preset_label_color",
    )
    val checkAlpha = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.fastEffectsSpec(),
        label = "onboarding_preset_check_alpha",
    )
    val checkScale = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.fastSpatialSpec(),
        label = "onboarding_preset_check_scale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = selected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = name,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = { labelColor.value },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.focus_exercise_count, exerciseCount),
            style = MaterialTheme.typography.labelMedium.tabular,
            color = colors.inkSub,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            painter = painterResource(R.drawable.check_24px),
            contentDescription = null,
            tint = selectedColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    val scale = 0.75f + 0.25f * checkScale.value
                    alpha = checkAlpha.value
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

private val PreviewPresets = listOf(
    TrainingTemplate(
        id = TrainingTemplateId("preset_chest_triceps"),
        name = "胸肌与三头",
        exerciseIds = List(6) { ExerciseId("e_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_back_biceps"),
        name = "背部与二头",
        exerciseIds = List(5) { ExerciseId("e_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_legs_core"),
        name = "腿部与核心",
        exerciseIds = List(5) { ExerciseId("e_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_push"),
        name = "推日",
        exerciseIds = List(5) { ExerciseId("e_$it") },
    ),
)

@Preview(name = "Onboarding - 浅色", showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun OnboardingLightPreview() {
    FitLogTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                presets = PreviewPresets,
                selectedIds = setOf(
                    TrainingTemplateId("preset_chest_triceps"),
                    TrainingTemplateId("preset_back_biceps"),
                ),
            ),
            onTogglePreset = {},
            onConfirm = {},
        )
    }
}

@Preview(
    name = "Onboarding - 深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 780,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun OnboardingDarkPreview() {
    FitLogTheme(darkTheme = true) {
        OnboardingScreen(
            state = OnboardingUiState(
                presets = PreviewPresets,
                selectedIds = setOf(
                    TrainingTemplateId("preset_chest_triceps"),
                    TrainingTemplateId("preset_back_biceps"),
                ),
            ),
            onTogglePreset = {},
            onConfirm = {},
        )
    }
}
