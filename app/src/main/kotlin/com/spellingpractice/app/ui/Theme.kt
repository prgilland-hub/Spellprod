package com.spellingpractice.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.spellingpractice.core.Theme

val Chalk = Color(0xFFFDFDF8)
val StarYellow = Color(0xFFF5C22B)
val Flame = Color(0xFFFF9A4D)
val Correction = Color(0xFFFFB59E)

/** One per child, so each can find their own card. White text is readable on all of them. */
val ChildColors = listOf(
    Color(0xFF2B6CB0), Color(0xFFB83B5E), Color(0xFF6B46A8), Color(0xFFA8500F), Color(0xFF1F7A5C), Color(0xFF4A5568),
)

fun childColor(index: Int): Color = ChildColors[index.mod(ChildColors.size)]

/** The colors of one theme that Material's own color scheme has no place for. */
@Immutable
class Look(
    val rainbow: Boolean,
    val board: Color,
    /** Behind star and flame icons, dark enough for them to stand out. */
    val badge: Color,
    val chalkFaint: Color,
)

private val ClassicLook = Look(false, board = Color(0xFF1F5B4C), badge = Color(0xFF17483C), chalkFaint = Color(0xFFB4CCC3))
private val RainbowLook = Look(true, board = Color(0xFF2F2A66), badge = Color(0xFF2F2A66), chalkFaint = Color(0xFFC3BFEA))

val LocalLook = staticCompositionLocalOf { ClassicLook }

/** Red to violet. */
val RainbowBands = listOf(
    Color(0xFFE5484D), Color(0xFFF2852B), Color(0xFFF7C92F), Color(0xFF45A85A), Color(0xFF2F8FD8), Color(0xFF4E5BD0), Color(0xFF8E4EC6),
)

private fun rainbowHue(position: Float) = position.coerceIn(0f, 1f) * 285f

/** A pale color for a key, from red at 0 to violet at 1. Dark text is readable on all of them. */
fun rainbowKey(position: Float): Color = Color.hsv(rainbowHue(position), 0.24f, 1f)

/** A light, bright color for a letter on the dark board. */
fun rainbowLetter(position: Float): Color = Color.hsl(rainbowHue(position), 1f, 0.78f)

private fun colors(primary: Color, container: Color, onContainer: Color, background: Color, variant: Color, text: Color, softText: Color) =
    lightColorScheme(
        primary = primary,
        onPrimary = Chalk,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = variant,
        onSurfaceVariant = softText,
        surfaceContainerLow = Color.White,
        surfaceContainerHighest = Color.White,
        outline = Color(0xFF75827C),
        error = Color(0xFFA9341C),
    )

private val ClassicColors = colors(
    primary = Color(0xFF1F5B4C),
    container = Color(0xFFD3E6DE),
    onContainer = Color(0xFF0E3329),
    background = Color(0xFFF4F6F1),
    variant = Color(0xFFE3E9E3),
    text = Color(0xFF1C2421),
    softText = Color(0xFF4A5751),
)

private val RainbowColors = colors(
    primary = Color(0xFF6A35B5),
    container = Color(0xFFE6DAF8),
    onContainer = Color(0xFF2B1053),
    background = Color(0xFFEFF6FD),
    variant = Color(0xFFDDE6F1),
    text = Color(0xFF1E1D33),
    softText = Color(0xFF4C4E68),
)

@Composable
fun SpellingTheme(theme: Theme, content: @Composable () -> Unit) {
    val rainbow = theme == Theme.RAINBOW
    CompositionLocalProvider(LocalLook provides if (rainbow) RainbowLook else ClassicLook) {
        MaterialTheme(colorScheme = if (rainbow) RainbowColors else ClassicColors, content = content)
    }
}

/** A stripe of all seven colors along the top edge. */
fun Modifier.rainbowStripe(height: Dp): Modifier = drawWithContent {
    drawContent()
    val band = size.width / RainbowBands.size
    RainbowBands.forEachIndexed { i, color ->
        drawRect(color, Offset(band * i, 0f), Size(band + 1f, height.toPx()))
    }
}

/** A large, soft rainbow rising from the bottom edge, behind the content. */
fun Modifier.rainbowArc(): Modifier = drawBehind {
    val band = minOf(size.width, size.height) * 0.055f
    val center = Offset(size.width / 2, size.height + band)
    RainbowBands.forEachIndexed { i, color ->
        val radius = minOf(size.width * 0.5f, size.height * 0.56f) - band * i
        drawCircle(color.copy(alpha = 0.55f), radius, center, style = Stroke(band + 1f))
    }
}
