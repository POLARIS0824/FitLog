package com.example.fitlog.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.ui.format.formatSameLoadCapsule
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

private val InactiveCapsuleMaxWidth = 160.dp

@Composable
fun FitLogInactiveCapsulesSummary(
    displayCapsules: List<List<SetGroup>>,
    primaryCapsuleModifier: Modifier = Modifier,
) {
    if (displayCapsules.isEmpty()) return
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val primaryCapsule = displayCapsules.first()
    val overflowCount = displayCapsules.size - 1
    val capsuleText = formatSameLoadCapsule(
        groups = primaryCapsule,
        loadColor = colors.ink,
        repsColor = colors.inkSub,
    )

    if (overflowCount > 0) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InactivePrimaryCapsule(
                text = capsuleText,
                modifier = primaryCapsuleModifier,
            )
            Text(
                text = stringResource(R.string.exercise_capsule_more_groups, overflowCount),
                style = MaterialTheme.typography.labelSmall.tabular,
                color = scheme.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(colors.primarySoft, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    } else {
        InactivePrimaryCapsule(
            text = capsuleText,
            modifier = primaryCapsuleModifier,
        )
    }
}

@Composable
private fun InactivePrimaryCapsule(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.tabular,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        modifier = modifier
            .widthIn(max = InactiveCapsuleMaxWidth)
            .background(FitLogTokens.colors.stone, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
