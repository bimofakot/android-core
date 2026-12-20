package com.massbim.core.common.util

import android.content.Context
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Standar pemformatan Massbim Dev:
 * - Tampilan UI default memakai Locale("id", "ID") dengan satuan SI desimal (basis 1000).
 * - Seluruh fungsi format tampilan menghormati parameter `locale` melalui [DecimalFormatSymbols].
 * - Logika internal, query database, kunci preferensi, dan JSON wajib memakai [Locale.ROOT].
 */
public object LocaleFormatters {
    public val DISPLAY_LOCALE: Locale = Locale.forLanguageTag("id-ID")
    public val INTERNAL_LOCALE: Locale = Locale.ROOT

    private const val SI_BASE: Double = 1000.0
    private const val PERCENT_SCALE: Float = 100f
    private const val LONG_SIZE_PATTERN: String = "0.00"
    private const val SHORT_SIZE_PATTERN: String = "0.0"
    private const val PERCENT_PATTERN: String = "0.0"
    private val SI_UNITS: Array<String> = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

    /**
     * Memformat ukuran file (SI desimal, 2 digit desimal untuk KB ke atas) sesuai [locale].
     * Parameter [context] dipertahankan untuk kompatibilitas dengan pemanggil lama.
     */
    @Suppress("UNUSED_PARAMETER")
    public fun formatFileSizeDisplay(
        context: Context,
        bytes: Long,
        locale: Locale = DISPLAY_LOCALE,
    ): String = formatFileSizeDisplay(bytes = bytes, locale = locale)

    /**
     * Memformat ukuran file (SI desimal, 2 digit desimal untuk KB ke atas) sesuai [locale].
     */
    public fun formatFileSizeDisplay(
        bytes: Long,
        locale: Locale = DISPLAY_LOCALE,
    ): String = formatSiBytes(bytes = bytes, locale = locale, pattern = LONG_SIZE_PATTERN)

    /**
     * Memformat ukuran file ringkas (SI desimal, 1 digit desimal untuk KB ke atas) sesuai [locale].
     * Parameter [context] dipertahankan untuk kompatibilitas dengan pemanggil lama.
     */
    @Suppress("UNUSED_PARAMETER")
    public fun formatShortFileSizeDisplay(
        context: Context,
        bytes: Long,
        locale: Locale = DISPLAY_LOCALE,
    ): String = formatShortFileSizeDisplay(bytes = bytes, locale = locale)

    /**
     * Memformat ukuran file ringkas (SI desimal, 1 digit desimal untuk KB ke atas) sesuai [locale].
     */
    public fun formatShortFileSizeDisplay(
        bytes: Long,
        locale: Locale = DISPLAY_LOCALE,
    ): String = formatSiBytes(bytes = bytes, locale = locale, pattern = SHORT_SIZE_PATTERN)

    /**
     * Memformat pecahan (0..1) menjadi string persentase 1 digit desimal sesuai [locale].
     */
    public fun formatPercentageDisplay(
        fraction: Float,
        locale: Locale = DISPLAY_LOCALE,
    ): String {
        val clamped = fraction.coerceIn(0f, 1f) * PERCENT_SCALE
        val formatter = createDecimalFormat(pattern = PERCENT_PATTERN, locale = locale)
        return "${formatter.format(clamped)}%"
    }

    public fun normalizeInternalKey(raw: String): String = raw.trim().lowercase(INTERNAL_LOCALE)

    public fun formatInternalDecimal(
        value: Double,
        decimals: Int = 2,
    ): String = String.format(INTERNAL_LOCALE, "%.${decimals}f", value)

    private fun formatSiBytes(
        bytes: Long,
        locale: Locale,
        pattern: String,
    ): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        if (safeBytes < SI_BASE) {
            return "$safeBytes ${SI_UNITS[0]}"
        }
        var value = safeBytes.toDouble()
        var unitIndex = 0
        while (value >= SI_BASE && unitIndex < SI_UNITS.lastIndex) {
            value /= SI_BASE
            unitIndex++
        }
        val formatter = createDecimalFormat(pattern = pattern, locale = locale)
        return "${formatter.format(value)} ${SI_UNITS[unitIndex]}"
    }

    private fun createDecimalFormat(
        pattern: String,
        locale: Locale,
    ): DecimalFormat =
        DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale)).apply {
            roundingMode = RoundingMode.HALF_UP
        }
}
