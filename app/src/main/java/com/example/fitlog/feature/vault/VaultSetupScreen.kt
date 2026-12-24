package com.example.fitlog.feature.vault

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogLoadingIndicator
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.vault.VaultStorageAccess

@Composable
fun VaultSetupRoute(
    viewModel: VaultSetupViewModel,
    storage: VaultStorageAccess,
    onConnected: () -> Unit,
    onBack: (() -> Unit)? = null,
    canCompleteNavigation: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chooseFolder = rememberVaultFolderChooser(storage, viewModel::onFolderPicked, viewModel::showError)
    val currentOnConnected by rememberUpdatedState(onConnected)

    LaunchedEffect(uiState.connected, canCompleteNavigation) {
        if (uiState.connected && canCompleteNavigation) {
            currentOnConnected()
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = uiState.isBusy,
        onBackCompleted = {},
    )

    VaultSetupScreen(
        selectedFolderName = uiState.selectedFolderName,
        currentFolderName = uiState.currentFolderName,
        isInitializing = uiState.isInitializing,
        isBusy = uiState.isBusy,
        error = uiState.error,
        onBack = onBack,
        onChooseFolderClick = {
            viewModel.clearError()
            chooseFolder()
        },
        onConfirmClick = viewModel::confirm,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VaultSetupScreen(
    onChooseFolderClick: () -> Unit,
    onConfirmClick: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    selectedFolderName: String? = null,
    currentFolderName: String? = null,
    isInitializing: Boolean = false,
    isBusy: Boolean = false,
    error: VaultSetupError? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val content = when {
        isInitializing -> VaultContent.Loading
        selectedFolderName != null -> VaultContent.Pending(selectedFolderName, currentFolderName)
        currentFolderName != null -> VaultContent.Current(currentFolderName)
        else -> VaultContent.Empty
    }
    val horizontalMargin = pageMargin()

    val scrollState = rememberScrollState()
    FitLogPageScaffold(
        modifier = modifier,
        isScrolled = scrollState.value > 0,
        topBar = {
            FitLogTopBar(
                title = "",
                navigationIcon = {
                    if (onBack != null) {
                        FitLogBackButton(onClick = onBack)
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
            ) {
                FitLogDocumentTitle(
                    text = stringResource(R.string.vault_setup_title),
                )
                Text(
                    text = stringResource(R.string.vault_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSub,
                    modifier = Modifier.padding(horizontal = horizontalMargin),
                )
                Spacer(modifier = Modifier.height(24.dp))

                Box(modifier = Modifier.padding(horizontal = horizontalMargin)) {
                    when (content) {
                        VaultContent.Loading -> {
                            FitLogCard {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FitLogLoadingIndicator(loading = true)
                                }
                            }
                        }
                        VaultContent.Empty -> {
                            FitLogCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(colors.primarySoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.folder_24px),
                                            contentDescription = null,
                                            tint = scheme.onPrimaryContainer,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.settings_vault_not_connected),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
                                    )
                                }
                            }
                        }
                        is VaultContent.Pending -> {
                            VaultStatusSummaryCard(
                                label = stringResource(R.string.vault_setup_pending_label),
                                folderName = folderTitle(content.name),
                                detail = stringResource(R.string.vault_setup_pending_hint),
                                note = content.previous?.let { stringResource(R.string.vault_setup_previous, it) },
                            )
                        }
                        is VaultContent.Current -> {
                            VaultStatusSummaryCard(
                                label = stringResource(R.string.vault_setup_current_label),
                                folderName = folderTitle(content.name),
                                detail = stringResource(R.string.vault_setup_connected),
                                note = null,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = error != null,
                    enter = fadeIn(FitLogMotion.t2EnterSpec()) + expandVertically(FitLogMotion.t2SizeSpec()),
                    exit = fadeOut(FitLogMotion.t3ExitSpec()) + shrinkVertically(FitLogMotion.t2SizeSpec()),
                ) {
                    FitLogErrorBanner(
                        message = vaultErrorText(error),
                        modifier = Modifier
                            .padding(horizontal = horizontalMargin)
                            .padding(top = 16.dp),
                    )
                }
            }

            if (content != VaultContent.Loading) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = horizontalMargin, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (content) {
                        VaultContent.Empty -> {
                            Button(
                                onClick = onChooseFolderClick,
                                enabled = !isBusy,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = scheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .fitLogShadow(FitLogShadow.PrimaryBlue, CircleShape),
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_setup_choose),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        }
                        is VaultContent.Pending, is VaultContent.Current -> {
                            Button(
                                onClick = onConfirmClick,
                                enabled = !isBusy,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = scheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .fitLogShadow(FitLogShadow.PrimaryBlue, CircleShape),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isBusy) R.string.vault_setup_connecting else R.string.vault_setup_confirm,
                                    ),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                            Button(
                                onClick = onChooseFolderClick,
                                enabled = !isBusy,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.surface,
                                    contentColor = colors.ink,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .fitLogShadow(FitLogShadow.FloatingPill, CircleShape),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (content is VaultContent.Pending) {
                                            R.string.vault_setup_reselect
                                        } else {
                                            R.string.vault_setup_change
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                        VaultContent.Loading -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultStatusSummaryCard(
    label: String,
    folderName: String,
    detail: String,
    note: String?,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    FitLogCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onPrimaryContainer,
            )
            Text(
                text = folderName,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSub,
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                )
            }
        }
    }
}

@Composable
fun vaultErrorText(error: VaultSetupError?): String = stringResource(
    when (error) {
        VaultSetupError.INVALID_FOLDER -> R.string.vault_setup_error_uri
        VaultSetupError.STORAGE_SETTINGS -> R.string.vault_setup_error_settings
        VaultSetupError.PERMISSION_ALL_FILES -> R.string.vault_permission_all_files
        VaultSetupError.PERMISSION_STORAGE -> R.string.vault_permission_storage
        VaultSetupError.NOT_MOUNTED -> R.string.vault_setup_error_not_mounted
        VaultSetupError.MISSING -> R.string.vault_setup_error_missing
        VaultSetupError.NOT_READ_WRITABLE -> R.string.vault_setup_error_not_rw
        VaultSetupError.OUTSIDE_PRIMARY_STORAGE -> R.string.vault_setup_error_outside
        VaultSetupError.UNAVAILABLE -> R.string.settings_vault_unavailable
        VaultSetupError.GENERIC, null -> R.string.vault_setup_error_generic
    },
)

private sealed interface VaultContent {
    data object Loading : VaultContent
    data object Empty : VaultContent
    data class Pending(val name: String, val previous: String?) : VaultContent
    data class Current(val name: String) : VaultContent
}

@Composable
private fun folderTitle(name: String): String =
    name.ifBlank { stringResource(R.string.vault_setup_unnamed_folder) }

@Preview(name = "未连接", showBackground = true)
@Composable
private fun EmptyPreview() {
    FitLogTheme { VaultSetupScreen(onChooseFolderClick = {}) }
}

@Preview(name = "已连接", showBackground = true)
@Composable
private fun CurrentPreview() {
    FitLogTheme {
        VaultSetupScreen(
            onChooseFolderClick = {},
            currentFolderName = "My FitLog Vault",
            onBack = {},
        )
    }
}
