package com.example.fitlog.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.tabular

private sealed interface RollingSegment {
    data class Static(val text: String) : RollingSegment
    data class Digits(val text: String) : RollingSegment
}

private class PreviousNumericHolder(
    var value: List<Double>? = null,
)

private fun splitRollingSegments(text: String): List<RollingSegment> {
    if (text.isEmpty()) return emptyList()
    val result = ArrayList<RollingSegment>()
    var index = 0
    while (index < text.length) {
        val isDigit = text[index].isDigit()
        val start = index
        while (index < text.length && text[index].isDigit() == isDigit) {
            index += 1
        }
        val part = text.substring(start, index)
        result.add(if (isDigit) RollingSegment.Digits(part) else RollingSegment.Static(part))
    }
    return result
}

private val NumberPattern = Regex("\\d+(?:\\.\\d+)?")

private fun extractNumericValues(text: String): List<Double> =
    NumberPattern.findAll(text).mapNotNull { it.value.toDoubleOrNull() }.toList()

private fun isNumericIncrease(previous: List<Double>?, current: List<Double>): Boolean {
    if (previous == null) return true
    val limit = minOf(previous.size, current.size)
    for (i in 0 until limit) {
        if (current[i] != previous[i]) {
            return current[i] > previous[i]
        }
    }
    return current.size >= previous.size
}

@Composable
fun FitLogRollingNumberText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: () -> Color = { Color.Unspecified },
    animateWidth: Boolean = true,
) {
    val fallbackColor = LocalContentColor.current
    val resolvedColor: () -> Color = {
        val c = color()
        if (c == Color.Unspecified) fallbackColor else c
    }
    val tabularStyle = style.tabular
    val reduced = FitLogMotion.isReduced
    val hasDigits = text.any { it.isDigit() }

    if (reduced || !hasDigits) {
        BasicText(
            text = text,
            style = tabularStyle,
            color = resolvedColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
        return
    }

    val currentNumbers = remember(text) { extractNumericValues(text) }
    val previousHolder = remember { PreviousNumericHolder() }
    val increasing = isNumericIncrease(previousHolder.value, currentNumbers)
    SideEffect {
        previousHolder.value = currentNumbers
    }

    val segments = remember(text) { splitRollingSegments(text) }
    val enterOffsetSpec = FitLogMotion.t3EnterSpec<IntOffset>()
    val exitOffsetSpec = FitLogMotion.t3ExitSpec<IntOffset>()
    val enterFadeSpec = FitLogMotion.t3EnterSpec<Float>()
    val exitFadeSpec = FitLogMotion.t3ExitSpec<Float>()
    val widthModifier = if (animateWidth) {
        Modifier.animateContentSize(animationSpec = FitLogMotion.t2SizeSpec())
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .then(widthModifier)
            .clipToBounds(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        var digitGroupIndex = 0
        segments.forEach { segment ->
            when (segment) {
                is RollingSegment.Static -> {
                    BasicText(
                        text = segment.text,
                        style = tabularStyle,
                        color = resolvedColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                is RollingSegment.Digits -> {
                    val groupIndex = digitGroupIndex
                    digitGroupIndex += 1
                    val digits = segment.text
                    digits.forEachIndexed { charIndex, digit ->
                        val placeFromRight = digits.length - 1 - charIndex
                        key(groupIndex, placeFromRight) {
                            AnimatedContent(
                                targetState = digit,
                                transitionSpec = {
                                    val enter = slideInVertically(
                                        animationSpec = enterOffsetSpec,
                                        initialOffsetY = { fullHeight ->
                                            if (increasing) fullHeight else -fullHeight
                                        },
                                    ) + fadeIn(enterFadeSpec)
                                    val exit = slideOutVertically(
                                        animationSpec = exitOffsetSpec,
                                        targetOffsetY = { fullHeight ->
                                            if (increasing) -fullHeight else fullHeight
                                        },
                                    ) + fadeOut(exitFadeSpec)
                                    (enter togetherWith exit).using(SizeTransform(clip = true))
                                },
                                modifier = Modifier.clipToBounds(),
                                label = "rolling_digit",
                            ) { targetChar ->
                                BasicText(
                                    text = targetChar.toString(),
                                    style = tabularStyle,
                                    color = resolvedColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
