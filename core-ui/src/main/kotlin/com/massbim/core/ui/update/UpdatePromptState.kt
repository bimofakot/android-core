package com.massbim.core.ui.update

import androidx.compose.runtime.Immutable

@Immutable
public sealed interface UpdatePromptState {
    public data object Hidden : UpdatePromptState

    public data object Checking : UpdatePromptState

    public data object UpToDate : UpdatePromptState

    @Immutable
    public data class Available(
        /** Versi tanpa prefix "v" (contoh: "0.5.0"). UI menambahkan "v" sendiri. */
        public val versionTag: String,
        public val changelog: String = "",
        public val formattedSize: String? = null,
    ) : UpdatePromptState

    @Immutable
    public data class Downloading(
        /** Versi tanpa prefix "v" (contoh: "0.5.0"). UI menambahkan "v" sendiri. */
        public val versionTag: String,
        public val progress: Float,
        public val progressLabel: String? = null,
    ) : UpdatePromptState

    public data object Verifying : UpdatePromptState

    @Immutable
    public data class PermissionRequired(
        /** Versi tanpa prefix "v" (contoh: "0.5.0"). UI menambahkan "v" sendiri. */
        public val versionTag: String,
    ) : UpdatePromptState

    @Immutable
    public data class ReadyToInstall(
        /** Versi tanpa prefix "v" (contoh: "0.5.0"). UI menambahkan "v" sendiri. */
        public val versionTag: String,
    ) : UpdatePromptState

    @Immutable
    public data class Error(
        public val message: String,
        public val canRetryDownload: Boolean = false,
    ) : UpdatePromptState
}
