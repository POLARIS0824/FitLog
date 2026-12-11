package com.example.fitlog.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme

@Composable
fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    actions: (@Composable FlowRowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = scheme.errorContainer,
        contentColor = scheme.onErrorContainer,
    ) {
        Column(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = if (actions == null) 12.dp else 4.dp),
        ) {
            Row(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_info),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = message,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (actions != null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    content = actions,
                )
            }
        }
    }
}

@Composable
fun ErrorBannerAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
    ) {
        Text(label)
    }
}

@Preview(name = "ErrorBanner - 纯文本", showBackground = true)
@Composable
private fun ErrorBannerPreviewMessageOnly() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            ErrorBanner(
                message = "无法读取本地训练目录，请检查文件夹权限是否仍然有效。",
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "ErrorBanner - 含操作", showBackground = true)
@Composable
private fun ErrorBannerPreviewWithActions() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            ErrorBanner(
                message = "同步失败：远程存储凭证已过期，部分训练记录尚未上传。",
                modifier = Modifier.padding(16.dp),
                actions = {
                    ErrorBannerAction(label = "忽略", onClick = {})
                    ErrorBannerAction(label = "重试", onClick = {})
                },
            )
        }
    }
}

@Preview(name = "ErrorBanner - 深色", showBackground = true)
@Composable
private fun ErrorBannerPreviewDark() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            ErrorBanner(
                message = "网络连接中断，已暂停后台索引更新。",
                modifier = Modifier.padding(16.dp),
                actions = {
                    ErrorBannerAction(label = "重新连接", onClick = {})
                },
            )
        }
    }
}
