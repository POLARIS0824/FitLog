package com.example.fitlog.feature.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fitlog.R
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.today.LoadMode

@Composable
fun CustomExerciseDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, basis: WeightBasis) -> Unit,
) {
    val nameState = rememberTextFieldState()
    var selectedMode by rememberSaveable { mutableStateOf(LoadMode.TOTAL) }
    val canConfirm by remember(nameState) {
        derivedStateOf { nameState.text.isNotBlank() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CustomExerciseDialogCard(
            nameState = nameState,
            selectedMode = selectedMode,
            canConfirm = canConfirm,
            onSelectMode = { selectedMode = it },
            onDismiss = onDismiss,
            onConfirm = {
                val trimmedName = nameState.text.toString().trim()
                if (trimmedName.isNotEmpty()) {
                    onConfirm(trimmedName, selectedMode.toWeightBasis())
                }
            },
            modifier = Modifier
                .imePadding()
                .padding(horizontal = 20.dp),
        )
    }
}

@Composable
private fun CustomExerciseDialogCard(
    nameState: androidx.compose.foundation.text.input.TextFieldState,
    selectedMode: LoadMode,
    canConfirm: Boolean,
    onSelectMode: (LoadMode) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = FitLogTokens.colors.noteCanvas,
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.exercise_custom_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = FitLogTokens.colors.cardInset,
                        contentColor = scheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.common_close),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.exercise_custom_name_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    BasicTextField(
                        state = nameState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = scheme.onSurface,
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = { onConfirm() },
                        decorator = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.largeIncreased)
                                    .background(FitLogTokens.colors.cardInset)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (nameState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.exercise_custom_name_hint),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.exercise_default_basis),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    LoadModeToggleGroup(
                        selectedMode = selectedMode,
                        onSelectMode = onSelectMode,
                        compact = false,
                        containerColor = FitLogTokens.colors.cardInset,
                        checkedContainerColor = scheme.tertiaryContainer,
                        checkedContentColor = scheme.onTertiaryContainer,
                        buttonHeight = 40.dp,
                        showSelectedIcon = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = scheme.onSurfaceVariant,
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onConfirm,
                    enabled = canConfirm,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.today_add_exercise),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Preview(name = "自定义动作弹窗", showBackground = true)
@Composable
private fun CustomExerciseDialogPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            CustomExerciseDialogCard(
                nameState = rememberTextFieldState(initialText = "蝴蝶机夹胸"),
                selectedMode = LoadMode.TOTAL,
                canConfirm = true,
                onSelectMode = {},
                onDismiss = {},
                onConfirm = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
