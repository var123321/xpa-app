package apex.browser.animation

import apex.browser.R
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView

/**
 * Premium animation utilities for consistent, high-quality motion throughout the app.
 *
 * All helpers respect the system's animator duration scale (accessibility) and
 * provide sensible fallbacks when animations are disabled.
 */
object PremiumAnimations {

    //region Timing Constants
    const val DURATION_BUTTON_PRESS: Long = 120
    const val DURATION_BUTTON_RELEASE: Long = 200
    const val DURATION_SMALL_TRANSITION: Long = 180
    const val DURATION_MEDIUM_TRANSITION: Long = 280
    const val DURATION_SCREEN_TRANSITION: Long = 320
    const val DURATION_SHEET_OVERLAY: Long = 350
    const val DURATION_STAGGER_DELAY: Long = 35
    //endregion

    /**
     * Check if animations are enabled system-wide.
     */
    fun animationsEnabled(view: View): Boolean = animationsEnabled(view.context)

    /**
     * Same check for callers that only have a [Context] (e.g. a Dialog's window).
     */
    fun animationsEnabled(context: Context): Boolean {
        return Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) != 0f
    }

    //region Button & Touch Feedback

    /**
     * Apply premium spring feedback to a view on press/release.
     * The view scales down with a snappy spring, then springs back on release.
     *
     * Call this from an OnTouchListener or OnClickListener.
     *
     * @param scale how far to shrink while pressed. 0.92 suits small icon buttons;
     *              list rows and cards read better with a shallower 0.97 so they
     *              stay in line with [apex.browser.extensions.pressScale].
     */
    fun applySpringFeedback(view: View, onPress: Boolean, scale: Float = 0.92f) {
        if (!animationsEnabled(view)) return

        view.animate().cancel()
        if (onPress) {
            view.animate()
                .scaleX(scale)
                .scaleY(scale)
                .setDuration(DURATION_BUTTON_PRESS)
                .setInterpolator(SpringInterpolators.SNAPPY)
                .start()
        } else {
            view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(DURATION_BUTTON_RELEASE)
                .setInterpolator(SpringInterpolators.STANDARD)
                .start()
        }
    }

    /**
     * Attach spring press feedback to a list item view.
     * Safe to call repeatedly (idempotent) and won't interfere with click/ripple.
     * Returns the same view for chaining.
     */
    fun attachListItemFeedback(view: View, scale: Float = 0.97f): View {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN,
                android.view.MotionEvent.ACTION_POINTER_DOWN -> applySpringFeedback(v, true, scale)
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> applySpringFeedback(v, false, scale)
            }
            false // allow click/ripple to proceed
        }
        return view
    }

    /**
     * Animate a view with a subtle "pop" — scale up slightly past 1.0 then settle.
     * Great for indicating activation or success.
     */
    fun pop(view: View, onEnd: (() -> Unit)? = null) {
        if (!animationsEnabled(view)) {
            onEnd?.invoke()
            return
        }

        view.animate().cancel()
        view.animate()
            .scaleX(1.08f)
            .scaleY(1.08f)
            .setDuration(120)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(250)
                    .setInterpolator(SpringInterpolators.GENTLE)
                    .withEndAction { onEnd?.invoke() }
                    .start()
            }
            .start()
    }
    //endregion

    //region Fade & Reveal

    /**
     * Fade a view in with optional scale-from and translation.
     */
    fun fadeIn(
        view: View,
        duration: Long = DURATION_MEDIUM_TRANSITION,
        fromScale: Float = 1f,
        fromTranslationY: Float = 0f,
        interpolator: android.view.animation.Interpolator = SpringInterpolators.GENTLE,
        onEnd: (() -> Unit)? = null
    ) {
        if (!animationsEnabled(view)) {
            view.alpha = 1f
            view.scaleX = 1f
            view.scaleY = 1f
            view.translationY = 0f
            view.isVisible = true
            onEnd?.invoke()
            return
        }

        view.animate().cancel()
        if (view.visibility != View.VISIBLE) {
            view.alpha = 0f
            view.scaleX = fromScale
            view.scaleY = fromScale
            view.translationY = fromTranslationY
            view.isVisible = true
        }

        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration(duration)
            .setInterpolator(interpolator)
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * Fade a view out with optional scale-to and translation.
     */
    fun fadeOut(
        view: View,
        duration: Long = DURATION_SMALL_TRANSITION,
        toScale: Float = 1f,
        toTranslationY: Float = 0f,
        interpolator: android.view.animation.Interpolator = SpringInterpolators.SNAPPY,
        onEnd: (() -> Unit)? = null
    ) {
        if (!animationsEnabled(view) || view.visibility != View.VISIBLE) {
            view.isVisible = false
            onEnd?.invoke()
            return
        }

        view.animate().cancel()
        view.animate()
            .alpha(0f)
            .scaleX(toScale)
            .scaleY(toScale)
            .translationY(toTranslationY)
            .setDuration(duration)
            .setInterpolator(interpolator)
            .withEndAction {
                view.isVisible = false
                view.scaleX = 1f
                view.scaleY = 1f
                view.translationY = 0f
                onEnd?.invoke()
            }
            .start()
    }
    //endregion

    //region Staggered List Entrance

    /**
     * Animate RecyclerView items in with a staggered fade-up effect.
     * Call from the adapter's onBindViewHolder when items first appear.
     *
     * Only the first [maxAnimatedItems] positions animate: RecyclerView creates
     * fresh holders as the user scrolls, and animating those would make fast
     * scrolling feel laggy rather than premium.
     */
    fun staggeredItemEntrance(
        itemView: View,
        position: Int,
        duration: Long = DURATION_MEDIUM_TRANSITION,
        delayPerItem: Long = DURATION_STAGGER_DELAY,
        maxAnimatedItems: Int = 12
    ) {
        if (!animationsEnabled(itemView)) return

        // Rows past the cap, and rows already animated once, are left in their final state
        // explicitly. RecyclerView recycles these views, and a stagger that was interrupted
        // (rebind, item animator, notifyDataSetChanged) can leave one parked at alpha 0 —
        // which reads as a permanently invisible row rather than as a missing animation.
        val key = R.id.tag_stagger_entered
        if (position >= maxAnimatedItems || itemView.getTag(key) == true) {
            itemView.alpha = 1f
            itemView.translationY = 0f
            return
        }

        itemView.setTag(key, true)

        itemView.alpha = 0f
        itemView.translationY = 24f

        itemView.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay((position * delayPerItem).coerceAtMost(300))
            .setDuration(duration)
            .setInterpolator(SpringInterpolators.GENTLE)
            .start()
    }
    //endregion

    //region Slide Transitions

    /**
     * Slide a view in from a direction with fade.
     */
    fun slideIn(
        view: View,
        fromDirection: Direction,
        duration: Long = DURATION_SCREEN_TRANSITION,
        onEnd: (() -> Unit)? = null
    ) {
        if (!animationsEnabled(view)) {
            view.translationX = 0f
            view.translationY = 0f
            view.alpha = 1f
            view.isVisible = true
            onEnd?.invoke()
            return
        }

        val (startX, startY) = when (fromDirection) {
            Direction.LEFT -> -view.width.toFloat() to 0f
            Direction.RIGHT -> view.width.toFloat() to 0f
            Direction.UP -> 0f to view.height.toFloat()
            Direction.DOWN -> 0f to -view.height.toFloat()
        }

        view.animate().cancel()
        view.alpha = 0f
        view.translationX = startX
        view.translationY = startY
        view.isVisible = true

        view.animate()
            .alpha(1f)
            .translationX(0f)
            .translationY(0f)
            .setDuration(duration)
            .setInterpolator(SpringInterpolators.GENTLE)
            .withEndAction { onEnd?.invoke() }
            .start()
    }

    /**
     * Slide a view out to a direction with fade.
     */
    fun slideOut(
        view: View,
        toDirection: Direction,
        duration: Long = DURATION_MEDIUM_TRANSITION,
        onEnd: (() -> Unit)? = null
    ) {
        if (!animationsEnabled(view) || view.visibility != View.VISIBLE) {
            view.isVisible = false
            onEnd?.invoke()
            return
        }

        val (endX, endY) = when (toDirection) {
            Direction.LEFT -> -view.width.toFloat() to 0f
            Direction.RIGHT -> view.width.toFloat() to 0f
            Direction.UP -> 0f to -view.height.toFloat()
            Direction.DOWN -> 0f to view.height.toFloat()
        }

        view.animate().cancel()
        view.animate()
            .alpha(0f)
            .translationX(endX)
            .translationY(endY)
            .setDuration(duration)
            .setInterpolator(SpringInterpolators.SNAPPY)
            .withEndAction {
                view.isVisible = false
                view.translationX = 0f
                view.translationY = 0f
                onEnd?.invoke()
            }
            .start()
    }

    enum class Direction { LEFT, RIGHT, UP, DOWN }
    //endregion

    //region Value Animators

    /**
     * Animate a float value with spring physics.
     */
    fun animateFloat(
        from: Float,
        to: Float,
        duration: Long = DURATION_MEDIUM_TRANSITION,
        interpolator: android.view.animation.Interpolator = SpringInterpolators.GENTLE,
        onUpdate: (Float) -> Unit
    ): ValueAnimator {
        return ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            this.interpolator = interpolator
            addUpdateListener { onUpdate(it.animatedValue as Float) }
        }
    }
    //endregion
}
