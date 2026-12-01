package apex.browser.ui.ios.character

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class BuddyState {
    IDLE, LISTENING, TALKING, HAPPY, EXCITED, SAD, ANGRY, SLEEPY, SURPRISED
}

enum class Viseme {
    REST, A, E, O, M
}

/*
 * Flat one-colour mascot: a single solid silhouette (soft blob + two blunt tufts) on nothing,
 * and two big teardrop eyes. No gradients, no blush, no whiskers, no highlights — the whole
 * creature is one shape and three flat colours (body, eye, pupil), so it still reads as a mark
 * at 40-70 dp, where a shaded character turns to mush.
 *
 * Everything is drawn in a fixed 100 x 100 unit space and scaled to `size`, so the coordinates
 * below are those units.
 */
private const val UNIT = 100f

/** How much of its layout box the art fills (the silhouette spans ~93 units of 100). */
private const val ART_SCALE = 1.08f

private val BodyColor = Color(0xFF7B5CFA)  // the single flat body colour — the mascot's "ink"
private val EyeColor = Color(0xFFF2EDE3)   // warm paper, reused for the eye teardrops
private val PupilColor = Color(0xFF141118) // near-black ink

private val EarLeft = floatArrayOf(
    33.5f, 42f,
    27.8f, 33.5f, 23f, 17f, 25.8f, 10f,
    26.9f, 6.6f, 29.7f, 7f, 32f, 11.6f,
    36f, 19.6f, 41.2f, 31.8f, 44.5f, 41f
)

private val EarRight = floatArrayOf(
    66.5f, 42f,
    72.2f, 33.5f, 77f, 15.5f, 74f, 8.2f,
    72.8f, 4.8f, 70f, 5.4f, 67.8f, 10.2f,
    64f, 18.4f, 58.8f, 31.8f, 55.5f, 41f
)

private val Body = floatArrayOf(
    50f, 23.5f,
    59.5f, 23.5f, 68.5f, 26.5f, 74.5f, 33.5f,
    81f, 41f, 84f, 50.5f, 84f, 60.5f,
    84f, 72f, 79f, 81.5f, 70f, 86.5f,
    64f, 89.8f, 56f, 91f, 50f, 91f,
    44f, 91f, 36f, 89.8f, 30f, 86.5f,
    21f, 81.5f, 16f, 72f, 16f, 60.5f,
    16f, 50.5f, 19f, 41f, 25.5f, 33.5f,
    31.5f, 26.5f, 40.5f, 23.5f, 50f, 23.5f
)

/** Builds a closed cubic-bezier path: moveTo(x0,y0) then one cubicTo per six following numbers. */
private fun curvePath(points: FloatArray): Path = Path().apply {
    moveTo(points[0], points[1])
    var i = 2
    while (i + 5 < points.size) {
        cubicTo(points[i], points[i + 1], points[i + 2], points[i + 3], points[i + 4], points[i + 5])
        i += 6
    }
    close()
}

/**
 * A teardrop eye: a wide rounded crown tapering to a soft point at the bottom — the mascot's
 * signature feature, and the reason it stays friendly without eyebrows or a permanent mouth.
 */
private fun eyeDrop(cx: Float, cy: Float, rx: Float, ry: Float): Path {
    val bottom = cy + ry
    val top = cy - ry
    return Path().apply {
        moveTo(cx, bottom)
        cubicTo(
            cx - rx * 0.92f, bottom - ry * 0.42f,
            cx - rx * 1.06f, cy - ry * 0.35f,
            cx - rx * 0.80f, top + ry * 0.18f
        )
        cubicTo(
            cx - rx * 0.46f, top - ry * 0.05f,
            cx + rx * 0.46f, top - ry * 0.05f,
            cx + rx * 0.80f, top + ry * 0.18f
        )
        cubicTo(
            cx + rx * 1.06f, cy - ry * 0.35f,
            cx + rx * 0.92f, bottom - ry * 0.42f,
            cx, bottom
        )
        close()
    }
}

