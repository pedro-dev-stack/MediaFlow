package com.mediaflow.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/* ───────────────  Cores extras (fora do Material)  ─────────────── */

@Immutable
data class ExtraColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val onGradient: Color,
    val glowAlpha: Float
) {
    /** Cor de marca SÓLIDA. Mantida como Brush apenas por compatibilidade; não há gradiente. */
    fun brush(): Brush = SolidColor(gradientStart)
}

private val DarkExtraColors = ExtraColors(
    success = Color(0xFF34D399),
    onSuccess = Color(0xFF00382A),
    successContainer = Color(0xFF0F3D2E),
    warning = Color(0xFFFBBF24),
    gradientStart = Color(0xFFFF5A1F),
    gradientEnd = Color(0xFFFF5A1F),
    onGradient = Color.White,
    glowAlpha = 0f
)

private val LightExtraColors = ExtraColors(
    success = Color(0xFF059669),
    onSuccess = Color.White,
    successContainer = Color(0xFFD1FAE5),
    warning = Color(0xFFD97706),
    gradientStart = Color(0xFFFF5A1F),
    gradientEnd = Color(0xFFFF5A1F),
    onGradient = Color.White,
    glowAlpha = 0f
)

val LocalExtraColors = staticCompositionLocalOf { DarkExtraColors }

object MediaFlowTheme {
    val extra: ExtraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtraColors.current
}

/* ───────────────  Esquemas de cor  ─────────────── */

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF5A1F),
    onPrimary = Color(0xFF0C0D0F),
    primaryContainer = Color(0xFF261611),
    onPrimaryContainer = Color(0xFFFFB89A),
    secondary = Color(0xFFFF7A45),
    onSecondary = Color(0xFF0C0D0F),
    secondaryContainer = Color(0xFF261611),
    onSecondaryContainer = Color(0xFFFFB89A),
    tertiary = Color(0xFFFF8A5C),
    onTertiary = Color(0xFF0C0D0F),
    tertiaryContainer = Color(0xFF2E1A10),
    onTertiaryContainer = Color(0xFFFFD9C7),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5F0A05),
    errorContainer = Color(0xFF7A1A14),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0C0D0F),
    onBackground = Color(0xFFF4F5F7),
    surface = Color(0xFF0C0D0F),
    onSurface = Color(0xFFF4F5F7),
    surfaceVariant = Color(0xFF1E2127),
    onSurfaceVariant = Color(0xFF8F96A3),
    surfaceTint = Color(0xFFFF5A1F),
    surfaceDim = Color(0xFF0C0D0F),
    surfaceBright = Color(0xFF1E2127),
    surfaceContainerLowest = Color(0xFF0C0D0F),
    surfaceContainerLow = Color(0xFF15171B),
    surfaceContainer = Color(0xFF15171B),
    surfaceContainerHigh = Color(0xFF1E2127),
    surfaceContainerHighest = Color(0xFF2A2E37),
    outline = Color(0xFF8F96A3),
    outlineVariant = Color(0xFF2A2E37),
    inverseSurface = Color(0xFFF4F5F7),
    inverseOnSurface = Color(0xFF2A2E37),
    inversePrimary = Color(0xFFFF5A1F),
    scrim = Color(0xFF000000)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFFF5A1F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE2D6),
    onPrimaryContainer = Color(0xFF261611),
    secondary = Color(0xFFE04E16),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2D6),
    onSecondaryContainer = Color(0xFF261611),
    tertiary = Color(0xFFC9450F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE9DF),
    onTertiaryContainer = Color(0xFF2E1A10),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF0C0D0F),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF0C0D0F),
    surfaceVariant = Color(0xFFE7E9EE),
    onSurfaceVariant = Color(0xFF5A616E),
    surfaceTint = Color(0xFFFF5A1F),
    surfaceDim = Color(0xFFDDE0E6),
    surfaceBright = Color(0xFFF7F8FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F3F6),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE7E9EE),
    surfaceContainerHighest = Color(0xFFE2E4EA),
    outline = Color(0xFF8F96A3),
    outlineVariant = Color(0xFFC9CDD6),
    inverseSurface = Color(0xFF1E2127),
    inverseOnSurface = Color(0xFFF4F5F7),
    inversePrimary = Color(0xFFFF8A5C),
    scrim = Color(0xFF000000)
)

/* ───────────────  Tipografia (mais contraste de escala, títulos fortes)  ─────────────── */

private fun ts(weight: FontWeight, size: Int, line: Int, spacing: Double) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp
)

val Typography = Typography(
    displayLarge = ts(FontWeight.Bold, 57, 64, -1.0),
    displayMedium = ts(FontWeight.Bold, 45, 52, -0.75),
    displaySmall = ts(FontWeight.Bold, 36, 44, -0.5),
    headlineLarge = ts(FontWeight.Bold, 32, 38, -0.6),
    headlineMedium = ts(FontWeight.Bold, 28, 34, -0.6),
    headlineSmall = ts(FontWeight.SemiBold, 22, 28, -0.3),
    titleLarge = ts(FontWeight.SemiBold, 20, 26, -0.1),
    titleMedium = ts(FontWeight.SemiBold, 16, 22, 0.0),
    titleSmall = ts(FontWeight.SemiBold, 14, 20, 0.1),
    bodyLarge = ts(FontWeight.Normal, 16, 24, 0.1),
    bodyMedium = ts(FontWeight.Normal, 14, 21, 0.1),
    bodySmall = ts(FontWeight.Normal, 12, 17, 0.2),
    labelLarge = ts(FontWeight.SemiBold, 14, 20, 0.1),
    labelMedium = ts(FontWeight.SemiBold, 12, 16, 0.5),
    labelSmall = ts(FontWeight.SemiBold, 11, 14, 0.5)
)

/* ───────────────  Formas (mais retas, linguagem flat)  ─────────────── */

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/* ───────────────  Tema  ─────────────── */

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
fun Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extra = if (darkTheme) DarkExtraColors else LightExtraColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            // Barras transparentes: o ScreenBackground cuida dos insets
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
