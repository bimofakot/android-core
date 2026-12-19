package com.massbim.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext

public enum class ThemeMode(public val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    public companion object {
        public fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
public fun MassbimTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    lightColorScheme: ColorScheme = MassbimLightColorScheme,
    darkColorScheme: ColorScheme = MassbimDarkColorScheme,
    lightSemanticColors: MassbimSemanticColors = MassbimLightSemanticColors,
    darkSemanticColors: MassbimSemanticColors = MassbimDarkSemanticColors,
    typography: Typography = Typography(),
    shapes: Shapes = MassbimShapes,
    accessibilityConfig: AccessibilityConfig = AccessibilityConfig.Standard,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> darkColorScheme
        else -> lightColorScheme
    }

    val semanticColors = if (isDark) darkSemanticColors else lightSemanticColors
    val reduceMotion = rememberSystemReduceMotion()
    val motionScheme = if (reduceMotion) SnapMotionScheme else MotionScheme.expressive()

    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalAccessibilityConfig provides accessibilityConfig,
        LocalMassbimSemanticColors provides semanticColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            motionScheme = motionScheme,
            content = content,
        )
    }
}
