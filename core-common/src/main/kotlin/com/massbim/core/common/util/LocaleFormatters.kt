package com.massbim.core.common.util

import android.content.Context
import android.content.res.Configuration
import android.text.format.Formatter
import java.util.Locale

/**
 * Standar pemformatan Massbim Dev:
 * - Tampilan UI default memakai Locale("id", "ID") + Formatter.formatFileSize() (SI desimal).
 * - Logika internal, query database, kunci preferensi, dan JSON wajib memakai Locale.ROOT.
 */
public object LocaleFormatters {

    public val DISPLAY_LOCALE: Locale = Locale.forLanguageTag("id-ID")
    public val INTERNAL_LOCALE: Locale = Locale.ROOT

    public fun formatFileSizeDisplay(
        context: Context,
        bytes: Long,
        locale: Locale = DISPLAY_LOCALE,
    ): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        val localizedContext = createLocaleContext(context, locale)
        return Formatter.formatFileSize(localizedContext, safeBytes)
    }

    public fun formatShortFileSizeDisplay(
        context: Context,
        bytes: Long,
        locale: Locale = DISPLAY_LOCALE,
    ): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        val localizedContext = createLocaleContext(context, locale)
        return Formatter.formatShortFileSize(localizedContext, safeBytes)
    }

    public fun formatPercentageDisplay(
        fraction: Float,
        locale: Locale = DISPLAY_LOCALE,
    ): String {
        val clamped = fraction.coerceIn(0f, 1f) * 100f
        return String.format(locale, "%.1f%%", clamped)
    }

    public fun normalizeInternalKey(raw: String): String {
        return raw.trim().lowercase(INTERNAL_LOCALE)
    }

    public fun formatInternalDecimal(value: Double, decimals: Int = 2): String {
        return String.format(INTERNAL_LOCALE, "%.${decimals}f", value)
    }

    private fun createLocaleContext(context: Context, locale: Locale): Context {
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        return context.createConfigurationContext(config)
    }
}
