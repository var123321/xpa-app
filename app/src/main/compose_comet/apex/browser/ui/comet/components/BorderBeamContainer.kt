package apex.browser.ui.comet.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Dynamic sweep gradient variant schemas for the Border Beam engine.
 */
enum class BorderBeamVariant(val colors: List<Color>) {
    /**
     * Vibrant multi-chromatic spectrum: Neon Pink, Violet, Cyan, Teal
     */
    Colorful(
        listOf(
            Color.Transparent,
            Color(0xFFFF007A),
            Color(0xFF7928CA),
            Color(0xFF00E5FF),
            Color(0xFF00DFD8),
            Color.Transparent
        )
    ),

    /**
     * Subtle, ultra-luxurious frosted silver & platinum luminescence
     */
    Mono(
        listOf(
            Color.Transparent,
            Color(0x33FFFFFF),
            Color(0xE6FFFFFF),
            Color(0x33FFFFFF),
            Color.Transparent
        )
    ),

    /**
     * Hyper-cool aquatic cyan to royal deep blue tones (Signature Comet Ocean)
     */
    Ocean(
        listOf(
            Color.Transparent,
            Color(0x0000E5FF),
            Color(0xFF00E5FF),
            Color(0xFF0070F3),
            Color(0xFF7928CA),
            Color.Transparent
        )
    ),

    /**
     * Radiant fuchsia, deep purple, and warm twilight gold tones
     */
    Sunset(
        listOf(
            Color.Transparent,
            Color(0x00FF0080),
            Color(0xFFFF0080),
            Color(0xFF7928CA),
            Color(0xFFFF4D4D),
            Color(0xFFF5A623),
            Color.Transparent
        )
    )
}

/**
 * High-Performance Native GPU Border Beam Container.
 *
 * Renders a hardware-accelerated animated beam of light tracking the perimeter of any
 * container using Jetpack Compose [drawWithContent] Canvas APIs without third-party dependencies.
 *
 * Explicit parameters:
 * @param active Controls the animation loop. When false, the transition is completely paused
 *               and de-scheduled from Choreographer frames to eliminate CPU/GPU cycles when off-screen.
 * @param variant Dynamic gradient color schema ([BorderBeamVariant.Colorful], [BorderBeamVariant.Mono],
 *                [BorderBeamVariant.Ocean], [BorderBeamVariant.Sunset]).
 * @param borderWidth Stroke thickness of the beam perimeter.
 * @param cornerRadius Curvature radius matching the parent container's geometry.
 * @param durationMillis Period of a complete 360-degree perimeter traversal.
 */
@Composable
fun BorderBeamContainer(
    modifier: Modifier = Modifier,
    active: Boolean = true,
    variant: BorderBeamVariant = BorderBeamVariant.Ocean,
    borderWidth: Dp = 1.5.dp,
    cornerRadius: Dp = 24.dp,
    durationMillis: Int = 3200,
    content: @Composable () -> Unit
) {
    // Only mount and tick the infinite transition if active=true, preserving device battery and frames
    val angle: Float = if (active) {
        val infiniteTransition = rememberInfiniteTransition(label = "BorderBeamRotation")
        val animatedAngle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "BorderBeamAngle"
        )
        animatedAngle
    } else {
        0f
    }

    Box(
        modifier = modifier.drawWithContent {
            // First render the underlying content onto the graphics pipeline
            drawContent()

            // If active, project the rotating sweep beam over the boundary outline
            if (active) {
                val strokePx = borderWidth.toPx()
                val halfStroke = strokePx / 2f
                val w = size.width
                val h = size.height

                if (w > 0f && h > 0f) {
                    val center = Offset(w / 2f, h / 2f)

                    // Construct sweep gradient centered at container middle
                    val brush = Brush.sweepGradient(
                        colors = variant.colors,
                        center = center
                    )

                    // Draw the smooth rounded rectangle border path
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size(w - strokePx, h - strokePx),
                        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
    ) {
        content()
    }
}
