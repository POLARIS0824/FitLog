package com.example.fitlog.feature.today.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

private val StateCardShape = RoundedCornerShape(16.dp)

@Composable
fun EmptyWorkoutCard(
    needsFocus: Boolean,
    onPrimaryAction: () -> Unit,
    onSetRestDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val subtitleRes = if (needsFocus) {
        R.string.today_empty_pick_focus_subtitle
    } else {
        R.string.today_empty_has_focus_subtitle
    }
    val primaryLabelRes = if (needsFocus) {
        R.string.today_empty_pick_focus
    } else {
        R.string.today_empty_add_first
    }
    val primaryIconRes = if (needsFocus) {
        R.drawable.tune_24px
    } else {
        R.drawable.add_24px
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = StateCardShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.today_empty_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.ink,
                )
                Text(
                    text = stringResource(subtitleRes),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    ),
                    color = colors.inkSub,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPrimaryAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = Color.White,
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                    ),
                    modifier = Modifier.heightIn(min = 42.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Icon(
                        painter = painterResource(primaryIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(primaryLabelRes),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }

                Button(
                    onClick = onSetRestDay,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.stone,
                        contentColor = colors.ink,
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                    ),
                    modifier = Modifier.heightIn(min = 42.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.self_improvement_24px),
                        contentDescription = null,
                        tint = colors.inkSub,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.today_empty_set_rest),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun RestDayCard(
    onSwitchToTraining: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = StateCardShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = colors.primarySoft,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.self_improvement_24px),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.today_rest_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.today_rest_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    ),
                    color = colors.inkSub,
                )
            }

            Button(
                onClick = onSwitchToTraining,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.stone,
                    contentColor = colors.ink,
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.today_rest_switch_to_train),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Preview(name = "空训练卡片", showBackground = true, locale = "zh-rCN")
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

@Preview(name = "休息日卡片", showBackground = true, locale = "zh-rCN")
@Composable
private fun RestDayCardPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            RestDayCard(
                onSwitchToTraining = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(
    name = "空训练卡片 - 暗色",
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
