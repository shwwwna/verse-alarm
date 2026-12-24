package com.bysnstudio.versealarm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF10151F)
private val Amber = Color(0xFFF2B75B)

private val Dark = darkColorScheme(
    primary = Amber, onPrimary = Ink,
    primaryContainer = Color(0xFF4A3819), onPrimaryContainer = Color(0xFFFFE2B3),
    secondaryContainer = Color(0xFF4A3819), onSecondaryContainer = Color(0xFFFFE2B3),
    tertiaryContainer = Color(0xFF4A3819), onTertiaryContainer = Color(0xFFFFE2B3),
    background = Ink, onBackground = Color(0xFFECE6DA),
    surface = Ink, onSurface = Color(0xFFECE6DA),
    surfaceVariant = Color(0xFF252D3C), onSurfaceVariant = Color(0xFFBDB7AB),
    surfaceContainerLow = Color(0xFF1A212E), surfaceContainer = Color(0xFF1A212E),
    surfaceContainerHigh = Color(0xFF222A39), surfaceContainerHighest = Color(0xFF2A3344),
)

private val Light = lightColorScheme(
    primary = Color(0xFF7D5209), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDEA9), onPrimaryContainer = Color(0xFF2B1B00),
    secondaryContainer = Color(0xFFFFDEA9), onSecondaryContainer = Color(0xFF2B1B00),
    tertiaryContainer = Color(0xFFFFDEA9), onTertiaryContainer = Color(0xFF2B1B00),
    background = Color(0xFFFBF7F0), onBackground = Ink,
    surface = Color(0xFFFBF7F0), onSurface = Ink,
    surfaceVariant = Color(0xFFEDE4D3), onSurfaceVariant = Color(0xFF514B3F),
    surfaceContainerLow = Color(0xFFF4EEE2), surfaceContainer = Color(0xFFF4EEE2),
    surfaceContainerHigh = Color(0xFFEFE8DA), surfaceContainerHighest = Color(0xFFE9E1D1),
)

@Composable
fun VerseAlarmTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(if (dark) Dark else Light, content = content)
