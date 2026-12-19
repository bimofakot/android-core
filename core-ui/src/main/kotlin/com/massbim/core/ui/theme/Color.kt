package com.massbim.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
public data class MassbimSemanticColors(
    public val success: Color,
    public val onSuccess: Color,
    public val successContainer: Color,
    public val onSuccessContainer: Color,
    public val warning: Color,
    public val onWarning: Color,
    public val warningContainer: Color,
    public val onWarningContainer: Color,
    public val info: Color,
    public val onInfo: Color,
    public val infoContainer: Color,
    public val onInfoContainer: Color,
)

public val MassbimLightSemanticColors: MassbimSemanticColors =
    MassbimSemanticColors(
        success = Color(0xFF059669),
        onSuccess = Color(0xFFFFFFFF),
        successContainer = Color(0xFFD1FAE5),
        onSuccessContainer = Color(0xFF064E3B),
        warning = Color(0xFFD97706),
        onWarning = Color(0xFFFFFFFF),
        warningContainer = Color(0xFFFEF3C7),
        onWarningContainer = Color(0xFF78350F),
        info = Color(0xFF0284C7),
        onInfo = Color(0xFFFFFFFF),
        infoContainer = Color(0xFFE0F2FE),
        onInfoContainer = Color(0xFF0C4A6E),
    )

public val MassbimDarkSemanticColors: MassbimSemanticColors =
    MassbimSemanticColors(
        success = Color(0xFF34D399),
        onSuccess = Color(0xFF022C22),
        successContainer = Color(0xFF064E3B),
        onSuccessContainer = Color(0xFFD1FAE5),
        warning = Color(0xFFFBBF24),
        onWarning = Color(0xFF451A03),
        warningContainer = Color(0xFF78350F),
        onWarningContainer = Color(0xFFFEF3C7),
        info = Color(0xFF38BDF8),
        onInfo = Color(0xFF082F49),
        infoContainer = Color(0xFF0C4A6E),
        onInfoContainer = Color(0xFFE0F2FE),
    )

public val LocalMassbimSemanticColors: ProvidableCompositionLocal<MassbimSemanticColors> =
    staticCompositionLocalOf { MassbimLightSemanticColors }

public val MassbimLightColorScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF2563EB),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDBEAFE),
        onPrimaryContainer = Color(0xFF1E3A8A),
        secondary = Color(0xFF0D9488),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCCFBF1),
        onSecondaryContainer = Color(0xFF134E4A),
        tertiary = Color(0xFF475569),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFE2E8F0),
        onTertiaryContainer = Color(0xFF1E293B),
        background = Color(0xFFF8FAFC),
        onBackground = Color(0xFF0F172A),
        surface = Color(0xFFF8FAFC),
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE2E8F0),
        onSurfaceVariant = Color(0xFF475569),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1F5F9),
        surfaceContainer = Color(0xFFE2E8F0),
        surfaceContainerHigh = Color(0xFFCBD5E1),
        surfaceContainerHighest = Color(0xFF94A3B8),
        outline = Color(0xFF64748B),
        outlineVariant = Color(0xFFCBD5E1),
        error = Color(0xFFDC2626),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D),
    )

public val MassbimDarkColorScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF93C5FD),
        onPrimary = Color(0xFF0F172A),
        primaryContainer = Color(0xFF1E3A8A),
        onPrimaryContainer = Color(0xFFDBEAFE),
        secondary = Color(0xFF2DD4BF),
        onSecondary = Color(0xFF042F2E),
        secondaryContainer = Color(0xFF115E59),
        onSecondaryContainer = Color(0xFFCCFBF1),
        tertiary = Color(0xFF94A3B8),
        onTertiary = Color(0xFF1E293B),
        tertiaryContainer = Color(0xFF334155),
        onTertiaryContainer = Color(0xFFE2E8F0),
        background = Color(0xFF0B0F19),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF0B0F19),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1E293B),
        onSurfaceVariant = Color(0xFFCBD5E1),
        surfaceContainerLowest = Color(0xFF070A12),
        surfaceContainerLow = Color(0xFF111827),
        surfaceContainer = Color(0xFF162033),
        surfaceContainerHigh = Color(0xFF1E293B),
        surfaceContainerHighest = Color(0xFF334155),
        outline = Color(0xFF64748B),
        outlineVariant = Color(0xFF334155),
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF7F1D1D),
        onErrorContainer = Color(0xFFFEE2E2),
    )
