package com.example.fitlog.feature.onboarding.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.core.vault.AppThemeMode

private val OnboardingWeeklyTargetPresets = listOf(30, 40, 50, 60, 80)

@Composable
internal fun OnboardingPreferencesStep(
    themeMode: AppThemeMode,
    defaultWeightUnit: WeightUnit,
    weeklyTargetSets: Int,
    error: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
    onSelectWeeklyTargetSets: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.onboarding_prefs_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_prefs_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkSub,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(modifier = Modifier.height(24.dp))

        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                    )
                    FitLogSegmentedControl(
                        items = AppThemeMode.entries,
                        selectedItem = themeMode,
                        onSelectItem = onSelectThemeMode,
                        label = { mode ->
                            stringResource(
                                when (mode) {
                                    AppThemeMode.SYSTEM -> R.string.onboarding_theme_system
                                    AppThemeMode.LIGHT -> R.string.settings_theme_light
                                    AppThemeMode.DARK -> R.string.settings_theme_dark
                                },
                            )
                        },
                        height = 36.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FitLogDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_weight_unit_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    FitLogSegmentedControl(
                        items = WeightUnit.entries,
                        selectedItem = defaultWeightUnit,
                        onSelectItem = onSelectWeightUnit,
                        label = { unit ->
                            stringResource(
                                when (unit) {
                                    WeightUnit.KG -> R.string.exercise_unit_kg
                                    WeightUnit.LB -> R.string.exercise_unit_lb
                                },
                            )
                        },
                        height = 34.dp,
                        modifier = Modifier.width(120.dp),
                    )
                }

                FitLogDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_weekly_target_title),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.analysis_muscle_sets_count, weeklyTargetSets),
                            style = MaterialTheme.typography.labelLarge.tabular.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OnboardingWeeklyTargetPresets.forEach { preset ->
                            WeeklyTargetPresetChip(
                                sets = preset,
                                selected = preset == weeklyTargetSets,
                                onClick = { onSelectWeeklyTargetSets(preset) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = error,
            enter = fadeIn(FitLogMotion.t2EnterSpec()),
            exit = fadeOut(FitLogMotion.t3ExitSpec()),
        ) {
            FitLogErrorBanner(
                message = stringResource(R.string.onboarding_error_generic),
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun WeeklyTargetPresetChip(
    sets: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val bgColor = animateColorAsState(
        targetValue = if (selected) colors.primarySoft else colors.stone,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_target_chip_bg",
    )
    val textColor = animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else colors.inkSub,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_target_chip_text",
    )

    Box(
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(bgColor.value)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = sets.toString(),
            style = MaterialTheme.typography.labelMedium.tabular.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = { textColor.value },
            maxLines = 1,
        )
    }
}
