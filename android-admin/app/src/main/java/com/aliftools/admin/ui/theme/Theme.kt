package com.aliftools.admin.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * All Seba emerald (`--accent` / `#0D8F68`) paired with warm amber (`#B45309`)
 * for pending review items and neutral forest-tinted surfaces for high legibility
 * in both bright shop-counter lighting and dark mode.
 */
private val Leaf = Color(0xFF0D8F68)
private val LeafInk = Color(0xFF064E3B)
private val LeafSoft = Color(0xFFD1FAE5)
private val Amber = Color(0xFFB45309)
private val AmberSoft = Color(0xFFFEF3C7)
private val AmberInk = Color(0xFF78350F)

private val LightColors = lightColorScheme(
    primary = Leaf,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LeafSoft,
    onPrimaryContainer = LeafInk,
    secondary = Color(0xFF335C4D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9ECE3),
    onSecondaryContainer = Color(0xFF0F261D),
    tertiary = Amber,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = AmberInk,
    background = Color(0xFFF4F7F5),
    onBackground = Color(0xFF111E19),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111E19),
    surfaceVariant = Color(0xFFE5EFEA),
    onSurfaceVariant = Color(0xFF42564D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FAF8),
    surfaceContainer = Color(0xFFEEF3F0),
    surfaceContainerHigh = Color(0xFFE5EDE8),
    surfaceContainerHighest = Color(0xFFDCE7E1),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF6B7C74),
    outlineVariant = Color(0xFFD4E1DA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF065F46),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFFB4CDC2),
    onSecondary = Color(0xFF1F352C),
    secondaryContainer = Color(0xFF2E493E),
    onSecondaryContainer = Color(0xFFD5E8DF),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0B1310),
    onBackground = Color(0xFFE4EEE8),
    surface = Color(0xFF111B17),
    onSurface = Color(0xFFE4EEE8),
    surfaceVariant = Color(0xFF24352E),
    onSurfaceVariant = Color(0xFFBDD0C7),
    surfaceContainerLowest = Color(0xFF080E0C),
    surfaceContainerLow = Color(0xFF15201B),
    surfaceContainer = Color(0xFF1A2721),
    surfaceContainerHigh = Color(0xFF22312A),
    surfaceContainerHighest = Color(0xFF2B3C34),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF83968D),
    outlineVariant = Color(0xFF31433B),
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(fontSize = 15.5.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AlifAdminTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
