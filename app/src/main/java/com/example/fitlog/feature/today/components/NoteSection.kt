package com.example.fitlog.feature.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.TodayPreferencesStore

private val CardOuterRadius = 20.dp
private val CardInnerRadius = 4.dp
private const val NOTE_PLACEHOLDER = "写下今天的状态、饮食或一件小事…"

@Composable
fun NoteSection(
    note: String,
    selectedMood: String?,
    isMoodBarEnabled: Boolean,
    persistentMoodLabels: List<String>,
    isRestDay: Boolean,
    onNoteChange: (String) -> Unit,
    onToggleMood: (String) -> Unit,
    onSelectMoodPreset: (List<String>) -> Unit,
    onOpenCustomMoodDialog: () -> Unit,
    onSetMoodBarEnabled: (Boolean) -> Unit,
    onClearNote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val labels = remember(persistentMoodLabels) {
        List(TodayPreferencesStore.SLOT_COUNT) { idx ->
            persistentMoodLabels.getOrNull(idx)?.trim().orEmpty()
                .ifEmpty { TodayPreferencesStore.DEFAULT_MOOD_LABELS[idx] }
        }
    }

    var overflowMenuExpanded by remember { mutableStateOf(false) }

    val noteTopRadius by animateDpAsState(
        targetValue = if (isMoodBarEnabled) CardInnerRadius else CardOuterRadius,
        animationSpec = motion.defaultSpatialSpec(),
        label = "note_card_top_radius",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = isMoodBarEnabled,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            MoodBar(
                labels = labels,
                selectedMood = selectedMood,
                onToggleMood = onToggleMood,
                onSelectPreset = onSelectMoodPreset,
                onOpenCustomMoodDialog = onOpenCustomMoodDialog,
                onDisableMoodBar = { onSetMoodBarEnabled(false) },
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isRestDay || !isMoodBarEnabled) 168.dp else 140.dp),
            shape = RoundedCornerShape(
                topStart = noteTopRadius,
                topEnd = noteTopRadius,
                bottomStart = CardOuterRadius,
                bottomEnd = CardOuterRadius,
            ),
            color = FitLogTokens.colors.noteCanvas,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NoteBodyEditor(
                    note = note,
                    onNoteChange = onNoteChange,
                    modifier = Modifier.weight(1f),
                )

                AnimatedVisibility(
                    visible = !isMoodBarEnabled,
                    enter = fadeIn(motion.defaultEffectsSpec()),
                    exit = fadeOut(motion.fastEffectsSpec()),
                ) {
                    Box {
                        IconToggleButton(
                            checked = overflowMenuExpanded,
                            onCheckedChange = { overflowMenuExpanded = it },
                            shapes = IconButtonDefaults.toggleableShapes(),
                            colors = IconButtonDefaults.iconToggleButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = scheme.onSurfaceVariant,
                                checkedContainerColor = scheme.primaryContainer,
                                checkedContentColor = scheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.more_vert_24px),
                                contentDescription = "日常随记选项",
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        NoteOverflowMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                            onEnableMoodBar = {
                                overflowMenuExpanded = false
                                onSetMoodBarEnabled(true)
                            },
                            onClearNote = {
                                overflowMenuExpanded = false
                                onClearNote()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteOverflowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onEnableMoodBar: () -> Unit,
    onClearNote: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = 2),
            containerColor = FitLogTokens.colors.noteCanvas,
        ) {
            DropdownMenuItem(
                onClick = onEnableMoodBar,
                shape = MenuDefaults.itemShape(index = 0, count = 1).shape,
                colors = MenuDefaults.itemColors(
                    textColor = scheme.onSurface,
                    leadingIconColor = scheme.onSurfaceVariant,
                ),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.mood_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = "开启心情栏",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }

        Spacer(Modifier.height(MenuDefaults.GroupSpacing))

        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 1, count = 2),
            containerColor = FitLogTokens.colors.noteCanvas,
        ) {
            DropdownMenuItem(
                onClick = onClearNote,
                shape = MenuDefaults.itemShape(index = 0, count = 1).shape,
                colors = MenuDefaults.itemColors(
                    textColor = scheme.error,
                    leadingIconColor = scheme.error,
                ),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.delete_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = "清空随记",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun NoteBodyEditor(
    note: String,
    onNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val textFieldState = rememberTextFieldState(initialText = note)
    val latestNote by rememberUpdatedState(note)
    val latestOnNoteChange by rememberUpdatedState(onNoteChange)

    LaunchedEffect(note) {
        if (textFieldState.text.toString() != note) {
            textFieldState.setTextAndPlaceCursorAtEnd(note)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { current ->
                if (current != latestNote) {
                    latestOnNoteChange(current)
                }
            }
    }

    BasicTextField(
        state = textFieldState,
        modifier = modifier.semantics {
            contentDescription = "日常随记"
        },
        textStyle = FitLogTokens.type.noteBody.copy(
            color = scheme.onSurface,
        ),
        cursorBrush = SolidColor(scheme.primary),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
        decorator = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (textFieldState.text.isEmpty()) {
                    Text(
                        text = NOTE_PLACEHOLDER,
                        style = FitLogTokens.type.noteBody,
                        color = scheme.onSurfaceVariant,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Preview(name = "随记区 - 含心情栏", showBackground = true)
@Composable
private fun NoteSectionWithMoodPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            NoteSection(
                note = "肩部热身充分，推举节奏稳定。",
                selectedMood = TodayPreferencesStore.DEFAULT_MOOD_LABELS[0],
                isMoodBarEnabled = true,
                persistentMoodLabels = TodayPreferencesStore.DEFAULT_MOOD_LABELS,
                isRestDay = false,
                onNoteChange = {},
                onToggleMood = {},
                onSelectMoodPreset = {},
                onOpenCustomMoodDialog = {},
                onSetMoodBarEnabled = {},
                onClearNote = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "随记区 - 关闭心情栏", showBackground = true)
@Composable
private fun NoteSectionNoMoodPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            NoteSection(
                note = "",
                selectedMood = null,
                isMoodBarEnabled = false,
                persistentMoodLabels = TodayPreferencesStore.DEFAULT_MOOD_LABELS,
                isRestDay = false,
                onNoteChange = {},
                onToggleMood = {},
                onSelectMoodPreset = {},
                onOpenCustomMoodDialog = {},
                onSetMoodBarEnabled = {},
                onClearNote = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
