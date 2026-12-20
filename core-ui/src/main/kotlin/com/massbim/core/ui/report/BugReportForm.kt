package com.massbim.core.ui.report

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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

@Immutable
public data class BugReportCategoryOption(
    public val id: String,
    public val label: String,
)

@Immutable
public data class BugReportAttachmentItem(
    public val id: String,
    public val displayName: String,
    public val subtitle: String,
)

@Immutable
public data class BugReportFormState(
    public val categories: List<BugReportCategoryOption>,
    public val selectedCategoryId: String,
    public val message: String,
    public val replyEmail: String,
    public val minWords: Int = 10,
    public val wordCount: Int = 0,
    public val maxAttachments: Int = 3,
    public val attachments: List<BugReportAttachmentItem> = emptyList(),
    public val includeDiagnostics: Boolean = true,
    public val hasPendingCrashReport: Boolean = false,
    public val includeCrashLog: Boolean = false,
    public val isCompressingImages: Boolean = false,
    public val isSubmitting: Boolean = false,
    public val cooldownRemainingSec: Int = 0,
    public val successMessage: String? = null,
    public val errorMessage: String? = null,
    public val showEmailFallback: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun BugReportForm(
    state: BugReportFormState,
    onCategorySelected: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onReplyEmailChange: (String) -> Unit,
    onAddPhotoClick: () -> Unit,
    onRemoveAttachmentClick: (String) -> Unit,
    onIncludeDiagnosticsChange: (Boolean) -> Unit,
    onIncludeCrashLogChange: (Boolean) -> Unit,
    onSubmitClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEmailFallbackClick: (() -> Unit)? = null,
) {
    val accessibility = LocalAccessibilityConfig.current
    val semantic = LocalMassbimSemanticColors.current

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.massbim_bug_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            if (state.hasPendingCrashReport) {
                CrashLogWarningBanner(
                    includeCrashLog = state.includeCrashLog,
                    onIncludeCrashLogChange = onIncludeCrashLogChange,
                )
            }

            if (state.categories.isNotEmpty()) {
                CategoryChipsSection(
                    categories = state.categories,
                    selectedCategoryId = state.selectedCategoryId,
                    onCategorySelected = onCategorySelected,
                )
            }

            OutlinedTextField(
                value = state.message,
                onValueChange = onMessageChange,
                label = { Text(text = stringResource(R.string.massbim_bug_message_label)) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val metMinWords = state.wordCount >= state.minWords
                Text(
                    text =
                        if (metMinWords) {
                            stringResource(R.string.massbim_bug_word_count_met, state.minWords, state.wordCount)
                        } else {
                            stringResource(R.string.massbim_bug_word_count_pending, state.minWords, state.wordCount)
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (metMinWords) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.cooldownRemainingSec > 0) {
                    Text(
                        text = stringResource(R.string.massbim_bug_cooldown, state.cooldownRemainingSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.warning,
                    )
                }
            }

            OutlinedTextField(
                value = state.replyEmail,
                onValueChange = onReplyEmailChange,
                label = { Text(text = stringResource(R.string.massbim_bug_email_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.massbim_bug_attachments_label,
                            state.attachments.size,
                            state.maxAttachments,
                        ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onAddPhotoClick,
                    enabled = state.attachments.size < state.maxAttachments && !state.isCompressingImages,
                    modifier = Modifier.heightIn(min = accessibility.minTouchTarget),
                ) {
                    if (state.isCompressingImages) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text(text = stringResource(R.string.massbim_bug_add_photo))
                }
            }

            if (state.attachments.isNotEmpty()) {
                AttachmentsListSection(
                    attachments = state.attachments,
                    onRemoveAttachmentClick = onRemoveAttachmentClick,
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.massbim_bug_include_diagnostics),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.includeDiagnostics,
                        onCheckedChange = onIncludeDiagnosticsChange,
                    )
                }
            }

            StatusBannerSection(
                state = state,
                onEmailFallbackClick = onEmailFallbackClick,
            )

            SubmitReportButton(
                isSubmitting = state.isSubmitting,
                cooldownRemainingSec = state.cooldownRemainingSec,
                onSubmitClick = onSubmitClick,
            )

            if (onEmailFallbackClick != null) {
                OutlinedButton(
                    onClick = onEmailFallbackClick,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = accessibility.minTouchTarget),
                ) {
                    Icon(Icons.Outlined.Email, contentDescription = null)
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text(text = stringResource(R.string.massbim_bug_email_fallback))
                }
            }
        }
    }
}

@Composable
private fun CrashLogWarningBanner(
    includeCrashLog: Boolean,
    onIncludeCrashLogChange: (Boolean) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(R.string.massbim_bug_include_crash),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = includeCrashLog,
                onCheckedChange = onIncludeCrashLogChange,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChipsSection(
    categories: List<BugReportCategoryOption>,
    selectedCategoryId: String,
    onCategorySelected: (String) -> Unit,
) {
    val accessibility = LocalAccessibilityConfig.current
    Text(
        text = stringResource(R.string.massbim_bug_category_label),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEach { category ->
            FilterChip(
                selected = selectedCategoryId == category.id,
                onClick = { onCategorySelected(category.id) },
                label = { Text(text = category.label) },
                modifier = Modifier.heightIn(min = accessibility.minTouchTarget),
            )
        }
    }
}

@Composable
private fun AttachmentsListSection(
    attachments: List<BugReportAttachmentItem>,
    onRemoveAttachmentClick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attachments.forEach { attachment ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = attachment.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onRemoveAttachmentClick(attachment.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription =
                                stringResource(
                                    R.string.massbim_bug_remove_photo_cd,
                                    attachment.displayName,
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBannerSection(
    state: BugReportFormState,
    onEmailFallbackClick: (() -> Unit)?,
) {
    val accessibility = LocalAccessibilityConfig.current
    val semantic = LocalMassbimSemanticColors.current

    AnimatedVisibility(visible = !state.successMessage.isNullOrBlank()) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = semantic.successContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = semantic.onSuccessContainer,
                )
                Text(
                    text = state.successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.onSuccessContainer,
                )
            }
        }
    }

    AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = state.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (state.showEmailFallback && onEmailFallbackClick != null) {
                    OutlinedButton(
                        onClick = onEmailFallbackClick,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = accessibility.minTouchTarget),
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = null)
                        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                        Text(text = stringResource(R.string.massbim_bug_email_fallback))
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmitReportButton(
    isSubmitting: Boolean,
    cooldownRemainingSec: Int,
    onSubmitClick: () -> Unit,
) {
    val accessibility = LocalAccessibilityConfig.current
    Button(
        onClick = onSubmitClick,
        enabled = !isSubmitting && cooldownRemainingSec == 0,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = accessibility.minTouchTarget),
    ) {
        if (isSubmitting) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
            Text(text = stringResource(R.string.massbim_bug_submitting))
        } else if (cooldownRemainingSec > 0) {
            Text(text = stringResource(R.string.massbim_bug_cooldown, cooldownRemainingSec))
        } else {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
            Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
            Text(text = stringResource(R.string.massbim_action_send_report))
        }
    }
}
