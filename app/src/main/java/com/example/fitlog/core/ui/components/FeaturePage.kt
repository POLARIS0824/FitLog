@file:OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.example.fitlog.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

enum class FeatureActionStyle { Filled, Tonal }

@Composable
fun FeaturePage(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    actions: (@Composable FlowRowScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    topBar: (@Composable (TopAppBarScrollBehavior) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { topBar?.invoke(scrollBehavior) },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = if (actions != null) innerPadding.calculateBottomPadding() + 24.dp else 0.dp,
                )
                .consumeWindowInsets(innerPadding)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .padding(
                    start = pageMargin(),
                    end = pageMargin(),
                ),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        top = if (topBar == null) 24.dp else 8.dp,
                        bottom = if (actions == null) innerPadding.calculateBottomPadding() + 24.dp else 0.dp,
                    ),
            ) {
                FeatureHeader(iconRes = iconRes, title = title, subtitle = subtitle)
                Spacer(Modifier.height(32.dp))
                content()
            }
            if (actions != null) {
                Spacer(Modifier.height(16.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions,
                )
            }
        }
    }
}

@Composable
fun FlowRowScope.FeatureAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: FeatureActionStyle = FeatureActionStyle.Filled,
    enabled: Boolean = true,
    @DrawableRes iconRes: Int? = null,
) {
    val height = ButtonDefaults.MediumContainerHeight
    val buttonModifier = modifier.weight(1f).heightIn(min = height)
    val label: @Composable () -> Unit = {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        }
        Text(
            text = text,
            style = ButtonDefaults.textStyleFor(height),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    when (style) {
        FeatureActionStyle.Filled -> Button(
            onClick = onClick,
            enabled = enabled,
            shapes = ButtonDefaults.shapesFor(height),
            modifier = buttonModifier,
            contentPadding = ButtonDefaults.contentPaddingFor(height),
        ) { label() }
        FeatureActionStyle.Tonal -> FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            shapes = ButtonDefaults.shapesFor(height),
            modifier = buttonModifier,
            contentPadding = ButtonDefaults.contentPaddingFor(height),
        ) { label() }
    }
}

@Composable
private fun FeatureHeader(@DrawableRes iconRes: Int, title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.size(88.dp).background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialShapes.Cookie9Sided.toShape(),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            style = FitLogTokens.type.heroTitle,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "FeaturePage - 仅正文", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun FeaturePagePreviewContentOnly() {
    FitLogTheme(dynamicColor = false) {
        FeaturePage(
            iconRes = R.drawable.ic_note,
            title = "Semantic search",
            subtitle = "Index this vault on-device and answer questions with citations.",
            actions = null,
        ) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "INDEX",
                    title = "1,284 passages indexed",
                    detail = "Updated 2 minutes ago",
                ),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Embeddings never leave the device.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Preview(name = "FeaturePage - 顶栏与操作", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun FeaturePagePreviewWithActions() {
    FitLogTheme(dynamicColor = false) {
        FeaturePage(
            iconRes = R.drawable.ic_cloud_sync,
            title = "Sync",
            subtitle = "Keep this vault in step with your S3 bucket in both directions.",
            topBar = { behavior ->
                TopAppBar(
                    title = { Text("Settings") },
                    scrollBehavior = behavior,
                )
            },
            actions = {
                FeatureAction(
                    text = "Preview",
                    onClick = {},
                    style = FeatureActionStyle.Tonal,
                )
                FeatureAction(
                    text = "Sync now",
                    onClick = {},
                )
            },
        ) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "SYNC",
                    title = "Up to date",
                    detail = "42 files pushed, 12 pulled",
                    note = "Last run finished in 8 s",
                ),
            )
        }
    }
}

@Preview(name = "FeaturePage - 深色宽屏", showBackground = true, widthDp = 840, heightDp = 900)
@Composable
private fun FeaturePagePreviewDarkWide() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        FeaturePage(
            iconRes = R.drawable.ic_cloud_off,
            title = "Sync",
            subtitle = "Uploads are paused until the bucket credentials work again.",
            actions = {
                FeatureAction(
                    text = "Retry",
                    onClick = {},
                )
            },
        ) {
            FeatureStatusCard(
                status = FeatureStatus(
                    label = "SYNC",
                    title = "Upload failed",
                    detail = "Signature rejected by the remote endpoint",
                    tone = FeatureStatusTone.Error,
                    progress = FeatureProgress.Determinate(0.42f),
                ),
            )
        }
    }
}
