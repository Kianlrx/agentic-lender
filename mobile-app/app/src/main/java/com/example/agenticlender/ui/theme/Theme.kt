package com.example.agenticlender.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Global theme state holder for dynamic dark mode switching
object ThemeState {
    var isDarkTheme = mutableStateOf(false)
}

// Dark Mode Color Palette (Striking Midnight Blue & Electric Blue Accents)
private val DarkColorScheme = darkColorScheme(
    primary = BrightBluePrimary,
    onPrimary = OnBrightBluePrimary,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = BrightBlueSecondary,
    onSecondary = Color(0xFF090D16),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = BrightBlueTertiary,
    background = DarkBackground,
    onBackground = Color(0xFFF8FAFC),
    surface = DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = DarkBlueCardBorder,
    outlineVariant = Color(0xFF1E293B)
)

// Light Mode Color Palette (Vibrant Blue & Crisp Surfaces)
private val LightColorScheme = lightColorScheme(
    primary = RoyalBluePrimary,
    onPrimary = OnRoyalBluePrimary,
    primaryContainer = Color(0xFFE2EDFF),
    onPrimaryContainer = Color(0xFF0038A8),
    secondary = RoyalBlueSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFBAE6FD),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = RoyalBlueTertiary,
    background = LightBlueBackground,
    onBackground = Color(0xFF0F172A),
    surface = LightBlueSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = LightBlueSurfaceVariant,
    onSurfaceVariant = Color(0xFF334155),
    outline = LightBlueCardBorder,
    outlineVariant = Color(0xFFCBD5E1)
)

// Main Agentic Lender Compose Theme
@Composable
fun AgenticLenderTheme(
    darkTheme: Boolean = ThemeState.isDarkTheme.value,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) -> {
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
