package com.example.fitlog.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

enum class FitLogPillTone {
    Neutral,
    Accent,
    Caution,
}

@Composable
fun FitLogPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: FitLogPillTone = FitLogPillTone.Neutral,
    animateNumbers: Boolean = false,
    compact: Boolean = false,
    horizontalPadding: Dp = if (compact) 6.dp else 10.dp,
) {
    val colors = FitLogTokens.colors
    val containerColor = when (tone) {
        FitLogPillTone.Neutral -> colors.stone
        FitLogPillTone.Accent -> colors.primarySoft
        FitLogPillTone.Caution -> colors.cautionSoft
    }
    val contentColor = when (tone) {
        FitLogPillTone.Neutral -> colors.inkSub
        FitLogPillTone.Accent -> MaterialTheme.colorScheme.onPrimaryContainer
        FitLogPillTone.Caution -> colors.onCautionSoft
    }
    val baseStyle = if (compact) {
        MaterialTheme.typography.labelSmall.tabular
    } else {
        MaterialTheme.typography.labelMedium.tabular
    }
    val style = when (tone) {
        FitLogPillTone.Neutral -> baseStyle
        FitLogPillTone.Accent, FitLogPillTone.Caution -> baseStyle.copy(
            fontWeight = FontWeight.SemiBold,
        )
    }
    val verticalPadding = if (compact) 3.dp else 4.dp

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (animateNumbers) {
            FitLogRollingNumberText(
                text = text,
                style = style,
                color = { contentColor },
            )
        } else {
            Text(
                text = text,
                style = style,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FitLogPill(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    tone: FitLogPillTone = FitLogPillTone.Neutral,
) {
    val colors = FitLogTokens.colors
    val containerColor = when (tone) {
        FitLogPillTone.Neutral -> colors.stone
        FitLogPillTone.Accent -> colors.primarySoft
        FitLogPillTone.Caution -> colors.cautionSoft
    }
    val contentColor = when (tone) {
        FitLogPillTone.Neutral -> colors.inkSub
        FitLogPillTone.Accent -> MaterialTheme.colorScheme.onPrimaryContainer
        FitLogPillTone.Caution -> colors.onCautionSoft
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.tabular,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(name = "FitLogPill - 胶囊标签", showBackground = true)
@Composable
private fun FitLogPillPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FitLogPill(text = "5 动作")
                FitLogPill(text = "本月 5 练", tone = FitLogPillTone.Accent)
            }
        }
    }
}
