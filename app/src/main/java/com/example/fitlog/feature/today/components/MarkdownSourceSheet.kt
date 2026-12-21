package com.example.fitlog.feature.today.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MarkdownParseWarning
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlinx.coroutines.delay

private val CodeFontFamily = FontFamily(
    Font(R.font.google_sans_code, FontWeight.Normal),
    Font(R.font.google_sans_code, FontWeight.Medium),
    Font(R.font.google_sans_code, FontWeight.SemiBold),
    Font(R.font.google_sans_code, FontWeight.Bold),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkdownSourceSheet(
    fileName: String,
    markdown: String,
    warnings: List<MarkdownParseWarning> = emptyList(),
    onDismiss: () -> Unit,
) {
    val titleStyle = MaterialTheme.typography.titleMediumEmphasized.copy(
        fontFamily = CodeFontFamily,
        fontWeight = FontWeight.Bold,
    )

    FitLogModalBottomSheet(
        title = fileName,
        titleStyle = titleStyle,
        onDismissRequest = onDismiss,
    ) {
        MarkdownSourceBody(
            fileName = fileName,
            markdown = markdown,
            warnings = warnings,
        )
    }
}

@Composable
private fun MarkdownSourceBody(
    fileName: String,
    markdown: String,
    warnings: List<MarkdownParseWarning> = emptyList(),
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    val trimmedMarkdown = remember(markdown) { markdown.trimEnd() }
    val highlighted = remember(trimmedMarkdown, colors.ink, colors.inkSub, colors.inkMuted, scheme.onPrimaryContainer) {
        highlightMarkdownSource(
            source = trimmedMarkdown,
            ink = colors.ink,
            inkSub = colors.inkSub,
            inkMuted = colors.inkMuted,
            keyColor = scheme.onPrimaryContainer,
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (warnings.isNotEmpty()) {
            FitLogCard(containerColor = colors.cautionSoft) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.today_markdown_warnings_title, warnings.size),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onCautionSoft,
                    )
                    warnings.forEach { warning ->
                        Text(
                            text = stringResource(
                                R.string.today_markdown_warning_line,
                                warning.lineNumber,
                                warning.rawLine.trim(),
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                            color = colors.onCautionSoft,
                        )
                    }
                }
            }
        }

        FitLogCard {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            if (trimmedMarkdown.isEmpty()) {
                Text(
                    text = stringResource(R.string.today_markdown_empty),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
                    color = colors.inkMuted,
                    modifier = Modifier.padding(end = 44.dp),
                )
            } else {
                SelectionContainer {
                    Text(
                        text = highlighted,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
                        color = colors.ink,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (trimmedMarkdown.isNotEmpty()) {
                val copyContainerColor by animateColorAsState(
                    targetValue = if (copied) colors.primarySoft else colors.stone,
                    animationSpec = FitLogMotion.t3EnterSpec(),
                    label = "markdown_copy_container_color",
                )
                val copyContentColor by animateColorAsState(
                    targetValue = if (copied) scheme.onPrimaryContainer else colors.inkSub,
                    animationSpec = FitLogMotion.t3EnterSpec(),
                    label = "markdown_copy_content_color",
                )
                val copyIconEnterSpec = FitLogMotion.t3EnterSpec<Float>()
                val copyIconExitSpec = FitLogMotion.t3ExitSpec<Float>()
                FilledIconButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText(fileName, markdown))
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        copied = true
                    },
                    shape = MaterialTheme.shapes.small,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = copyContainerColor,
                        contentColor = copyContentColor,
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(34.dp),
                ) {
                    AnimatedContent(
                        targetState = copied,
                        transitionSpec = {
                            fadeIn(copyIconEnterSpec) togetherWith fadeOut(copyIconExitSpec)
                        },
                        label = "markdown_copy_icon",
                    ) { isCopied ->
                        Icon(
                            painter = painterResource(
                                if (isCopied) R.drawable.check_24px else R.drawable.content_copy_24px,
                            ),
                            contentDescription = stringResource(
                                if (isCopied) R.string.today_markdown_copied else R.string.today_markdown_copy,
                            ),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        }
    }
}

private fun highlightMarkdownSource(
    source: String,
    ink: Color,
    inkSub: Color,
    inkMuted: Color,
    keyColor: Color,
): AnnotatedString = buildAnnotatedString {
    val lines = source.split('\n')
    var inFrontmatter = false
    var frontmatterDone = false

    lines.forEachIndexed { index, line ->
        if (index > 0) append('\n')
        val trimmed = line.trim()

        if (!frontmatterDone && index == 0 && trimmed == "---") {
            inFrontmatter = true
            withStyle(SpanStyle(color = inkMuted)) { append(line) }
            return@forEachIndexed
        }

        if (inFrontmatter) {
            if (trimmed == "---" || trimmed == "...") {
                inFrontmatter = false
                frontmatterDone = true
                withStyle(SpanStyle(color = inkMuted)) { append(line) }
            } else {
                val colonIdx = line.indexOf(':')
                if (colonIdx > 0 && !trimmed.startsWith("- ")) {
                    withStyle(SpanStyle(color = keyColor, fontWeight = FontWeight.Medium)) {
                        append(line.substring(0, colonIdx + 1))
                    }
                    withStyle(SpanStyle(color = ink)) {
                        append(line.substring(colonIdx + 1))
                    }
                } else {
                    withStyle(SpanStyle(color = inkSub)) { append(line) }
                }
            }
            return@forEachIndexed
        }

        when {
            trimmed.startsWith("#") -> {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.SemiBold)) {
                    append(line)
                }
            }
            trimmed.startsWith("<!--") && trimmed.endsWith("-->") -> {
                withStyle(SpanStyle(color = inkMuted)) { append(line) }
            }
            else -> {
                withStyle(SpanStyle(color = ink)) { append(line) }
            }
        }
    }
}

private val SampleMarkdown = DiaryMarkdownFormatter.formatDraft(
    DiaryDraft(
        date = DiaryDate("2026-12-10"),
        focus = TrainingFocus.CHEST_TRICEPS,
        exercises = listOf(
            ExerciseEntry(
                localId = "ex-1",
                exerciseId = ExerciseId("flat_bench_press"),
                canonicalName = "平板杠铃卧推",
                groups = listOf(
                    SetGroup(Load.Weighted(60.0, basis = WeightBasis.TOTAL), 4, RepsSpec.Uniform(8)),
                ),
            ),
            ExerciseEntry(
                localId = "ex-2",
                exerciseId = ExerciseId("incline_dumbbell_press"),
                canonicalName = "上斜哑铃卧推",
                groups = listOf(
                    SetGroup(Load.Weighted(22.5, basis = WeightBasis.PER_SIDE), 2, RepsSpec.Uniform(8)),
                    SetGroup(Load.Weighted(22.5, basis = WeightBasis.PER_SIDE), 2, RepsSpec.Uniform(7)),
                ),
            ),
            ExerciseEntry(
                localId = "ex-3",
                exerciseId = ExerciseId("parallel_bar_dip"),
                canonicalName = "双杠臂屈伸",
                groups = listOf(
                    SetGroup(Load.Bodyweight, 3, RepsSpec.Uniform(12)),
                ),
            ),
        ),
        note = "晚上和朋友去吃了顿热腾腾的牛肉锅，散步吹风回家，整个人很放松。",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "Markdown 源码抽屉 - 浅色", showBackground = true, widthDp = 390)
@Composable
private fun MarkdownSourceSheetLightPreview() {
    FitLogTheme {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = "2026-12-10.md",
                titleStyle = MaterialTheme.typography.titleMediumEmphasized.copy(
                    fontFamily = CodeFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                showDragHandle = true,
            ) {
                MarkdownSourceBody(
                    fileName = "2026-12-10.md",
                    markdown = SampleMarkdown,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(
    name = "Markdown 源码抽屉 - 深色",
    showBackground = true,
    widthDp = 390,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun MarkdownSourceSheetDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = "2026-12-10.md",
                titleStyle = MaterialTheme.typography.titleMediumEmphasized.copy(
                    fontFamily = CodeFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                showDragHandle = true,
            ) {
                MarkdownSourceBody(
                    fileName = "2026-12-10.md",
                    markdown = SampleMarkdown,
                )
            }
        }
    }
}
