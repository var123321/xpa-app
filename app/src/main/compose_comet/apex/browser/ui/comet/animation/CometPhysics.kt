package apex.browser.ui.comet.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/**
 * Native iOS physics specifications:
 * Bouncy, low-damping springs for fluid micro-interactions and layout transitions.
 */
object CometPhysics {
    // Mandated iOS Spring curve: StiffnessMediumLow with LowBouncy damping ratio
    val IosSpring: AnimationSpec<Float> = spring(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = Spring.DampingRatioLowBouncy
    )

    const val PressedScaleFactor: Float = 0.97f
    const val ButtonPressedScaleFactor: Float = 0.92f
}

/**
 * Hardware-accelerated micro-scaling touch modifier.
 *
 * Replaces heavy, jarring Material ripple waves with silent, native iOS-grade tactile feedback.
 * Operates purely inside the RenderNode via [graphicsLayer] (scaling down to exactly 0.97f
 * on touch-down and springing back to 1.0f on release), bypassing layout and measurement passes.
 */
fun Modifier.cometPressScale(
    targetScale: Float = CometPhysics.PressedScaleFactor,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }

    val pressModifier = if (enabled) {
        Modifier.pointerInput(targetScale) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    // Hardware accelerated scale-down on pointer down
                    scope.launch {
                        scale.animateTo(
                            targetValue = targetScale,
                            animationSpec = CometPhysics.IosSpring
                        )
                    }
                    val upOrCancel = waitForUpOrCancellation()
                    // Spring release on touch up / cancel
                    scope.launch {
                        scale.animateTo(
                            targetValue = 1f,
                            animationSpec = CometPhysics.IosSpring
                        )
                    }
                }
            }
        }
    } else Modifier

    val clickModifier = if (onClick != null && enabled) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null // Suppress heavy Material ripple waves completely
        ) {
            onClick()
        }
    } else Modifier

    this
        .then(clickModifier)
        .then(pressModifier)
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
}
