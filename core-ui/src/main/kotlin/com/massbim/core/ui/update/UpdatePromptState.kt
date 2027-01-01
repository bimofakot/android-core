package com.massbim.core.ui.update

import androidx.compose.runtime.Immutable

@Immutable
public sealed interface UpdatePromptState {
    public data object Hidden : UpdatePromptState

    public data object Checking : UpdatePromptState

    public data object UpToDate : UpdatePromptState

    @Immutable
    public data class Available(
        /** Versi tanpa prefix "v" (contoh: "0.6.0"). UI menambahkan "v" sendiri. */
        public val versionTag: String,
        public val changelog: String = "",
        public val formattedSize: String? = null
    ) : UpdatePromptState

    @Immutable
    public data class Error(public val message: String) : UpdatePromptState
}
