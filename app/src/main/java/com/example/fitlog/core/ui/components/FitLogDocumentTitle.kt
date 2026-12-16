package com.example.fitlog.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun FitLogDocumentTitle(
    text: String,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    color: Color = FitLogTokens.colors.ink,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    endContent: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val horizontalPadding = pageMargin() + 4.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .then(
                            if (onClick != null) {
                                Modifier.clickable(role = Role.Button, onClick = onClick)
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = color,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = titleModifier
                            .weight(1f, fill = false)
                            .semantics { heading() },
                    )
                    trailingIcon?.invoke()
                }
            }
            if (endContent != null) {
                Spacer(modifier = Modifier.width(12.dp))
                endContent()
            }
        }
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FitLogSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    endContent: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val horizontalPadding = pageMargin() + 4.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.inkSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (endContent != null) {
            Spacer(modifier = Modifier.width(12.dp))
            endContent()
        }
    }
}

@Preview(name = "FitLogDocumentTitle - 文档标题", showBackground = true, widthDp = 390)
@Composable
private fun FitLogDocumentTitlePreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Column {
                FitLogDocumentTitle(
                    text = "训练日志",
                    subtitle = "本月已训练 8 天 · 累计 32 个动作",
                )
                FitLogSectionHeader(text = "本周")
            }
        }
    }
}