/** A lid arc across one eye. A negative [lift] bends it up (^), a positive one down. */
private fun lidArc(cx: Float, cy: Float, halfWidth: Float, lift: Float): Path = Path().apply {
    moveTo(cx - halfWidth, cy)
    quadraticTo(cx, cy + lift, cx + halfWidth, cy)
}

/** Both lids at once — blinking, beaming and dozing all share this. */
private fun DrawScope.drawClosedEyes(
    leftX: Float,
    rightX: Float,
    y: Float,
    halfWidth: Float,
    lift: Float,
    width: Float
) {
    for (eyeX in floatArrayOf(leftX, rightX)) {
        drawPath(
            lidArc(eyeX, y, halfWidth, lift),
            PupilColor,
            style = Stroke(width = width, cap = StrokeCap.Round)
        )
    }
}

/**
 * Paints the whole creature. Kept out of the composable so the drawing reads as one piece and
 * the state → expression mapping stays obvious.
 */
private fun DrawScope.drawCreature(
    state: BuddyState,
    viseme: Viseme,
    blink: Boolean,
    lookX: Float,
    lookY: Float,
    earWiggle: Float,
    earLeft: Path,
    earRight: Path,
    body: Path
) {
    // ── Silhouette: two blunt tufts behind one soft blob ──
    // The tufts pivot at their base, which sits inside the blob, so a wiggle never breaks the
    // single continuous silhouette.
    rotate(earWiggle, pivot = Offset(36f, 41f)) { drawPath(earLeft, BodyColor) }
    rotate(-earWiggle, pivot = Offset(64f, 41f)) { drawPath(earRight, BodyColor) }
    drawPath(body, BodyColor)

    // ── Eyes ──
    val eyeY = 58.8f + lookY * 1.3f
    val eyeLeftX = 38.6f + lookX * 1.6f
    val eyeRightX = 61.4f + lookX * 1.6f
    val big = state == BuddyState.SURPRISED || state == BuddyState.EXCITED
    val eyeRx = if (big) 9.4f else 8.7f
    val eyeRy = if (big) 11.4f else 10.6f
    val pupilShift = if (state == BuddyState.SAD) 1.6f else 0f

    when {
        blink -> drawClosedEyes(eyeLeftX, eyeRightX, eyeY + 0.6f, 6.4f, 4.6f, 3.4f)

        state == BuddyState.HAPPY || state == BuddyState.EXCITED ->
            drawClosedEyes(eyeLeftX, eyeRightX, eyeY + 3f, 6.6f, -9f, 3.8f)

        state == BuddyState.SLEEPY ->
            drawClosedEyes(eyeLeftX, eyeRightX, eyeY - 1f, 6.2f, 5.6f, 3.2f)

        else -> for (eyeX in floatArrayOf(eyeLeftX, eyeRightX)) {
            drawPath(eyeDrop(eyeX, eyeY, eyeRx, eyeRy), EyeColor)
            drawOval(
                color = PupilColor,
                topLeft = Offset(
                    eyeX - eyeRx * 0.62f,
                    eyeY - 1.2f + pupilShift - eyeRy * 0.70f
                ),
                size = Size(eyeRx * 1.24f, eyeRy * 1.40f)
            )
        }
    }

    // ── Mouth: only when it has something to say ──
    when (state) {
        BuddyState.TALKING -> {
            val mouthRx = when (viseme) {
                Viseme.O -> 3.9f
                Viseme.A -> 3.4f
                Viseme.E -> 3.6f
                Viseme.M -> 2.6f
                Viseme.REST -> 2.2f
            }
            val mouthRy = when (viseme) {
                Viseme.O -> 5.2f
                Viseme.A -> 4.4f
                Viseme.E -> 2.6f
                Viseme.M -> 1.8f
                Viseme.REST -> 1.4f
            }
            drawOval(
                color = PupilColor,
                topLeft = Offset(50f - mouthRx, 74.5f - mouthRy),
                size = Size(mouthRx * 2f, mouthRy * 2f)
            )
        }

        BuddyState.HAPPY, BuddyState.EXCITED -> drawPath(
            Path().apply {
                moveTo(45.6f, 72.6f)
                quadraticTo(50f, 78.4f, 54.4f, 72.6f)
            },
            PupilColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )

        BuddyState.SAD -> drawPath(
            Path().apply {
                moveTo(46.6f, 76.4f)
                quadraticTo(50f, 72.6f, 53.4f, 76.4f)
            },
            PupilColor,
            style = Stroke(width = 2.8f, cap = StrokeCap.Round)
        )

        BuddyState.ANGRY -> drawPath(
            Path().apply {
                moveTo(46.6f, 74.8f)
                lineTo(53.4f, 74.8f)
            },
            PupilColor,
            style = Stroke(width = 2.8f, cap = StrokeCap.Round)
        )

        else -> Unit
    }
}

