package com.example.fitlog.feature.onboarding.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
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
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.feature.template.api.WeightBasisPill

@Composable
internal fun OnboardingExercisesStep(
    selectedTemplates: List<TrainingTemplate>,
    activeTemplate: TrainingTemplate?,
    selectedExerciseIds: Set<ExerciseId>,
    exerciseCatalog: List<ExerciseDefinition>,
    weightModeOverrides: Map<ExerciseId, WeightMode>,
    enabled: Boolean,
    onSelectTab: (TrainingTemplateId) -> Unit,
    onToggleExercise: (TrainingTemplateId, ExerciseId) -> Unit,
    onSelectWeightMode: (ExerciseId, WeightMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val catalogById = remember(exerciseCatalog) {
        exerciseCatalog.associateBy { it.id }
    }
    val activeExercises = remember(activeTemplate, catalogById) {
        activeTemplate?.exerciseIds?.mapNotNull { catalogById[it] }.orEmpty()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.onboarding_exercises_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_exercises_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkSub,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(modifier = Modifier.height(18.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(selectedTemplates, key = { it.id.value }) { template ->
                val isActive = template.id == activeTemplate?.id
                TemplateFilterChip(
                    label = template.name,
                    selected = isActive,
                    onClick = { onSelectTab(template.id) },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (activeTemplate != null) {
            FitLogCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    activeExercises.forEachIndexed { index, exercise ->
                        if (index > 0) {
                            FitLogDivider()
                        }
                        val isChecked = exercise.id in selectedExerciseIds
                        val resolvedMode = weightModeOverrides[exercise.id]
                            ?: WeightMode.fromBasis(exercise.defaultBasis)
                        OnboardingExerciseRow(
                            name = exercise.canonicalName,
                            mode = resolvedMode,
                            checked = isChecked,
                            enabled = enabled,
                            onToggle = { onToggleExercise(activeTemplate.id, exercise.id) },
                            onSelectMode = { mode -> onSelectWeightMode(exercise.id, mode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val containerColor = animateColorAsState(
        targetValue = if (selected) colors.primary else colors.stone,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_tab_chip_bg",
    )
    val contentColor = animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else colors.inkSub,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_tab_chip_text",
    )

    Box(
        modifier = Modifier
            .then(
                if (selected) {
                    Modifier.fitLogShadow(level = FitLogShadow.PrimaryBlue, shape = CircleShape)
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .background(containerColor.value)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = { contentColor.value },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OnboardingExerciseRow(
    name: String,
    mode: WeightMode,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onSelectMode: (WeightMode) -> Unit,
) {
    val colors = FitLogTokens.colors
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val labelColor = animateColorAsState(
        targetValue = if (checked) colors.ink else colors.inkMuted,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_exercise_label_color",
    )
    val checkAlpha = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_exercise_check_alpha",
    )
    val checkScale = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "onboarding_exercise_check_scale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = name,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
            ),
            color = { labelColor.value },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Spacer(modifier = Modifier.width(8.dp))

        WeightBasisPill(
            mode = mode,
            enabled = enabled,
            onSelectMode = onSelectMode,
        )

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
