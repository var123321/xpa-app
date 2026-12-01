package apex.browser.ui.ios.gesture

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import apex.browser.ui.BlurSupport
import apex.browser.ui.ios.tokens.ApexTokens
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import apex.browser.R

enum class SwipeSide { LEFT, RIGHT }

data class DragState(
    val side: SwipeSide,
    val dx: Float,
    val y: Float
)

@Composable
fun EdgeSwipeOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    canBack: Boolean = true,
    canFwd: Boolean = true,
    hazeState: HazeState? = null,
    onBack: () -> Unit,
    onFwd: () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val edgePx = with(density) { 24.dp.toPx() }
    val triggerPx = with(density) { 90.dp.toPx() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    var dragState by remember { mutableStateOf<DragState?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(enabled, canBack, canFwd, isRtl) {
                if (!enabled) return@pointerInput

                awaitEachGesture {
                    val down = awaitFirstDown(pass = PointerEventPass.Initial)
                    val x = down.position.x
                    val y = down.position.y

                    val side = when {
                        x <= edgePx -> SwipeSide.LEFT
                        x >= screenWidthPx - edgePx -> SwipeSide.RIGHT
                        else -> null
                    } ?: return@awaitEachGesture

                    val goesBack = if (isRtl) side == SwipeSide.RIGHT else side == SwipeSide.LEFT
                    if (goesBack && !canBack) return@awaitEachGesture
                    if (!goesBack && !canFwd) return@awaitEachGesture

                    var locked = false
                    val startX = x
                    val startY = y

                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break

                        if (change.pressed) {
                            val currX = change.position.x
                            val currY = change.position.y
                            val rawDx = currX - startX
                            val dy = currY - startY

                            if (!locked) {
                                if (abs(dy) > 14f && abs(dy) > abs(rawDx)) {
                                    // Vertical scroll, cancel edge swipe
                                    dragState = null
                                    break
                                }
                                if (abs(rawDx) < 8f) continue
                                locked = true
                            }

                            change.consume()
                            val inward = if (side == SwipeSide.LEFT) max(0f, rawDx) else max(0f, -rawDx)
                            dragState = DragState(side = side, dx = inward, y = currY)
                        } else {
                            // Pointer up
                            val current = dragState
                            if (current != null && current.dx >= triggerPx) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                val finalGoesBack = if (isRtl) current.side == SwipeSide.RIGHT else current.side == SwipeSide.LEFT
                                if (finalGoesBack) onBack() else onFwd()
                            }
                            dragState = null
                            break
                        }
                    }
                }
            }
    ) {
        val contentOffsetX = if (dragState != null) {
            val sign = if (dragState?.side == SwipeSide.LEFT) 1f else -1f
            (dragState?.dx ?: 0f) * 0.30f * sign
        } else 0f
        val animContentOffset by animateFloatAsState(
            targetValue = contentOffsetX,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(animContentOffset.roundToInt(), 0) }
        ) {
            content()
        }

        dragState?.let { drag ->
            val progress = min(1f, drag.dx / triggerPx)
            val ready = progress >= 1f
            val travelPx = min(drag.dx, triggerPx + with(density) { 20.dp.toPx() }) * 0.55f
            val isLeft = drag.side == SwipeSide.LEFT

            val chevronSize = 44.dp
            val chevronSizePx = with(density) { chevronSize.toPx() }

            val xOffset = if (isLeft) {
                (-chevronSizePx + travelPx).roundToInt()
            } else {
                (screenWidthPx - travelPx).roundToInt()
            }
            val yOffset = max(
                with(density) { 80.dp.toPx() },
                min(drag.y - chevronSizePx / 2f, with(density) { 600.dp.toPx() })
            ).roundToInt()

            val bgMod = if (hazeState != null && BlurSupport.isAvailable(LocalContext.current)) {
                Modifier.hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = HazeMaterials.thin()
                )
            } else {
                Modifier.background(ApexTokens.lightColors.ds_bg_surface.copy(alpha = 0.9f))
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(xOffset, yOffset) }
                    .size(chevronSize)
                    .scale(0.8f + progress * 0.2f)
                    .clip(CircleShape)
                    .then(bgMod),
                contentAlignment = Alignment.Center
            ) {
                val iconColor = if (ready) ApexTokens.lightColors.ds_tint else ApexTokens.lightColors.ds_text_secondary
                Icon(
                    imageVector = if (isLeft) Icons.AutoMirrored.Filled.ArrowBack else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = if (isLeft) stringResource(R.string.action_back) else stringResource(R.string.action_forward),
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
