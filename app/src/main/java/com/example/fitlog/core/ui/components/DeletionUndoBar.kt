package com.example.fitlog.core.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder

@Composable
fun DeletionUndoSnackbar(
    snackbarData: SnackbarData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    key(snackbarData) {
        val dismissState = rememberSwipeToDismissBoxState()

        LaunchedEffect(dismissState.currentValue) {
            if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
                snackbarData.dismiss()
                latestOnDismiss()
            }
        }

        val colors = FitLogTokens.colors
        val border = fitLogSurfaceBorder()
        SwipeToDismissBox(
            state = dismissState,
            modifier = modifier,
            backgroundContent = {},
        ) {
            Snackbar(
                snackbarData = snackbarData,
                modifier = Modifier
                    .fitLogShadow(FitLogShadow.Popover, CircleShape)
                    .then(if (border != null) Modifier.border(border, CircleShape) else Modifier),
                shape = CircleShape,
                containerColor = colors.surface,
                contentColor = colors.ink,
                actionColor = scheme.onPrimaryContainer,
                actionContentColor = scheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun DeletionUndoSnackbarPreviewContent(
    exerciseName: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    Snackbar(
        modifier = modifier.padding(12.dp),
        shape = MaterialTheme.shapes.large,
        containerColor = scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        actionContentColor = scheme.onPrimaryContainer,
        action = {
            TextButton(
                onClick = {},
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.onPrimaryContainer),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.common_undo),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        },
    ) {
        Text(
            text = stringResource(R.string.today_deleted_exercise, exerciseName),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(name = "删除撤销条", showBackground = true)
@Composable
private fun DeletionUndoSnackbarPreview() {
    FitLogTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            DeletionUndoSnackbarPreviewContent(exerciseName = "哑铃平板卧推")
        }
    }
}

@Preview(name = "删除撤销条 - 深色", showBackground = true)
@Composable
private fun DeletionUndoSnackbarDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            DeletionUndoSnackbarPreviewContent(exerciseName = "哑铃平板卧推")
        }
    }
}
