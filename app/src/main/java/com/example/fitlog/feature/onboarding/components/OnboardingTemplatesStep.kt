package com.example.fitlog.feature.onboarding.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

@Composable
internal fun OnboardingTemplatesStep(
    presets: List<TrainingTemplate>,
    selectedIds: Set<TrainingTemplateId>,
    enabled: Boolean,
    onTogglePreset: (TrainingTemplateId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.onboarding_templates_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_templates_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkSub,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                presets.forEachIndexed { index, preset ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    OnboardingTemplateRow(
                        template = preset,
                        selected = preset.id in selectedIds,
                        enabled = enabled,
                        onToggle = { onTogglePreset(preset.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTemplateRow(
    template: TrainingTemplate,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val labelColor = animateColorAsState(
        targetValue = if (selected) selectedColor else colors.ink,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_template_label_color",
    )
    val checkAlpha = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_template_check_alpha",
    )
    val checkScale = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_template_check_scale",
    )
    val musclesLabel = template.muscleGroups
        .take(3)
        .map { stringResource(it.localizedLabelRes()) }
        .joinToString(" / ")
    val countLabel = stringResource(R.string.onboarding_template_preset_count, template.exerciseIds.size)
    val subtitle = if (musclesLabel.isNotEmpty()) "$musclesLabel · $countLabel" else countLabel

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = selected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = template.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = { labelColor.value },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.tabular,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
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

private fun MuscleGroup.localizedLabelRes(): Int = when (this) {
    MuscleGroup.CHEST -> R.string.muscle_group_chest
    MuscleGroup.BACK -> R.string.muscle_group_back
    MuscleGroup.LEGS -> R.string.muscle_group_legs
    MuscleGroup.GLUTES -> R.string.muscle_group_glutes
    MuscleGroup.SHOULDERS -> R.string.muscle_group_shoulders
    MuscleGroup.BICEPS -> R.string.muscle_group_biceps
    MuscleGroup.TRICEPS -> R.string.muscle_group_triceps
    MuscleGroup.CORE -> R.string.muscle_group_core
    MuscleGroup.CARDIO -> R.string.muscle_group_cardio
}
