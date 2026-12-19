package com.massbim.core.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.massbim.core.ui.R
import com.massbim.core.ui.theme.LocalAccessibilityConfig
import com.massbim.core.ui.theme.LocalMassbimSemanticColors
import kotlin.math.roundToInt

@Immutable
public sealed interface UpdatePromptState {
    public data object Hidden : UpdatePromptState

    public data object Checking : UpdatePromptState

    public data object UpToDate : UpdatePromptState

    @Immutable
    public data class Available(
        public val versionTag: String,
        public val changelog: String = "",
        public val formattedSize: String? = null,
    ) : UpdatePromptState

    @Immutable
    public data class Downloading(
        public val versionTag: String,
        public val progress: Float,
        public val progressLabel: String? = null,
    ) : UpdatePromptState

    public data object Verifying : UpdatePromptState

    @Immutable
    public data class PermissionRequired(
        public val versionTag: String,
    ) : UpdatePromptState

    @Immutable
    public data class ReadyToInstall(
        public val versionTag: String,
    ) : UpdatePromptState

    @Immutable
    public data class Error(
        public val message: String,
        public val canRetryDownload: Boolean = false,
    ) : UpdatePromptState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun UpdateAvailableSheet(
    state: UpdatePromptState,
    appName: String,
    currentVersionName: String,
    onDismiss: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownloadClick: () -> Unit,
    onOpenPermissionSettingsClick: () -> Unit,
    onInstallClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenReleasePageClick: (() -> Unit)? = null,
    onOpenChangelogClick: (() -> Unit)? = null,
) {
    if (state is UpdatePromptState.Hidden) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accessibility = LocalAccessibilityConfig.current
    val semantic = LocalMassbimSemanticColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.massbim_update_title, appName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.massbim_update_installed_version, currentVersionName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when (state) {
                UpdatePromptState.Hidden -> Unit

                UpdatePromptState.Checking -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(
                                text = stringResource(R.string.massbim_update_checking_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }

                UpdatePromptState.UpToDate -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = semantic.successContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = semantic.onSuccessContainer,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.massbim_update_up_to_date_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.onSuccessContainer,
                                )
                                Text(
                                    text = stringResource(R.string.massbim_update_up_to_date_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onSuccessContainer,
                                )
                            }
                        }
                    }
                }

                is UpdatePromptState.Available -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NewReleases,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.massbim_update_available_title, state.versionTag),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!state.formattedSize.isNullOrBlank()) {
                                    Text(
                                        text = "• ${state.formattedSize}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.massbim_update_changelog_label),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = state.changelog.ifBlank {
                                    stringResource(R.string.massbim_update_changelog_fallback)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = semantic.success,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.massbim_update_security_notice),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onDownloadClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = accessibility.minTouchTarget),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                        Text(text = stringResource(R.string.massbim_update_download_install))
                    }
                }

                is UpdatePromptState.Downloading -> {
                    val safeProgress = state.progress.coerceIn(0f, 1f)
                    val percent = (safeProgress * 100f).roundToInt()
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.massbim_update_downloading_title, state.versionTag),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            LinearProgressIndicator(
                                progress = { safeProgress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = if (!state.progressLabel.isNullOrBlank()) {
                                    "$percent% • ${state.progressLabel}"
                                } else {
                                    "$percent%"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onCancelDownloadClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = accessibility.minTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.massbim_action_cancel))
                    }
                }

                UpdatePromptState.Verifying -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(
                                text = stringResource(R.string.massbim_update_verifying_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }

                is UpdatePromptState.PermissionRequired -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = semantic.warningContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = semantic.onWarningContainer,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.massbim_update_perm_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onWarningContainer,
                                )
                                Text(
                                    text = stringResource(R.string.massbim_update_perm_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onWarningContainer,
                                )
                            }
                        }
                    }
                    Button(
                        onClick = onOpenPermissionSettingsClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = accessibility.minTouchTarget),
                    ) {
                        Icon(Icons.Outlined.InstallMobile, contentDescription = null)
                        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                        Text(text = stringResource(R.string.massbim_update_perm_action))
                    }
                }

                is UpdatePromptState.ReadyToInstall -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = semantic.successContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.massbim_update_ready_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onSuccessContainer,
                            )
                            Text(
                                text = stringResource(R.string.massbim_update_ready_desc, state.versionTag),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onSuccessContainer,
                            )
                        }
                    }
                    Button(
                        onClick = onInstallClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = accessibility.minTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.massbim_update_install_now))
                    }
                }

                is UpdatePromptState.Error -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.massbim_update_error_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = if (state.canRetryDownload) onDownloadClick else onRetryClick,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = accessibility.minTouchTarget),
                        ) {
                            Text(text = stringResource(R.string.massbim_action_retry))
                        }
                        if (onOpenReleasePageClick != null) {
                            OutlinedButton(
                                onClick = onOpenReleasePageClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = accessibility.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                                Text(text = stringResource(R.string.massbim_update_open_release_page))
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onOpenChangelogClick != null) {
                    FilledTonalButton(
                        onClick = onOpenChangelogClick,
                        modifier = Modifier.heightIn(min = accessibility.minTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.massbim_update_open_changelog))
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = accessibility.minTouchTarget),
                ) {
                    Text(text = stringResource(R.string.massbim_action_close))
                }
            }
        }
    }
}
