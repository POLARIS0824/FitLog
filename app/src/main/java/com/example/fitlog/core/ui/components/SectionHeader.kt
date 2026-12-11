package com.example.fitlog.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogTheme

object SectionHeaderDefaults {
    val ContentGap: Dp = 16.dp
    val GroupGap: Dp = 24.dp
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    first: Boolean = true,
    parentSpacing: Dp = 0.dp,
) {
    val top = if (first) 0.dp else SectionHeaderDefaults.GroupGap
    Text(
        text = title,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = (top - parentSpacing).coerceAtLeast(0.dp),
                bottom = (SectionHeaderDefaults.ContentGap - parentSpacing).coerceAtLeast(0.dp),
            )
            .semantics { heading() },
    )
}

@Preview(name = "SectionHeader - 分组标题", showBackground = true)
@Composable
private fun SectionHeaderPreviewLight() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp)) {
                SectionHeader(title = "外观与主题", first = true)
                Text(
                    text = "主题预设、动态配色与深色模式",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionHeader(title = "数据与同步", first = false)
                Text(
                    text = "本地目录、S3 同步与语义索引",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(name = "SectionHeader - 深色", showBackground = true)
@Composable
private fun SectionHeaderPreviewDark() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp)) {
                SectionHeader(title = "外观与主题", first = true)
                Text(
                    text = "主题预设、动态配色与深色模式",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionHeader(title = "数据与同步", first = false)
                Text(
                    text = "本地目录、S3 同步与语义索引",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