/**
 * The mascot. One silhouette, two eyes, and a mouth only while it actually speaks or beams.
 * Everything that is not identity is gone on purpose.
 */
@Composable
fun BuddyCharacter(
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    state: BuddyState = BuddyState.IDLE,
    speech: String? = null,
    lookAt: Offset? = null,
    onClick: (() -> Unit)? = null
) {
    var blink by remember { mutableStateOf(false) }
    var lookX by remember { mutableFloatStateOf(0f) }
    var lookY by remember { mutableFloatStateOf(0f) }
    var viseme by remember { mutableStateOf(Viseme.REST) }
    val scope = rememberCoroutineScope()

    // Natural blink rhythm — one blink, occasionally a quick double blink.
    LaunchedEffect(state) {
        if (state == BuddyState.SLEEPY || state == BuddyState.HAPPY || state == BuddyState.EXCITED) {
            return@LaunchedEffect
        }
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

    // Gaze: follow an explicit lookAt when given, otherwise drift around now and then.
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

    // Lip sync for speech.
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

    // Gentle levitation — the only motion that never stops.
    val infiniteTransition = rememberInfiniteTransition(label = "buddy_motion")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )

    // Tap squash & stretch jelly physics.
    val squishX = remember { Animatable(1f) }
    val squishY = remember { Animatable(1f) }
    val wobbleRotation = remember { Animatable(0f) }
    val earWiggle = remember { Animatable(0f) }

    fun triggerWobble() {
        scope.launch {
            launch {
                squishX.animateTo(1.16f, tween(70, easing = FastOutSlowInEasing))
                squishX.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                squishY.animateTo(0.86f, tween(70, easing = FastOutSlowInEasing))
                squishY.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                wobbleRotation.snapTo(if (Random.nextBoolean()) 6f else -6f)
                wobbleRotation.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                earWiggle.snapTo(9f)
                earWiggle.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
            }
        }
    }

    LaunchedEffect(state) {
        if (state == BuddyState.EXCITED || state == BuddyState.HAPPY) triggerWobble()
    }

    val bodyPath = remember { curvePath(Body) }
    val earLeftPath = remember { curvePath(EarLeft) }
    val earRightPath = remember { curvePath(EarRight) }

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
            // The art spans ~93 of the 100 units, so scale it up and re-centre it rather than
            // growing the layout box: the mascot reads bigger without moving anything around it.
            val box = this.size.minDimension
            val unit = box / UNIT * ART_SCALE
            val margin = (box - box * ART_SCALE) / 2f
            translate(left = margin, top = margin) {
                scale(unit, pivot = Offset.Zero) {
                    translate(top = floatOffset) {
                        // Squash around the base so the creature feels anchored, not free-floating.
                        scale(
                            scaleX = squishX.value,
                            scaleY = squishY.value,
                            pivot = Offset(50f, 88f)
                        ) {
                            rotate(wobbleRotation.value, pivot = Offset(50f, 88f)) {
                                drawCreature(
                                    state = state,
                                    viseme = viseme,
                                    blink = blink,
                                    lookX = lookX,
                                    lookY = lookY,
                                    earWiggle = earWiggle.value,
                                    earLeft = earLeftPath,
                                    earRight = earRightPath,
                                    body = bodyPath
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
