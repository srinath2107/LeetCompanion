package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = LeetGoldPrimary,
    onPrimary = MidnightBlack,
    secondary = LeetGoldSecondary,
    onSecondary = MidnightBlack,
    tertiary = LeetGoldTertiary,
    onTertiary = TextWhite,
    background = MidnightBlack,
    onBackground = TextWhite,
    surface = DeepSlate,
    onSurface = TextWhite,
    surfaceVariant = CardGrey,
    onSurfaceVariant = TextMuted,
    outline = BorderGrey
)

@Composable
fun LeetCompanionTheme(
    content: @Composable () -> Unit
) {
    // We enforce our highly customized Dark Theme for a premium LeetCode coding atmosphere!
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
