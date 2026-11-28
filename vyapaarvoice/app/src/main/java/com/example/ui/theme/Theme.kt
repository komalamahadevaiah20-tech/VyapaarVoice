package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VyapaarDarkColorScheme = darkColorScheme(
    primary = CyanGlow,
    onPrimary = NavyVoid,
    primaryContainer = TealContainer,
    onPrimaryContainer = MintTeal,
    secondary = VividViolet,
    onSecondary = TextPrimary,
    secondaryContainer = SoftVioletContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = TealAccent,
    onTertiary = NavyVoid,
    background = NavyBase,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = TextSecondary,
    outline = NavyCardBorder,
    outlineVariant = NavyElevated,
    error = ExpenseCoral,
    onError = NavyVoid
)

private val VyapaarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VyapaarVoiceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VyapaarDarkColorScheme,
        typography = VyapaarTypography,
        shapes = VyapaarShapes,
        content = content
    )
}
