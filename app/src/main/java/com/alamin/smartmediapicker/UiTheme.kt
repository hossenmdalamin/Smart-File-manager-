package com.alamin.smartmediapicker

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import java.util.Locale

@Immutable
data class AppPalette(
    val isDark: Boolean,
    val primary: Color,
    val primarySoft: Color,
    val primarySoftText: Color,
    val accentAmber: Color,
    val accentAmberSoft: Color,
    val activeGreen: Color,
    val activeGreenSoft: Color,
    val activeGreenBorder: Color,
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val warningBg: Color,
    val warningText: Color,
    val tilePlaceholder: Color,
)

private val LightPalette = AppPalette(
    isDark = false,
    primary = Color(0xFF2563EB),
    primarySoft = Color(0xFFDBEAFE),
    primarySoftText = Color(0xFF1E40AF),
    accentAmber = Color(0xFFD97706),
    accentAmberSoft = Color(0xFFFEF3C7),
    activeGreen = Color(0xFF059669),
    activeGreenSoft = Color(0xFFD1FAE5),
    activeGreenBorder = Color(0xFF6EE7B7),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF1F5FD),
    border = Color(0xFFE2E8F0),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    danger = Color(0xFFDC2626),
    warningBg = Color(0xFFFEF3C7),
    warningText = Color(0xFF92400E),
    tilePlaceholder = Color(0xFFE2E8F0),
)

private val DarkPalette = AppPalette(
    isDark = true,
    primary = Color(0xFF60A5FA),
    primarySoft = Color(0xFF1E3A8A),
    primarySoftText = Color(0xFFDBEAFE),
    accentAmber = Color(0xFFFBBF24),
    accentAmberSoft = Color(0xFF451A03),
    activeGreen = Color(0xFF34D399),
    activeGreenSoft = Color(0xFF064E3B),
    activeGreenBorder = Color(0xFF059669),
    background = Color(0xFF0B1120),
    surface = Color(0xFF111827),
    surfaceMuted = Color(0xFF1E293B),
    border = Color(0xFF283548),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    danger = Color(0xFFF87171),
    warningBg = Color(0xFF451A03),
    warningText = Color(0xFFFCD34D),
    tilePlaceholder = Color(0xFF1E293B),
)

val LocalAppPalette = staticCompositionLocalOf { LightPalette }

object AppTheme {
    val colors: AppPalette
        @Composable get() = LocalAppPalette.current
}

@Composable
fun SmartMediaPickerTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    val materialScheme = if (dark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = Color(0xFF0B1120),
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primarySoftText,
            secondary = palette.accentAmber,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceMuted,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = Color.White,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primarySoftText,
            secondary = palette.accentAmber,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceMuted,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
        )
    }

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content,
        )
    }
}

fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSec = durationMs / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
