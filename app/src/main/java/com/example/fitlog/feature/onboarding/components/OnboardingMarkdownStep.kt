package com.example.fitlog.feature.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.onboarding.OnboardingSandboxState
import com.example.fitlog.feature.onboarding.formatMarkdownPreview
import com.example.fitlog.feature.today.api.ExerciseDatabaseCard

@Composable
internal fun OnboardingMarkdownStep(
    sandbox: OnboardingSandboxState,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val markdownPreview = remember(sandbox.exercises, sandbox.focusLabel, sandbox.demoDate) {
        sandbox.formatMarkdownPreview()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.onboarding_markdown_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_markdown_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkSub,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        ExerciseDatabaseCard(
            exercises = sandbox.exercises,
            activeExerciseId = sandbox.activeExercise.localId,
            activeGroupIndex = sandbox.safeActiveGroupIndex,
            onSelectExercise = {},
            onSelectGroup = { _, _ -> },
            onRemoveGroup = { _, _ -> },
            onDeleteExercise = {},
            onAddExercise = {},
            swipeEnabled = false,
            showAddRow = false,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.arrow_back_24px),
                contentDescription = null,
                tint = colors.inkSub,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = -90f },
            )
            Text(
                text = stringResource(R.string.onboarding_markdown_connector),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSub,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        FitLogCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.description_24px),
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "${sandbox.demoDate.iso}.md",
                        style = MaterialTheme.typography.labelMedium.tabular.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = colors.inkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    FitLogPill(
                        text = stringResource(R.string.onboarding_markdown_exportable),
                        tone = FitLogPillTone.Accent,
                        compact = true,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(colors.stone)
                        .padding(14.dp),
                ) {
                    Text(
                        text = markdownPreview,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = colors.ink,
                    )
                }
            }
        }
    }
}
