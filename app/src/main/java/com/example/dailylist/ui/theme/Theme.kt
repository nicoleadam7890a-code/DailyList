package com.example.dailylist.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = PeriwinklePrimary,
    onPrimary = Color(0xFF0F1A45),
    primaryContainer = PeriwinkleContainer,
    onPrimaryContainer = OnPeriwinkleContainer,
    secondary = SnowSecondary,
    onSecondary = SlateBackground,
    secondaryContainer = SlateSurfaceVariant,
    onSecondaryContainer = SnowPrimary,
    tertiary = PriorityLowColor,
    background = SlateBackground,
    onBackground = SnowPrimary,
    surface = SlateSurface,
    onSurface = SnowPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SnowSecondary,
    surfaceContainerLowest = SlateBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2B303C),
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = PriorityHighColor,
    onError = Color.White,
    errorContainer = PriorityHighContainerDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = InkSecondary,
    onSecondary = Color.White,
    secondaryContainer = PaperSurfaceVariant,
    onSecondaryContainer = InkPrimary,
    tertiary = PriorityLowColor,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBackground,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE7E4DC),
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = PriorityHighColor,
    onError = Color.White,
    errorContainer = PriorityHighContainerLight,
    onErrorContainer = Color(0xFF6B1812)
)

@Composable
fun DailyListTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
