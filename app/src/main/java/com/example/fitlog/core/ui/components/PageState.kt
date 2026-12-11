package com.example.fitlog.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme

@Composable
fun LoadingPage(
    modifier: Modifier = Modifier,
    loading: Boolean = true,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DelayedLoadingIndicator(loading = loading)
    }
}

@Composable
fun MessagePage(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = pageMargin(), vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .semantics { if (isError) liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isError) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                if (supportingText != null) {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction, shapes = ButtonDefaults.shapes()) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Preview(name = "LoadingPage - 加载中", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun LoadingPagePreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            LoadingPage()
        }
    }
}

@Preview(name = "MessagePage - 空状态", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun MessagePagePreviewEmpty() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            MessagePage(
                title = "暂无训练分析数据",
                supportingText = "记录至少两次训练后，即可在此查看动作负荷与频率趋势。",
                actionLabel = "去记录训练",
                onAction = {},
            )
        }
    }
}

@Preview(name = "MessagePage - 错误状态", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun MessagePagePreviewError() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            MessagePage(
                title = "无法打开本地目录",
                supportingText = "文件夹权限已失效或目录已被移动，请重新授权。",
                isError = true,
                actionLabel = "重新选择",
                onAction = {},
            )
        }
    }
}

@Preview(name = "MessagePage - 深色", showBackground = true, widthDp = 412, heightDp = 600)
@Composable
private fun MessagePagePreviewDark() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            MessagePage(
                title = "加载失败",
                supportingText = "读取 Markdown 索引时发生错误。",
                isError = true,
                actionLabel = "重试",
                onAction = {},
            )
        }
    }
}
