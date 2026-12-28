package dev.marlschu.klartext

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val KlarTextShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun KlarTextTheme(
    themeMode: AppThemeMode = Prefs.themeMode,
    dynamicColor: Boolean = Prefs.dynamicColor,
    amoledDark: Boolean = Prefs.amoledDark,
    reducedMotion: Boolean = Prefs.reducedMotion,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val canUseDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val baseScheme = when {
        darkTheme && canUseDynamicColor -> dynamicDarkColorScheme(context)
        !darkTheme && canUseDynamicColor -> dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme(
            primary = Color(0xFFD0BCFF),
            primaryContainer = Color(0xFF4F378B),
            secondaryContainer = Color(0xFF4A4458),
        )
        else -> lightColorScheme(
            primary = Color(0xFF6750A4),
            primaryContainer = Color(0xFFEADDFF),
            secondaryContainer = Color(0xFFE8DEF8),
        )
    }
    val colorScheme = when {
        darkTheme && amoledDark -> baseScheme.amoled()
        !darkTheme && themeMode == AppThemeMode.LIGHT -> baseScheme.white()
        else -> baseScheme
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive(),
        shapes = KlarTextShapes,
        typography = Typography(),
        content = content,
    )
}

private fun ColorScheme.white(): ColorScheme = copy(
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFF2F2F2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF7F7F7),
    surfaceContainerHighest = Color(0xFFFAFAFA),
)

private fun ColorScheme.amoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF121212),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color(0xFF080808),
    surfaceContainerHigh = Color(0xFF101010),
    surfaceContainerHighest = Color(0xFF161616),
)
