package com.bysnstudio.versealarm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bysnstudio.versealarm.R

// Colours and typeface come from Verses, the sister web app.
private val Light = lightColorScheme(
    primary = Color(0xFF930F18), onPrimary = Color(0xFFF7F1E6),
    primaryContainer = Color(0xFFEFD9CF), onPrimaryContainer = Color(0xFF5E0A10),
    secondary = Color(0xFF54483F), onSecondary = Color(0xFFF7F1E6),
    secondaryContainer = Color(0xFFEFD9CF), onSecondaryContainer = Color(0xFF5E0A10),
    tertiary = Color(0xFF7A4A00), onTertiary = Color(0xFFF7F1E6),
    tertiaryContainer = Color(0xFFF3DDB4), onTertiaryContainer = Color(0xFF3D2500),
    background = Color(0xFFF7F1E6), onBackground = Color(0xFF1D1815),
    surface = Color(0xFFF7F1E6), onSurface = Color(0xFF1D1815),
    surfaceVariant = Color(0xFFEFE6D5), onSurfaceVariant = Color(0xFF54483F),
    surfaceContainerLowest = Color(0xFFFBF7EF), surfaceContainerLow = Color(0xFFF3EBDD),
    surfaceContainer = Color(0xFFEFE6D5), surfaceContainerHigh = Color(0xFFE9DEC9), surfaceContainerHighest = Color(0xFFE3D6BE),
    outline = Color(0xFF85766A), outlineVariant = Color(0xFFDCCFB9),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF29A91), onPrimary = Color(0xFF17120F),
    primaryContainer = Color(0xFF4A2521), onPrimaryContainer = Color(0xFFFAD5D0),
    secondary = Color(0xFFC4B6A6), onSecondary = Color(0xFF17120F),
    secondaryContainer = Color(0xFF4A2521), onSecondaryContainer = Color(0xFFFAD5D0),
    tertiary = Color(0xFFF0BE6E), onTertiary = Color(0xFF17120F),
    tertiaryContainer = Color(0xFF46340F), onTertiaryContainer = Color(0xFFF8E0B4),
    background = Color(0xFF17120F), onBackground = Color(0xFFF3EBDF),
    surface = Color(0xFF17120F), onSurface = Color(0xFFF3EBDF),
    surfaceVariant = Color(0xFF231B16), onSurfaceVariant = Color(0xFFC4B6A6),
    surfaceContainerLowest = Color(0xFF110D0B), surfaceContainerLow = Color(0xFF1D1613),
    surfaceContainer = Color(0xFF231B16), surfaceContainerHigh = Color(0xFF2E241E), surfaceContainerHighest = Color(0xFF3A2E27),
    outline = Color(0xFF9A8B7D), outlineVariant = Color(0xFF3D3029),
)

@OptIn(ExperimentalTextApi::class)
private fun atkinson(weight: Int) =
    Font(R.font.atkinson, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val Atkinson = FontFamily(atkinson(400), atkinson(500), atkinson(600), atkinson(700))

private fun type(size: Int, line: Int, weight: Int = 400) =
    TextStyle(fontFamily = Atkinson, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight))

private val Type = Typography(
    displayLarge = type(72, 76, 600), displayMedium = type(52, 56, 600), displaySmall = type(36, 42, 600),
    headlineLarge = type(30, 38, 600), headlineMedium = type(26, 34, 600), headlineSmall = type(22, 30, 600),
    titleLarge = type(20, 26, 600), titleMedium = type(18, 24, 600), titleSmall = type(16, 22, 600),
    bodyLarge = type(18, 26), bodyMedium = type(16, 23), bodySmall = type(14, 20),
    labelLarge = type(16, 22, 600), labelMedium = type(14, 18, 600), labelSmall = type(13, 17, 600),
)

@Composable
fun VerseAlarmTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (dark) Dark else Light,
    typography = Type,
    shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(12.dp)),
    content = content,
)
