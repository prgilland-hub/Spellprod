package com.spellingpractice.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Board = Color(0xFF1F5B4C)
val BoardShade = Color(0xFF17483C)
val Chalk = Color(0xFFFDFDF8)
val ChalkFaint = Color(0xFFB4CCC3)
val StarYellow = Color(0xFFF5C22B)
val Correction = Color(0xFFFFB59E)

/** One per child, so each can find their own card. White text is readable on all of them. */
val ChildColors = listOf(
    Color(0xFF2B6CB0), Color(0xFFB83B5E), Color(0xFF6B46A8), Color(0xFFA8500F), Color(0xFF1F7A5C), Color(0xFF4A5568),
)

fun childColor(index: Int): Color = ChildColors[index.mod(ChildColors.size)]

private val Colors = lightColorScheme(
    primary = Board,
    onPrimary = Chalk,
    primaryContainer = Color(0xFFD3E6DE),
    onPrimaryContainer = Color(0xFF0E3329),
    secondaryContainer = Color(0xFFD3E6DE),
    onSecondaryContainer = Color(0xFF0E3329),
    background = Color(0xFFF4F6F1),
    onBackground = Color(0xFF1C2421),
    surface = Color(0xFFF4F6F1),
    onSurface = Color(0xFF1C2421),
    surfaceVariant = Color(0xFFE3E9E3),
    onSurfaceVariant = Color(0xFF4A5751),
    surfaceContainerLow = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Color(0xFF75827C),
    error = Color(0xFFA9341C),
)

@Composable
fun SpellingTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
