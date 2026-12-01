package apex.browser.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.animation.doOnEnd
import kotlin.math.abs
import kotlin.math.max

/**
 * Enhanced progress bar with premium visual treatment:
 * - Smooth width animations with bezier easing
 * - Subtle glow trail behind the leading edge
 * - Rounded caps for a refined hairline appearance
 * - Graceful fade in/out with alpha animation
 * - Optional indeterminate shimmer mode
 *
 * Replaces the basic AnimatedProgressBar with a more polished version
 * while maintaining the same public API.
 */
class PremiumProgressBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var _progress: Int = 0
    private var targetProgress: Int = 0
    private var animatedProgress: Float = 0f
    private var drawWidth: Float = 0f
    private var _progressColor: Int = Color.parseColor("#99FFCC")
    private var glowColor: Int = Color.TRANSPARENT
    private var showGlow: Boolean = true
    private var isIndeterminate: Boolean = false
    private var indeterminateOffset: Float = 0f
    private var bidirectionalAnimate: Boolean = true

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackRect = RectF()

    private var glowAnimator: android.animation.ValueAnimator? = null
    private var progressAnimator: android.animation.ValueAnimator? = null
    private var indeterminateAnimator: android.animation.ValueAnimator? = null
    private var fadeAnimator: android.view.ViewPropertyAnimator? = null

    private val progressInterpolator = DecelerateInterpolator(1.5f)
    private val fadeInterpolator = LinearInterpolator()

    init {
        // Parse custom attributes if provided
        context.theme.obtainStyledAttributes(attrs, apex.browser.R.styleable.AnimatedProgressBar, 0, 0).apply {
            try {
                _progressColor = getColor(apex.browser.R.styleable.AnimatedProgressBar_progressColor, _progressColor)
                bidirectionalAnimate = getBoolean(apex.browser.R.styleable.AnimatedProgressBar_bidirectionalAnimate, true)
            } finally {
                recycle()
            }
        }

        // Compute glow color as a lower-alpha version of progress color
        glowColor = (_progressColor and 0x00FFFFFF) or 0x44000000

        // Start hidden
        alpha = 0f
    }

    /**
     * Current progress value (0-100). Setting animates smoothly to the new value.
     * Matches the API of the original ProgressBar for drop-in replacement.
     */
    var progress: Int
        get() = _progress
        set(value) {
            var clamped = value.coerceIn(0, 100)
            if (clamped == targetProgress) {
                if (clamped >= 100) fadeOut()
                return
            }

            if (alpha < 1f && clamped > 0 && clamped < 100) {
                fadeIn()
            }

            if (!bidirectionalAnimate && clamped < _progress) {
                drawWidth = 0f
                animatedProgress = 0f
            }

            targetProgress = clamped
            _progress = clamped

            progressAnimator?.cancel()
            progressAnimator = android.animation.ValueAnimator.ofFloat(animatedProgress, clamped.toFloat()).apply {
                duration = if (abs(clamped - animatedProgress.toInt()) < 10) 200 else 400
                interpolator = progressInterpolator
                addUpdateListener {
                    animatedProgress = it.animatedValue as Float
                    invalidate()
                }
                doOnEnd {
                    if (clamped >= 100) {
                        fadeOut()
                    }
                }
                start()
            }
        }

    /**
     * Color of the progress bar. Matches original ProgressBar field name for compatibility.
     */
    var mProgressColor: Int
        get() = _progressColor
        set(value) {
            _progressColor = value
            glowColor = (value and 0x00FFFFFF) or 0x44000000
            invalidate()
        }

    /**
     * Set indeterminate mode. Shows a looping shimmer when true.
     */
    fun setIndeterminate(indeterminate: Boolean) {
        if (isIndeterminate == indeterminate) return
        isIndeterminate = indeterminate

        if (indeterminate) {
            fadeIn()
            startIndeterminateAnimation()
        } else {
            stopIndeterminateAnimation()
        }
        invalidate()
    }

    private fun startIndeterminateAnimation() {
        indeterminateAnimator?.cancel()
        indeterminateAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1500
            repeatCount = android.animation.ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                indeterminateOffset = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopIndeterminateAnimation() {
        indeterminateAnimator?.cancel()
        indeterminateAnimator = null
    }

    private fun fadeIn() {
        fadeAnimator?.cancel()
        fadeAnimator = animate()
            .alpha(1f)
            .setDuration(180)
            .setInterpolator(fadeInterpolator)
            .apply { start() }
    }

    private fun fadeOut() {
        fadeAnimator?.cancel()
        fadeAnimator = animate()
            .alpha(0f)
            .setDuration(250)
            .setInterpolator(fadeInterpolator)
            .withEndAction {
                drawWidth = 0f
                _progress = 0
                animatedProgress = 0f
                targetProgress = 0
            }
            .apply { start() }
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return

        val radius = height / 2f

        if (isIndeterminate) {
            drawIndeterminate(canvas, radius)
            return
        }

        val maxWidth = width.toFloat()
        drawWidth = maxWidth * (animatedProgress / 100f)

        if (drawWidth <= 0) return

        // Draw subtle glow trail
        if (showGlow && drawWidth > 8f) {
            val glowWidth = (drawWidth * 0.3f).coerceAtMost(80f)
            trackRect.set(
                max(0f, drawWidth - glowWidth),
                0f,
                drawWidth + 2f,
                height.toFloat()
            )
            glowPaint.color = glowColor
            canvas.drawRoundRect(trackRect, radius, radius, glowPaint)
        }

        // Draw main progress bar
        trackRect.set(0f, 0f, drawWidth, height.toFloat())
        paint.color = _progressColor
        paint.strokeWidth = height.toFloat()
        canvas.drawRoundRect(trackRect, radius, radius, paint)
    }

    private fun drawIndeterminate(canvas: Canvas, radius: Float) {
        val segmentWidth = width * 0.4f
        val startX = (indeterminateOffset * (width + segmentWidth)) - segmentWidth

        // Draw trailing segment with gradient-like effect via alpha
        val trailAlpha = (255 * 0.3f).toInt()
        paint.color = (_progressColor and 0x00FFFFFF) or (trailAlpha shl 24)
        trackRect.set(startX - segmentWidth * 0.5f, 0f, startX, height.toFloat())
        canvas.drawRoundRect(trackRect, radius, radius, paint)

        // Draw leading segment
        paint.color = _progressColor
        trackRect.set(startX, 0f, startX + segmentWidth, height.toFloat())
        canvas.drawRoundRect(trackRect, radius, radius, paint)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        progressAnimator?.cancel()
        glowAnimator?.cancel()
        indeterminateAnimator?.cancel()
        fadeAnimator?.cancel()
    }

    override fun onSaveInstanceState(): Parcelable? {
        val bundle = Bundle()
        bundle.putParcelable("instanceState", super.onSaveInstanceState())
        bundle.putInt("progressState", _progress)
        return bundle
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        var state: Parcelable? = state
        if (state is Bundle) {
            _progress = state.getInt("progressState", 0)
            state = state.getParcelable("instanceState")
        }
        super.onRestoreInstanceState(state)
    }
}
