package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HorrorColorScheme = darkColorScheme(
    primary = VhsRed,
    onPrimary = TextPrimary,
    secondary = PhosphorCyan,
    onSecondary = HorrorVoid,
    tertiary = CoopIndigo,
    background = HorrorVoid,
    onBackground = TextPrimary,
    surface = HorrorSurface,
    onSurface = TextPrimary,
    surfaceVariant = HorrorCard,
    onSurfaceVariant = TextSecondary,
    error = VhsRed,
    outline = HorrorBorder
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HorrorColorScheme,
        typography = Typography,
        content = content
    )
}
