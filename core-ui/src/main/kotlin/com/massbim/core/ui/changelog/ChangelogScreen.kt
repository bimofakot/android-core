package com.massbim.core.ui.changelog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.massbim.core.ui.R
import com.massbim.core.ui.theme.LocalAccessibilityConfig

private object ChangelogDefaults {
    const val MAX_GREETING_ITEMS: Int = 3
}

public enum class ChangelogCategory {
    FEATURE,
    IMPROVEMENT,
    FIX,
}

@Immutable
public data class ChangelogItemModel(
    public val category: ChangelogCategory,
    public val title: String,
    public val detail: String = "",
)

@Immutable
public data class ChangelogReleaseModel(
    public val versionName: String,
    public val dateLabel: String,
    public val headline: String,
    public val summary: String = "",
    public val items: List<ChangelogItemModel>,
)

@Composable
public fun ChangelogTimeline(
    currentVersionName: String,
    releases: List<ChangelogReleaseModel>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            itemsIndexed(
                items = releases,
                key = { _, release -> release.versionName },
            ) { index, release ->
                TimelineReleaseRow(
                    release = release,
                    isLatest = index == 0,
                    isInstalled = release.versionName == currentVersionName,
                    isLast = index == releases.lastIndex,
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun TimelineReleaseRow(
    release: ChangelogReleaseModel,
    isLatest: Boolean,
    isInstalled: Boolean,
    isLast: Boolean,
) {
    val dotColor = if (isLatest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val lineColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(
            modifier =
                Modifier
                    .width(20.dp)
                    .fillMaxHeight(),
        ) {
            val centerX = size.width / 2f
            val nodeY = 24.dp.toPx()
            if (!isLast) {
                drawLine(
                    color = lineColor,
                    start = Offset(centerX, nodeY),
                    end = Offset(centerX, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            if (isLatest) {
                drawCircle(
                    color = dotColor.copy(alpha = 0.2f),
                    radius = 9.dp.toPx(),
                    center = Offset(centerX, nodeY),
                )
            }
            drawCircle(
                color = dotColor,
                radius = 5.dp.toPx(),
                center = Offset(centerX, nodeY),
            )
        }

        Card(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(bottom = 14.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor =
                        if (isLatest) {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                ),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "v${release.versionName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (isLatest) {
                            ChangelogStatusBadge(
                                text = stringResource(R.string.massbim_changelog_badge_latest),
                                isPrimary = true,
                            )
                        }
                        if (isInstalled) {
                            ChangelogStatusBadge(
                                text = stringResource(R.string.massbim_changelog_badge_installed),
                                isPrimary = false,
                            )
                        }
                    }
                    Text(
                        text = release.dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = release.headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (release.summary.isNotBlank()) {
                    Text(
                        text = release.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    release.items.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ChangelogCategoryBadge(category = item.category)
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (item.detail.isNotBlank()) {
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogStatusBadge(
    text: String,
    isPrimary: Boolean,
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color =
            if (isPrimary) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color =
                if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
public fun ChangelogCategoryBadge(
    category: ChangelogCategory,
    modifier: Modifier = Modifier,
) {
    val (bgColor, textColor, labelRes) =
        when (category) {
            ChangelogCategory.FEATURE ->
                Triple(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer,
                    R.string.massbim_changelog_cat_feature,
                )
            ChangelogCategory.IMPROVEMENT ->
                Triple(
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                    R.string.massbim_changelog_cat_improvement,
                )
            ChangelogCategory.FIX ->
                Triple(
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer,
                    R.string.massbim_changelog_cat_fix,
                )
        }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = bgColor,
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
public fun ChangelogGreetingDialog(
    release: ChangelogReleaseModel,
    onOpenFullChangelog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accessibility = LocalAccessibilityConfig.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = {
            Icon(
                imageVector = Icons.Outlined.NewReleases,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(text = "${stringResource(R.string.massbim_changelog_title)} • v${release.versionName}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = release.headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                release.items.take(ChangelogDefaults.MAX_GREETING_ITEMS).forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ChangelogCategoryBadge(category = item.category)
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenFullChangelog,
                modifier = Modifier.heightIn(min = accessibility.minTouchTarget),
            ) {
                Text(text = stringResource(R.string.massbim_action_see_all))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = accessibility.minTouchTarget),
            ) {
                Text(text = stringResource(R.string.massbim_action_understood))
            }
        },
    )
}
