package com.massbim.sample

import com.massbim.core.common.util.LocaleFormatters
import com.massbim.core.network.update.ReleaseUpdateInfo
import com.massbim.core.network.update.SemVerComparator
import com.massbim.core.ui.update.UpdatePromptState

internal object UpdatePromptMapper {
    fun toAvailableState(release: ReleaseUpdateInfo): UpdatePromptState.Available =
        UpdatePromptState.Available(
            versionTag = SemVerComparator.normalizeVersionTag(release.versionTag),
            changelog = release.changelog,
            formattedSize =
                release.apkSizeBytes
                    .takeIf { it > 0L }
                    ?.let { LocaleFormatters.formatFileSizeDisplay(bytes = it) },
        )
}
