package com.example.fitlog.feature.today.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.TodayPreferencesStore

private val CardOuterRadius = 20.dp
private val NoteCardSpacing = 12.dp

@Composable
fun NoteSection(
    note: String,
    selectedMood: String?,
    isMoodBarEnabled: Boolean,
    persistentMoodLabels: List<String>,
    isRestDay: Boolean,
    onNoteChange: (String) -> Unit,
    onToggleMood: (String) -> Unit,
    onOpenCustomMoodDialog: () -> Unit,
    onSetMoodBarEnabled: (Boolean) -> Unit,
    onClearNote: () -> Unit,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    onNoteFocusChanged: (Boolean) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val defaultLabels = stringArrayResource(R.array.mood_preset_1)
    val labels = List(TodayPreferencesStore.SLOT_COUNT) { idx ->
        persistentMoodLabels.getOrNull(idx)?.trim().orEmpty().ifEmpty { defaultLabels[idx] }
    }

    val noteFocusRequester = remember { FocusRequester() }
    val cardInteractionSource = remember { MutableInteractionSource() }
    val sectionDescription = stringResource(R.string.today_cd_note_editor)

    Surface(
        modifier = modifier
            .then(cardModifier)
            .fillMaxWidth()
            .then(
                if (isRestDay && !isMoodBarEnabled) {
                    Modifier.heightIn(min = 168.dp)
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = sectionDescription }
            .clickable(
                interactionSource = cardInteractionSource,
                indication = null,
                onClick = { noteFocusRequester.requestFocus() },
            ),
        shape = RoundedCornerShape(CardOuterRadius),
        color = FitLogTokens.colors.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(NoteCardSpacing),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NoteBodyEditor(
                    note = note,
                    onNoteChange = onNoteChange,
                    onFocusChanged = onNoteFocusChanged,
                    focusRequester = noteFocusRequester,
                    modifier = Modifier.weight(1f),
                )

                AnimatedVisibility(
                    visible = !isMoodBarEnabled,
                    enter = fadeIn(motion.defaultEffectsSpec()),
                    exit = fadeOut(motion.fastEffectsSpec()),
                ) {
                    var overflowMenuExpanded by remember { mutableStateOf(value = false) }
                    val noteOptionsCd = stringResource(R.string.today_cd_note_options)
                    Box {
                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .toggleable(
                                    value = overflowMenuExpanded,
                                    onValueChange = { overflowMenuExpanded = it },
                                    role = Role.Button,
                                )
                                .semantics {
                                    contentDescription = noteOptionsCd
                                    stateDescription = if (overflowMenuExpanded) "Expanded" else "Collapsed"
                                },
                            shape = CircleShape,
                            color = if (overflowMenuExpanded) scheme.primaryContainer else Color.Transparent,
                            contentColor = if (overflowMenuExpanded) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.more_vert_24px),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        NoteOverflowMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                            onEnableMoodBar = {
                                overflowMenuExpanded = false
                                onSetMoodBarEnabled(true)
                            },
                            onOpenCustomMood = {
                                overflowMenuExpanded = false
                                onOpenCustomMoodDialog()
                            },
                            onClearNote = {
                                overflowMenuExpanded = false
                                onClearNote()
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isMoodBarEnabled,
                enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    Spacer(Modifier.height(8.dp))
                    MoodBar(
                        labels = labels,
                        selectedMood = selectedMood,
                        onToggleMood = onToggleMood,
                        onOpenCustomMoodDialog = onOpenCustomMoodDialog,
                        onDisableMoodBar = { onSetMoodBarEnabled(false) },
                    )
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
    onOpenCustomMood: () -> Unit,
    onClearNote: () -> Unit,
) {
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
            dropdownMenuAnchorPosition = MenuAnchorPosition.Below,
            offset = DpOffset(0.dp, 8.dp),
        ),
    ) {
        NoteOverflowMenuContent(
            onEnableMoodBar = onEnableMoodBar,
            onOpenCustomMood = onOpenCustomMood,
            onClearNote = onClearNote,
        )
    }
}

@Composable
private fun NoteOverflowMenuContent(
    onEnableMoodBar: () -> Unit,
    onOpenCustomMood: () -> Unit,
    onClearNote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    DropdownMenuGroup(
        shapes = MenuDefaults.groupShape(index = 0, count = 1),
        containerColor = FitLogTokens.colors.noteCanvas,
        modifier = modifier
            .widthIn(min = 192.dp)
            .width(IntrinsicSize.Max),
    ) {
        DropdownMenuItem(
            onClick = onEnableMoodBar,
            shape = MenuDefaults.itemShape(index = 0, count = 3).shape,
            colors = MenuDefaults.itemColors(
                textColor = scheme.onSurface,
                leadingIconColor = scheme.primary,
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
                    text = stringResource(R.string.today_mood_enable),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        DropdownMenuItem(
            onClick = onOpenCustomMood,
            shape = MenuDefaults.itemShape(index = 1, count = 3).shape,
            colors = MenuDefaults.itemColors(
                textColor = scheme.onSurface,
                leadingIconColor = scheme.onSurfaceVariant,
            ),
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.tune_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.today_mood_settings),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        DropdownMenuItem(
            onClick = onClearNote,
            shape = MenuDefaults.itemShape(index = 2, count = 3).shape,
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
                    text = stringResource(R.string.today_note_clear),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

private class StringHolder(var value: String)

@Composable
private fun NoteBodyEditor(
    note: String,
    onNoteChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val textFieldState = rememberTextFieldState(initialText = note)
    val lastEmittedNote = remember { StringHolder(note) }
    val latestOnNoteChange by rememberUpdatedState(onNoteChange)
    val latestOnFocusChanged by rememberUpdatedState(onFocusChanged)
    val noteEditorDescription = stringResource(R.string.today_cd_note_editor)

    SideEffect(note) {
        if ((note != lastEmittedNote.value) && (textFieldState.text.toString() != note)) {
            lastEmittedNote.value = note
            textFieldState.setTextAndPlaceCursorAtEnd(note)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { current ->
                if (current != lastEmittedNote.value) {
                    lastEmittedNote.value = current
                    latestOnNoteChange(current)
                }
            }
    }

    BasicTextField(
        state = textFieldState,
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { latestOnFocusChanged(it.isFocused) }
            .semantics {
                contentDescription = noteEditorDescription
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
                        text = stringResource(R.string.today_note_placeholder),
                        style = FitLogTokens.type.noteBody,
                        color = scheme.onSurfaceVariant,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Preview(name = "随记区 - 空状态含心情栏", showBackground = true, locale = "zh-rCN")
@Composable
private fun NoteSectionEmptyWithMoodPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            val defaults = stringArrayResource(R.array.mood_preset_1).toList()
            NoteSection(
                note = "",
                selectedMood = null,
                isMoodBarEnabled = true,
                persistentMoodLabels = defaults,
                isRestDay = false,
                onNoteChange = {},
                onToggleMood = {},
                onOpenCustomMoodDialog = {},
                onSetMoodBarEnabled = {},
                onClearNote = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "随记区 - 含心情栏", showBackground = true, locale = "zh-rCN")
@Composable
private fun NoteSectionWithMoodPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            val defaults = stringArrayResource(R.array.mood_preset_1).toList()
            NoteSection(
                note = "肩部热身充分，推举节奏稳定。",
                selectedMood = defaults[0],
                isMoodBarEnabled = true,
                persistentMoodLabels = defaults,
                isRestDay = false,
                onNoteChange = {},
                onToggleMood = {},
                onOpenCustomMoodDialog = {},
                onSetMoodBarEnabled = {},
                onClearNote = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "随记区 - 暗色模式", showBackground = true, locale = "zh-rCN", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NoteSectionDarkPreview() {
    FitLogTheme(dynamicColor = false, darkTheme = true) {
        Surface(color = FitLogTokens.colors.page) {
            val defaults = stringArrayResource(R.array.mood_preset_1).toList()
            NoteSection(
                note = "",
                selectedMood = defaults[0],
                isMoodBarEnabled = true,
                persistentMoodLabels = defaults,
                isRestDay = false,
                onNoteChange = {},
                onToggleMood = {},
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
                persistentMoodLabels = stringArrayResource(R.array.mood_preset_1).toList(),
                isRestDay = false,
                onNoteChange = {},
                onToggleMood = {},
                onOpenCustomMoodDialog = {},
                onSetMoodBarEnabled = {},
                onClearNote = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "随记选项菜单", showBackground = true)
@Composable
private fun NoteOverflowMenuPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            NoteOverflowMenuContent(
                onEnableMoodBar = {},
                onOpenCustomMood = {},
                onClearNote = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
