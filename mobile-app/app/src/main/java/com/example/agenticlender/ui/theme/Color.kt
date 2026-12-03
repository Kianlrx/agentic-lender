package com.example.agenticlender.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Light Mode: Vibrant Electric Blue & Crisp Surfaces
val RoyalBluePrimary = Color(0xFF0066FF)
val RoyalBlueSecondary = Color(0xFF0256FF)
val RoyalBlueTertiary = Color(0xFF0088FF)

val LightBlueBackground = Color(0xFFF2F7FF)
val LightBlueSurface = Color(0xFFFFFFFF)
val LightBlueSurfaceVariant = Color(0xFFE2EDFF)
val LightBlueCardBorder = Color(0xFFBFDBFE)
val OnRoyalBluePrimary = Color(0xFFFFFFFF)

// Dark Mode: Deep Midnight Blue & Electric Bright Blue Accents
val BrightBluePrimary = Color(0xFF2563EB)
val BrightBlueSecondary = Color(0xFF38BDF8)
val BrightBlueTertiary = Color(0xFF60A5FA)
val DarkBackground = Color(0xFF090D16)
val DarkSurface = Color(0xFF10192A)
val DarkSurfaceVariant = Color(0xFF1E2D4A)
val DarkBlueCardBorder = Color(0xFF1E3A8A)
val OnBrightBluePrimary = Color(0xFFFFFFFF)

// Blue Gradients for Hero Headers & Cards
val RoyalBlueGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF0052CC), Color(0xFF0066FF), Color(0xFF0099FF))
)

val DarkBlueGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF1E40AF))
)

val BlueAccentGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF0066FF), Color(0xFF38BDF8))
)

