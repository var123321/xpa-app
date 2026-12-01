content = '''package apex.browser.ui.ios.character

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class BuddyState {
    IDLE, LISTENING, TALKING, HAPPY, EXCITED, SAD, ANGRY, SLEEPY, SURPRISED
}

enum class Viseme {
    REST, A, E, O, M
}

/**
 * Adorable Kawaii 3D Mochi Companion Mascot:
 * - Charming marshmallow/mochi body with velvety 3D studio lighting
 * - Bouncy animal ears with soft pastel pink inner blush
 * - Big, expressive anime sparkle eyes with double catchlights
 * - Rosy coral blush cheeks and sweet responsive smiling mouth
 * - Natural lifelike breathing, levitation bobbing, and spring wobble on tap
 * - Smooth iOS speech bubble tooltip
 */
@Composable
fun BuddyCharacter(
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    isDark: Boolean = true,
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
    val scope = rememberCoroutineScope()

    // Natural eye blink rhythm
    LaunchedEffect(state) {
        if (state == BuddyState.SLEEPY) return@LaunchedEffect
        while (true) {
            delay(2800L + (Random.nextFloat() * 2500L).toLong())
            blink = true
            delay(120)
            blink = false
            if (Random.nextFloat() < 0.25f) {
                delay(100)
                blink = true
                delay(90)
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
        if (state != BuddyState.IDLE) {
            lookX = 0f
            lookY = 0f
            return@LaunchedEffect
        }
        while (true) {
            delay(2400L + (Random.nextFloat() * 2200L).toLong())
            if (Random.nextFloat() < 0.5f) {
                lookX = 0f
                lookY = 0f
            } else {
                lookX = Random.nextFloat() * 0.8f - 0.4f
                lookY = Random.nextFloat() * 0.5f - 0.25f
            }
        }
    }

    // Lip sync for speech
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
            delay(70)
        }
        viseme = Viseme.REST
    }

    // Gentle floating levitation
    val infiniteTransition = rememberInfiniteTransition(label = "buddy_motion")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )

    // Gentle breathing scale
    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.015f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    // Ear wiggle animation on tap
    val earWiggle = remember { Animatable(0f) }

    // Tap squash & stretch jelly physics
    val squishX = remember { Animatable(1f) }
    val squishY = remember { Animatable(1f) }
    val wobbleRotation = remember { Animatable(0f) }

    fun triggerWobble() {
        scope.launch {
            launch {
                squishX.animateTo(1.22f, tween(70, easing = FastOutSlowInEasing))
                squishX.animateTo(1f, spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                squishY.animateTo(0.80f, tween(70, easing = FastOutSlowInEasing))
                squishY.animateTo(1f, spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                wobbleRotation.snapTo(if (Random.nextBoolean()) 8f else -8f)
                wobbleRotation.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                earWiggle.snapTo(12f)
                earWiggle.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }

    LaunchedEffect(state) {
        if (state == BuddyState.EXCITED || state == BuddyState.HAPPY) {
            triggerWobble()
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickableModifier = modifier.clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {
            triggerWobble()
            onClick?.invoke()
        }
    )

    Box(
        modifier = clickableModifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val scaleFactor = size.toPx() / 100f
            scale(scaleFactor, Offset.Zero) {
                val centerOffset = Offset(50f, 52f + floatOffset)

                // ── 1. Soft Ambient Shadow Underneath ──
                val shadowWidth = 46f * (1f - floatOffset * 0.04f)
                val shadowAlpha = if (isDark) 0.32f else 0.18f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = shadowAlpha),
                            Color.Black.copy(alpha = shadowAlpha * 0.30f),
                            Color.Transparent
                        ),
                        center = Offset(50f, 90f),
                        radius = shadowWidth / 2f
                    ),
                    topLeft = Offset(50f - shadowWidth / 2f, 83f),
                    size = Size(shadowWidth, 13f)
                )

                val bodyCenter = centerOffset
                val bodyRadius = 35f * breatheScale

                scale(scaleX = squishX.value, scaleY = squishY.value, pivot = bodyCenter) {
                    rotate(wobbleRotation.value, pivot = bodyCenter) {

                        // ── 2. Bouncy Animal Ears ──
                        val earBaseY = bodyCenter.y - 24f
                        val earWiggleVal = earWiggle.value

                        // Left Ear
                        val leftEarCenter = Offset(bodyCenter.x - 17f - earWiggleVal * 0.4f, earBaseY)
                        rotate(-15f + earWiggleVal, pivot = leftEarCenter) {
                            // Outer ear
                            drawRoundRect(
                                color = if (isDark) Color(0xFF6C5CE7) else Color(0xFFFFD5C2),
                                topLeft = Offset(leftEarCenter.x - 7f, leftEarCenter.y - 14f),
                                size = Size(14f, 22f),
                                cornerRadius = CornerRadius(7f, 7f)
                            )
                            // Inner ear pink blush
                            drawRoundRect(
                                color = Color(0xFFFFB5C5),
                                topLeft = Offset(leftEarCenter.x - 4f, leftEarCenter.y - 11f),
                                size = Size(8f, 15f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }

                        // Right Ear
                        val rightEarCenter = Offset(bodyCenter.x + 17f + earWiggleVal * 0.4f, earBaseY)
                        rotate(15f - earWiggleVal, pivot = rightEarCenter) {
                            // Outer ear
                            drawRoundRect(
                                color = if (isDark) Color(0xFF6C5CE7) else Color(0xFFFFD5C2),
                                topLeft = Offset(rightEarCenter.x - 7f, rightEarCenter.y - 14f),
                                size = Size(14f, 22f),
                                cornerRadius = CornerRadius(7f, 7f)
                            )
                            // Inner ear pink blush
                            drawRoundRect(
                                color = Color(0xFFFFB5C5),
                                topLeft = Offset(rightEarCenter.x - 4f, rightEarCenter.y - 11f),
                                size = Size(8f, 15f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }

                        // ── 3. Velvety 3D Mochi Body ──
                        val lightSource = Offset(bodyCenter.x - 10f, bodyCenter.y - 11f)
                        val sphereColors = if (isDark) {
                            listOf(
                                Color(0xFFA29BFE), // Soft lavender highlight
                                Color(0xFF8C7AE6), // Rich lilac midtone
                                Color(0xFF6C5CE7), // Vibrant royal purple
                                Color(0xFF4834D4)  // Ambient shadow rim
                            )
                        } else {
                            listOf(
                                Color(0xFFFFFFFF), // Pure cream highlight
                                Color(0xFFFFF0EB), // Soft marshmallow peach
                                Color(0xFFFFD8C4), // Warm peachy contour
                                Color(0xFFFFBFA8)  // Soft ambient rim
                            )
                        }

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = sphereColors,
                                center = lightSource,
                                radius = bodyRadius * 1.25f
                            ),
                            radius = bodyRadius,
                            center = bodyCenter
                        )

                        // ── 4. Soft Specular Gloss Sheen ──
                        drawOval(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.50f else 0.80f),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent
                                ),
                                start = Offset(bodyCenter.x - 20f, bodyCenter.y - 22f),
                                end = Offset(bodyCenter.x - 3f, bodyCenter.y - 5f)
                            ),
                            topLeft = Offset(bodyCenter.x - 22f, bodyCenter.y - 25f),
                            size = Size(24f, 14f)
                        )

                        // ── 5. Adorable Rosy Blush Cheeks ──
                        val blushAlpha = if (state == BuddyState.HAPPY || state == BuddyState.EXCITED) 0.65f else 0.40f
                        val blushColor = Color(0xFFFB7185).copy(alpha = blushAlpha)
                        val blushY = bodyCenter.y + 6f
                        // Left cheek
                        drawOval(
                            color = blushColor,
                            topLeft = Offset(bodyCenter.x - 24f, blushY - 3f),
                            size = Size(10f, 6f)
                        )
                        // Right cheek
                        drawOval(
                            color = blushColor,
                            topLeft = Offset(bodyCenter.x + 14f, blushY - 3f),
                            size = Size(10f, 6f)
                        )

                        // ── 6. Big Sparkling Kawaii Anime Eyes ──
                        val eyeY = bodyCenter.y - 1f + lookY * 4.5f
                        val eyeSpacing = 12.5f
                        val eyeLx = bodyCenter.x - eyeSpacing + lookX * 4f
                        val eyeRx = bodyCenter.x + eyeSpacing + lookX * 4f

                        val pupilColor = if (isDark) Color(0xFF0F172A) else Color(0xFF1E1B4B)

                        when {
                            blink -> {
                                // Blinking soft closed slit (⌒ ⌒)
                                val slitW = 9f
                                drawLine(
                                    color = pupilColor,
                                    start = Offset(eyeLx - slitW / 2f, eyeY),
                                    end = Offset(eyeLx + slitW / 2f, eyeY),
                                    strokeWidth = 2.8f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = pupilColor,
                                    start = Offset(eyeRx - slitW / 2f, eyeY),
                                    end = Offset(eyeRx + slitW / 2f, eyeY),
                                    strokeWidth = 2.8f,
                                    cap = StrokeCap.Round
                                )
                            }
                            state == BuddyState.HAPPY || state == BuddyState.EXCITED -> {
                                // Joyful happy anime arcs (^ ^)
                                val arcL = Path().apply {
                                    moveTo(eyeLx - 6f, eyeY + 2f)
                                    quadraticTo(eyeLx, eyeY - 6f, eyeLx + 6f, eyeY + 2f)
                                }
                                val arcR = Path().apply {
                                    moveTo(eyeRx - 6f, eyeY + 2f)
                                    quadraticTo(eyeRx, eyeY - 6f, eyeRx + 6f, eyeY + 2f)
                                }
                                drawPath(arcL, color = pupilColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                                drawPath(arcR, color = pupilColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                            }
                            state == BuddyState.SLEEPY -> {
                                // Sleepy peaceful downward curves (- -)
                                val arcL = Path().apply {
                                    moveTo(eyeLx - 6f, eyeY - 1f)
                                    quadraticTo(eyeLx, eyeY + 4f, eyeLx + 6f, eyeY - 1f)
                                }
                                val arcR = Path().apply {
                                    moveTo(eyeRx - 6f, eyeY - 1f)
                                    quadraticTo(eyeRx, eyeY + 4f, eyeRx + 6f, eyeY - 1f)
                                }
                                drawPath(arcL, color = pupilColor, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                                drawPath(arcR, color = pupilColor, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                            }
                            else -> {
                                // Big glossy anime pupils with double catchlights!
                                val eyeRadius = 6.8f

                                // Left eye pupil
                                drawCircle(color = pupilColor, radius = eyeRadius, center = Offset(eyeLx, eyeY))
                                // Left eye large catchlight (top-left sparkle)
                                drawCircle(color = Color.White, radius = 2.6f, center = Offset(eyeLx - 2.0f, eyeY - 2.2f))
                                // Left eye small secondary catchlight (bottom-right sparkle)
                                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 1.3f, center = Offset(eyeLx + 2.2f, eyeY + 2.0f))

                                // Right eye pupil
                                drawCircle(color = pupilColor, radius = eyeRadius, center = Offset(eyeRx, eyeY))
                                // Right eye large catchlight
                                drawCircle(color = Color.White, radius = 2.6f, center = Offset(eyeRx - 2.0f, eyeY - 2.2f))
                                // Right eye small secondary catchlight
                                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 1.3f, center = Offset(eyeRx + 2.2f, eyeY + 2.0f))
                            }
                        }

                        // ── 7. Sweet Smiling Mouth ──
                        val mouthY = bodyCenter.y + 7f
                        when {
                            state == BuddyState.TALKING -> {
                                // Talking animated mouth with cute pink tongue
                                val mouthW = when (viseme) {
                                    Viseme.O -> 7f
                                    Viseme.A -> 10f
                                    Viseme.E -> 12f
                                    else -> 5f
                                }
                                val mouthH = when (viseme) {
                                    Viseme.O -> 8f
                                    Viseme.A -> 7f
                                    Viseme.E -> 4f
                                    else -> 3f
                                }
                                // Mouth cavity
                                drawOval(
                                    color = pupilColor,
                                    topLeft = Offset(bodyCenter.x - mouthW / 2f, mouthY - mouthH / 2f),
                                    size = Size(mouthW, mouthH)
                                )
                                // Tongue
                                drawOval(
                                    color = Color(0xFFFF7675),
                                    topLeft = Offset(bodyCenter.x - (mouthW * 0.6f) / 2f, mouthY),
                                    size = Size(mouthW * 0.6f, mouthH * 0.5f)
                                )
                            }
                            state == BuddyState.HAPPY || state == BuddyState.EXCITED -> {
                                // Big joyful smile (D)
                                val smilePath = Path().apply {
                                    moveTo(bodyCenter.x - 5.5f, mouthY - 1f)
                                    quadraticTo(bodyCenter.x, mouthY + 5.5f, bodyCenter.x + 5.5f, mouthY - 1f)
                                    close()
                                }
                                drawPath(smilePath, color = pupilColor)
                                // Tongue
                                drawOval(
                                    color = Color(0xFFFF7675),
                                    topLeft = Offset(bodyCenter.x - 2.8f, mouthY + 1.2f),
                                    size = Size(5.6f, 3.2f)
                                )
                            }
                            else -> {
                                // Sweet cute smile curve (◡)
                                val smilePath = Path().apply {
                                    moveTo(bodyCenter.x - 4f, mouthY)
                                    quadraticTo(bodyCenter.x, mouthY + 3.2f, bodyCenter.x + 4f, mouthY)
                                }
                                drawPath(
                                    smilePath,
                                    color = pupilColor,
                                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── 8. Speech Bubble Tooltip ──
        if (!speech.isNullOrEmpty() && state == BuddyState.TALKING) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-36).dp)
                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) Color(0xFF1E1E2E) else Color.White)
                    .border(
                        0.5.dp,
                        if (isDark) Color(0xFF3B3B54) else Color(0xFFE2E8F0),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = speech,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) Color.White else Color(0xFF1E293B),
                    maxLines = 1
                )
            }
        }
    }
}
'''

with open('app/src/main/java/apex/browser/ui/ios/character/BuddyCharacter.kt', 'w', encoding='utf-8') as f:
    f.write(content)

print("Successfully generated adorable BuddyCharacter.kt! Length:", len(content))
'''
with open('scripts/tools/build_buddy.py', 'w', encoding='utf-8') as f:
    f.write(content)
