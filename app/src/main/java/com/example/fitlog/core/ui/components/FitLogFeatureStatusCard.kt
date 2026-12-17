package com.example.fitlog.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.TABULAR_FIGURES

enum class FeatureStatusTone { Default, Error }

@Immutable
sealed interface FeatureProgress {
    data object Indeterminate : FeatureProgress
    data class Determinate(val fraction: Float) : FeatureProgress
}

@Immutable
data class FeatureStatus(
    val label: String,
    val title: String,
    val detail: String,
    val tone: FeatureStatusTone = FeatureStatusTone.Default,
    val progress: FeatureProgress? = null,
    val note: String? = null,
)

private sealed interface StatusSlot {
    data object Loading : StatusSlot
    data object Hidden : StatusSlot
    data class Shown(val status: FeatureStatus) : StatusSlot
}

private data class StatusTransitionKey(
    val label: String,
    val title: String,
    val tone: FeatureStatusTone,
)

@Composable
fun FeatureStatusCard(
    status: FeatureStatus?,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    val reducedMotion = FitLogMotion.isReduced
    val enterSpec = FitLogMotion.t2EnterSpec<Float>()
    val scaleSpec = FitLogMotion.t2FloatSpec()
    val exitSpec = FitLogMotion.t3ExitSpec<Float>()
    val slot = when {
        loading -> StatusSlot.Loading
        status == null -> StatusSlot.Hidden
        else -> StatusSlot.Shown(status)
    }
    AnimatedContent(
        targetState = slot,
        modifier = modifier.fillMaxWidth(),
        contentKey = { target ->
            if (target is StatusSlot.Shown) {
                StatusTransitionKey(target.status.label, target.status.title, target.status.tone)
            } else {
                target
            }
        },
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
            } else {
                (fadeIn(enterSpec) + scaleIn(initialScale = 0.94f, animationSpec = scaleSpec)) togetherWith
                    fadeOut(exitSpec)
            }
        },
        label = "featureStatus",
    ) { target ->
        when (target) {
            StatusSlot.Loading -> Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                FitLogLoadingIndicator(loading = true)
            }
            StatusSlot.Hidden -> Unit
            is StatusSlot.Shown -> StatusCard(target.status)
        }
    }
}

@Composable
private fun StatusCard(status: FeatureStatus) {
    val colors = MaterialTheme.colorScheme
    val isError = status.tone == FeatureStatusTone.Error
    val cardContainer = if (isError) colors.errorContainer else colors.primaryContainer
    val cardContent = if (isError) colors.onErrorContainer else colors.onPrimaryContainer
    val labelContainer = if (isError) colors.error else colors.primary
    val labelContent = if (isError) colors.onError else colors.onPrimary
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = cardContainer,
            contentColor = cardContent,
        ),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = labelContainer, contentColor = labelContent, shape = CircleShape) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Text(
                text = status.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(color = colors.surface, contentColor = colors.onSurface, shape = CircleShape) {
                Text(
                    text = status.detail,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            when (val progress = status.progress) {
                is FeatureProgress.Determinate -> LinearWavyProgressIndicator(
                    progress = { progress.fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                FeatureProgress.Indeterminate -> LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                null -> Unit
            }
            status.note?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(name = "FeatureStatusCard - 默认状态", showBackground = true)
@Composable
private fun FeatureStatusCardPreviewDefault() {
    FitLogTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "VAULT",
                    title = "FitLog-Notes",
                    detail = "已连接本地目录 · 128 条训练记录",
                    note = "上次扫描于 2 分钟前完成",
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "FeatureStatusCard - 确定进度", showBackground = true)
@Composable
private fun FeatureStatusCardPreviewDeterminate() {
    FitLogTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "INDEX",
                    title = "正在建立本地索引",
                    detail = "84 / 128 文件 (65%)",
                    progress = FeatureProgress.Determinate(0.65f),
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "FeatureStatusCard - 不确定进度", showBackground = true)
@Composable
private fun FeatureStatusCardPreviewIndeterminate() {
    FitLogTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "SYNC",
                    title = "正在对比远端变更",
                    detail = "正在获取对象列表…",
                    progress = FeatureProgress.Indeterminate,
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "FeatureStatusCard - 错误状态", showBackground = true)
@Composable
private fun FeatureStatusCardPreviewError() {
    FitLogTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "SYNC",
                    title = "同步失败",
                    detail = "远端签名验证未通过",
                    tone = FeatureStatusTone.Error,
                    note = "请检查 Access Key 与 Bucket 配置",
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "FeatureStatusCard - 加载中", showBackground = true)
@Composable
private fun FeatureStatusCardPreviewLoading() {
    FitLogTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeatureStatusCard(
                status = null,
                loading = true,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "FeatureStatusCard - 深色", showBackground = true)
@Composable
private fun FeatureStatusCardPreviewDark() {
    FitLogTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "SYNC",
                    title = "同步完成",
                    detail = "上传 12 项 · 拉取 4 项",
                    progress = FeatureProgress.Determinate(1f),
                    note = "耗时 3.2 秒",
                ),
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
