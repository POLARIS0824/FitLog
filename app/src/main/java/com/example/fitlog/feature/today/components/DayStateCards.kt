package com.example.fitlog.feature.today.components

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder

@Composable
fun EmptyWorkoutCard(
    needsFocus: Boolean,
    onPrimaryAction: () -> Unit,
    onSetRestDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryLabelRes = if (needsFocus) {
        R.string.today_empty_pick_focus
    } else {
        R.string.today_empty_add_first
    }

    DayStateActionStrip(
        primaryLabel = stringResource(primaryLabelRes),
        primaryIconRes = R.drawable.add_24px,
        onPrimaryClick = onPrimaryAction,
        secondaryLabel = stringResource(R.string.today_empty_set_rest),
        secondaryIconRes = R.drawable.bedtime_24px,
        onSecondaryClick = onSetRestDay,
        modifier = modifier,
    )
}

@Composable
fun RestDayCard(
    onSwitchToTraining: () -> Unit,
    onCancelRestDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DayStateActionStrip(
        primaryLabel = stringResource(R.string.today_rest_switch_to_train),
        primaryIconRes = R.drawable.swap_horiz_24px,
        onPrimaryClick = onSwitchToTraining,
        secondaryLabel = stringResource(R.string.today_rest_cancel),
        secondaryIconRes = R.drawable.undo_24px,
        onSecondaryClick = onCancelRestDay,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayStateActionStrip(
    primaryLabel: String,
    @DrawableRes primaryIconRes: Int,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String,
    @DrawableRes secondaryIconRes: Int,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val pillContentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    val zeroElevation = ButtonDefaults.buttonElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        focusedElevation = 0.dp,
        hoveredElevation = 0.dp,
        disabledElevation = 0.dp,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPrimaryClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = scheme.onPrimary,
                ),
                elevation = zeroElevation,
                contentPadding = pillContentPadding,
                modifier = Modifier.fitLogShadow(
                    level = FitLogShadow.PrimaryBlue,
                    shape = CircleShape,
                ),
            ) {
                Icon(
                    painter = painterResource(primaryIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Button(
                onClick = onSecondaryClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surface,
                    contentColor = colors.ink,
                ),
                border = fitLogSurfaceBorder(),
                elevation = zeroElevation,
                contentPadding = pillContentPadding,
                modifier = Modifier.fitLogShadow(
                    level = FitLogShadow.FloatingPill,
                    shape = CircleShape,
                ),
            ) {
                Icon(
                    painter = painterResource(secondaryIconRes),
                    contentDescription = null,
                    tint = colors.inkSub,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        FitLogDivider()
    }
}

@Preview(name = "空训练状态", showBackground = true, locale = "zh-rCN")
@Composable
private fun EmptyWorkoutCardPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            EmptyWorkoutCard(
                needsFocus = true,
                onPrimaryAction = {},
                onSetRestDay = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "休息日状态", showBackground = true, locale = "zh-rCN")
@Composable
private fun RestDayCardPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            RestDayCard(
                onSwitchToTraining = {},
                onCancelRestDay = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(
    name = "空训练状态 - 暗色",
    showBackground = true,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun EmptyWorkoutCardDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = FitLogTokens.colors.paperBg) {
            EmptyWorkoutCard(
                needsFocus = true,
                onPrimaryAction = {},
                onSetRestDay = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
