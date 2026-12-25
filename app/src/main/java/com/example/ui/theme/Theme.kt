package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppAccent
import com.example.data.model.AppThemeMode

val InterFontFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))
val JetBrainsMonoFontFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val MerriweatherFontFamily = FontFamily(Font(R.font.merriweather, FontWeight.Normal))

@Immutable
data class SongBinderPalette(
    val isDark: Boolean,
    val bgPrimary: Color,
    val bgSecondary: Color,
    val bgTertiary: Color,
    val bgQuaternary: Color,
    val accent: Color,
    val secondaryText: Color,
    val tertiaryAccent: Color,
    val danger: Color,
    val warning: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color
)

val LocalSongBinderPalette = staticCompositionLocalOf {
    SongBinderPalette(
        isDark = true,
        bgPrimary = Color(0xFF050505),
        bgSecondary = Color(0xFF0F1115),
        bgTertiary = Color(0xFF1A1D23),
        bgQuaternary = Color(0xFF252932),
        accent = Color(0xFF22C55E),
        secondaryText = Color(0xFFEAB308),
        tertiaryAccent = Color(0xFF3B82F6),
        danger = Color(0xFFEF4444),
        warning = Color(0xFFF59E0B),
        border = Color(0x14FFFFFF),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF9CA3AF),
        textMuted = Color(0xFF6B7280),
        onAccent = Color(0xFF020617)
    )
}

object SongBinderTheme {
    val palette: SongBinderPalette
        @Composable get() = LocalSongBinderPalette.current
}

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.5).sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.8.sp
    )
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SongBinderTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accent: AppAccent = AppAccent.GREEN,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        else -> themeMode
    }

    val palette = when (effectiveMode) {
        AppThemeMode.LIGHT -> SongBinderPalette(
            isDark = false,
            bgPrimary = Color(0xFFF8FAFC),
            bgSecondary = Color(0xFFFFFFFF),
            bgTertiary = Color(0xFFF1F5F9),
            bgQuaternary = Color(0xFFE2E8F0),
            accent = Color(accent.lightHex),
            secondaryText = Color(0xFFCA8A04),
            tertiaryAccent = Color(0xFF2563EB),
            danger = Color(0xFFDC2626),
            warning = Color(0xFFD97706),
            border = Color(0x14000000),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            textMuted = Color(0xFF64748B),
            onAccent = Color(0xFF020617)
        )
        AppThemeMode.AMOLED -> SongBinderPalette(
            isDark = true,
            bgPrimary = Color(0xFF000000),
            bgSecondary = Color(0xFF101010),
            bgTertiary = Color(0xFF111111),
            bgQuaternary = Color(0xFF1C1C1C),
            accent = Color(accent.darkHex),
            secondaryText = Color(0xFFEAB308),
            tertiaryAccent = Color(0xFF3B82F6),
            danger = Color(0xFFEF4444),
            warning = Color(0xFFF59E0B),
            border = Color(0x1FFFFFFF),
            textPrimary = Color(0xFFF5F5F5),
            textSecondary = Color(0xFFA3A3A3),
            textMuted = Color(0xFF737373),
            onAccent = Color(0xFF000000)
        )
        else -> SongBinderPalette(
            isDark = true,
            bgPrimary = Color(0xFF050505),
            bgSecondary = Color(0xFF0F1115),
            bgTertiary = Color(0xFF1A1D23),
            bgQuaternary = Color(0xFF252932),
            accent = Color(accent.darkHex),
            secondaryText = Color(0xFFEAB308),
            tertiaryAccent = Color(0xFF3B82F6),
            danger = Color(0xFFEF4444),
            warning = Color(0xFFF59E0B),
            border = Color(0x14FFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF9CA3AF),
            textMuted = Color(0xFF6B7280),
            onAccent = Color(0xFF020617)
        )
    }

    val colorScheme: ColorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.secondaryText,
            tertiary = palette.tertiaryAccent,
            background = palette.bgPrimary,
            onBackground = palette.textPrimary,
            surface = palette.bgSecondary,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.bgTertiary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.secondaryText,
            tertiary = palette.tertiaryAccent,
            background = palette.bgPrimary,
            onBackground = palette.textPrimary,
            surface = palette.bgSecondary,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.bgTertiary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalSongBinderPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
