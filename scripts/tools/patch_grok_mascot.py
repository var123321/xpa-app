import os

code = '''package apex.browser.ui.ios.character

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random

enum class BuddyState {
    IDLE, LISTENING, TALKING, HAPPY, EXCITED, SAD, ANGRY, SLEEPY, SURPRISED
}

enum class Viseme {
    REST, A, E, O, M
}

/**
 * High-tech 3D Companion Mascot inspired by Grok and Wobnimo signed-distance 3D lighting.
 * Features realistic spherical studio gradients, specular highlight sheen,
 * expressive OLED cyber-cyan glowing digital eyes, floating levitation, and spring wobble.
 */
@Composable
fun BuddyCharacter(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    state: BuddyState = BuddyState.IDLE,
    speech: String? = null,
    lookAt: Offset? = null,
    glasses: Boolean = false,
    hat: String? = null,
    onClick: (() -> Unit)? = null
) {
    var blink by remember { mutableStateOf(false) }
    var lookX by remember { mutableFloatStateOf(0f) }
    var lookY by remember { mutableFloatStateOf(0f) }
    var viseme by remember { mutableStateOf(Viseme.REST) }

    // Natural eye blink rhythm
    LaunchedEffect(state) {
        if (state == BuddyState.SLEEPY) return@LaunchedEffect
        while (true) {
            delay(2400L + (Random.nextFloat() * 3000L).toLong())
            blink = true
            delay(120)
            blink = false
            if (Random.nextFloat() < 0.2f) {
                delay(140)
                blink = true
                delay(100)
                blink = false
            }
        }
    }

    // Gaze direction tracking
    LaunchedEffect(state, lookAt) {
        if (lookAt != null) {
            lookX = lookAt.x.coerceIn(-1f, 1f)
            lookY = lookAt.y.coerceIn(-1f, 1f)
            return@LaunchedEffect
        }
        if (state == BuddyState.LISTENING) {
            lookX = 0.2f
            lookY = 0.6f
            return@LaunchedEffect
        }
        if (state != BuddyState.IDLE) {
            lookX = 0f
            lookY = 0f
            return@LaunchedEffect
        }
        while (true) {
            delay(1800L + (Random.nextFloat() * 2600L).toLong())
            if (Random.nextFloat() < 0.45f) {
                lookX = 0f
                lookY = 0f
            } else {
                lookX = Random.nextFloat() * 1.4f - 0.7f
                lookY = Random.nextFloat() * 0.8f - 0.4f
            }
        }
    }

    // Lip sync audio wave for talking state
    LaunchedEffect(state, speech) {
        if (state != BuddyState.TALKING || speech.isNullOrEmpty()) {
            viseme = Viseme.REST
            return@LaunchedEffect
        }
        for (ch in speech) {
            val c = ch.lowercaseChar()
            viseme = when {
                c in "ai" -> Viseme.A
                c == 'e' -> Viseme.E
                c in "ou" -> Viseme.O
                c in "mbp" -> Viseme.M
                c.isLetterOrDigit() -> if (Random.nextBoolean()) Viseme.E else Viseme.A
                else -> Viseme.REST
            }
            delay(65)
        }
        viseme = Viseme.REST
    }

    // Floating levitation bobbing
    val infiniteTransition = rememberInfiniteTransition(label = "grok_motion")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "levitate"
    )
    val eyeGlowPulse by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eyeGlow"
    )

    // Interactive Wobble Spring on tap / state change
    val wobbleAnim = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == BuddyState.EXCITED || state == BuddyState.HAPPY) {
            wobbleAnim.snapTo(8f)
            wobbleAnim.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 300f))
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickableModifier = if (onClick != null) {
        modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else modifier

    Box(modifier = clickableModifier.size(size)) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val scaleFactor = size.toPx() / 100f
            scale(scaleFactor, Offset.Zero) {
                val centerOffset = Offset(50f, 50f + floatOffset)

                // 1. Soft Ambient Drop Shadow underneath floating sphere
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x55000000), Color(0x18000000), Color.Transparent),
                        center = Offset(50f, 92f),
                        radius = 24f
                    ),
                    topLeft = Offset(26f, 85f),
                    size = Size(48f, 14f)
                )

                // 2. 3D Spherical Body (Obsidian / Dark Graphite with studio lighting)
                val bodyRadius = 38f
                val bodyCenter = centerOffset
                val lightSource = Offset(bodyCenter.x - 12f, bodyCenter.y - 12f)

                // Base 3D Sphere Radial Gradient
                val sphereBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF383842), // Specular light highlight
                        Color(0xFF222228), // Midtone graphite
                        Color(0xFF141418), // Deep obsidian
                        Color(0xFF0C0C0E)  // Rim shadow
                    ),
                    center = lightSource,
                    radius = bodyRadius * 1.25f
                )

                rotate(wobbleAnim.value, pivot = bodyCenter) {
                    drawCircle(
                        brush = sphereBrush,
                        radius = bodyRadius,
                        center = bodyCenter
                    )

                    // Subtle metallic outer rim stroke
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0x44FFFFFF), Color(0x11000000), Color(0x2200E5FF)),
                            start = Offset(bodyCenter.x - bodyRadius, bodyCenter.y - bodyRadius),
                            end = Offset(bodyCenter.x + bodyRadius, bodyCenter.y + bodyRadius)
                        ),
                        radius = bodyRadius - 0.5f,
                        center = bodyCenter,
                        style = Stroke(width = 1.2f)
                    )

                    // 3. Specular Gloss Sheen (top-left reflection highlight)
                    drawOval(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.05f), Color.Transparent),
                            start = Offset(bodyCenter.x - 22f, bodyCenter.y - 24f),
                            end = Offset(bodyCenter.x - 2f, bodyCenter.y - 6f)
                        ),
                        topLeft = Offset(bodyCenter.x - 24f, bodyCenter.y - 28f),
                        size = Size(26f, 15f)
                    )

                    // 4. Expressive OLED Cyber-Cyan Digital Eyes (Grok Style)
                    val eyeColor = Color(0xFF00E5FF)
                    val glowColor = Color(0xFF00E5FF).copy(alpha = 0.35f * eyeGlowPulse)

                    val eyeY = bodyCenter.y - 2f + lookY * 4f
                    val eyeSpacing = 13f
                    val eyeLx = bodyCenter.x - eyeSpacing + lookX * 5f
                    val eyeRx = bodyCenter.x + eyeSpacing + lookX * 5f

                    when {
                        blink || state == BuddyState.SLEEPY -> {
                            // Blinking / Relaxed Horizontal Digital Slit
                            val slitWidth = if (state == BuddyState.SLEEPY) 12f else 10f
                            val slitHeight = 2.4f
                            drawLine(
                                color = eyeColor,
                                start = Offset(eyeLx - slitWidth / 2f, eyeY),
                                end = Offset(eyeLx + slitWidth / 2f, eyeY),
                                strokeWidth = slitHeight,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = eyeColor,
                                start = Offset(eyeRx - slitWidth / 2f, eyeY),
                                end = Offset(eyeRx + slitWidth / 2f, eyeY),
                                strokeWidth = slitHeight,
                                cap = StrokeCap.Round
                            )
                        }
                        state == BuddyState.HAPPY || state == BuddyState.EXCITED -> {
                            // Upward Curved Joyful Arcs (^ ^)
                            val arcPathL = Path().apply {
                                moveTo(eyeLx - 7f, eyeY + 3f)
                                quadraticTo(eyeLx, eyeY - 6f, eyeLx + 7f, eyeY + 3f)
                            }
                            val arcPathR = Path().apply {
                                moveTo(eyeRx - 7f, eyeY + 3f)
                                quadraticTo(eyeRx, eyeY - 6f, eyeRx + 7f, eyeY + 3f)
                            }
                            drawPath(arcPathL, eyeColor, style = Stroke(width = 3.6f, cap = StrokeCap.Round))
                            drawPath(arcPathR, eyeColor, style = Stroke(width = 3.6f, cap = StrokeCap.Round))
                        }
                        state == BuddyState.SURPRISED -> {
                            // Wide Digital Rings (O O)
                            drawCircle(color = glowColor, radius = 9f, center = Offset(eyeLx, eyeY))
                            drawCircle(color = eyeColor, radius = 7f, center = Offset(eyeLx, eyeY), style = Stroke(width = 2.8f))
                            drawCircle(color = glowColor, radius = 9f, center = Offset(eyeRx, eyeY))
                            drawCircle(color = eyeColor, radius = 7f, center = Offset(eyeRx, eyeY), style = Stroke(width = 2.8f))
                        }
                        state == BuddyState.ANGRY -> {
                            // Sharp Angled Visor Eyes (\ /)
                            drawLine(color = eyeColor, start = Offset(eyeLx - 6f, eyeY - 3f), end = Offset(eyeLx + 6f, eyeY + 2f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                            drawLine(color = eyeColor, start = Offset(eyeRx - 6f, eyeY + 2f), end = Offset(eyeRx + 6f, eyeY - 3f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                        }
                        else -> {
                            // Standard Grok Capsule Eyes (Smooth Vertical Ovals with subtle outer glow)
                            val eyeW = 9.5f
                            val eyeH = 15f
                            val corner = 4.75f

                            // Left Eye Glow & Pupil
                            drawRoundRect(
                                color = glowColor,
                                topLeft = Offset(eyeLx - (eyeW + 4f) / 2f, eyeY - (eyeH + 4f) / 2f),
                                size = Size(eyeW + 4f, eyeH + 4f),
                                cornerRadius = CornerRadius(corner + 2f, corner + 2f)
                            )
                            drawRoundRect(
                                color = eyeColor,
                                topLeft = Offset(eyeLx - eyeW / 2f, eyeY - eyeH / 2f),
                                size = Size(eyeW, eyeH),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                            // Crisp white inner core highlight
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(eyeLx - 2f, eyeY - 4f),
                                size = Size(4f, 7f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )

                            // Right Eye Glow & Pupil
                            drawRoundRect(
                                color = glowColor,
                                topLeft = Offset(eyeRx - (eyeW + 4f) / 2f, eyeY - (eyeH + 4f) / 2f),
                                size = Size(eyeW + 4f, eyeH + 4f),
                                cornerRadius = CornerRadius(corner + 2f, corner + 2f)
                            )
                            drawRoundRect(
                                color = eyeColor,
                                topLeft = Offset(eyeRx - eyeW / 2f, eyeY - eyeH / 2f),
                                size = Size(eyeW, eyeH),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(eyeRx - 2f, eyeY - 4f),
                                size = Size(4f, 7f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }

                    // 5. Talking Audio Wave indicator (when speaking)
                    if (state == BuddyState.TALKING) {
                        val mouthY = bodyCenter.y + 16f
                        val waveWidth = when (viseme) {
                            Viseme.O -> 8f
                            Viseme.A -> 12f
                            Viseme.E -> 14f
                            else -> 6f
                        }
                        val waveHeight = when (viseme) {
                            Viseme.O -> 6f
                            Viseme.A -> 5f
                            Viseme.E -> 2.5f
                            else -> 2f
                        }
                        drawRoundRect(
                            color = eyeColor,
                            topLeft = Offset(bodyCenter.x - waveWidth / 2f, mouthY - waveHeight / 2f),
                            size = Size(waveWidth, waveHeight),
                            cornerRadius = CornerRadius(waveHeight / 2f, waveHeight / 2f)
                        )
                    }

                    // 6. Sleek Minimal Crown Antenna bead
                    drawCircle(
                        color = Color(0xFF2E2E36),
                        radius = 3.5f,
                        center = Offset(bodyCenter.x, bodyCenter.y - bodyRadius - 3.5f)
                    )
                    drawCircle(
                        color = Color(0xFF00E5FF),
                        radius = 1.8f,
                        center = Offset(bodyCenter.x, bodyCenter.y - bodyRadius - 3.5f)
                    )
                    drawLine(
                        color = Color(0xFF444450),
                        start = Offset(bodyCenter.x, bodyCenter.y - bodyRadius),
                        end = Offset(bodyCenter.x, bodyCenter.y - bodyRadius - 3.5f),
                        strokeWidth = 1.5f
                    )
                }
            }
        }
    }
}
'''

with open('app/src/main/java/apex/browser/ui/ios/character/BuddyCharacter.kt', 'w', encoding='utf-8') as f:
    f.write(code)

print('Wrote Grok/Wobnimo 3D BuddyCharacter.kt successfully!')
