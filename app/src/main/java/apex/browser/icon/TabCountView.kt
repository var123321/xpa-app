package apex.browser.icon

import apex.browser.R
import apex.browser.extensions.preferredLocale
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.withStyledAttributes
import java.text.NumberFormat

/**
 * A view that draws a count enclosed by a border. Defaults to drawing zero, draws infinity if the
 * number is greater than 99.
 *
 * Attributes:
 * - [R.styleable.TabCountView_tabIconColor] - The color used to draw the number and border.
 * Defaults to black.
 * - [R.styleable.TabCountView_tabIconTextSize] - The count text size, defaults to 14.
 * - [R.styleable.TabCountView_tabIconBorderRadius] - The radius of the border's corners. Defaults
 * to 0.
 * - [R.styleable.TabCountView_tabIconBorderWidth] - The width of the border. Defaults to 0.
 *
 * This view sits on the hot path (it is redrawn on every tab count change and on every
 * bar re-tint), so it draws straight to the canvas. It used to keep a software layer and
 * a full-size backing bitmap that was cleared and re-composited on every single draw —
 * for two glyphs. Nothing here needs a layer: text and an optional stroke are cheap to
 * draw directly.
 */
class TabCountView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val numberFormat = NumberFormat.getInstance(context.preferredLocale)
    private val paint: Paint = Paint().apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }
    private var borderRadius: Float = 0F
    private var borderWidth: Float = 0F
    private val workingRect = RectF()

    private var count: Int = 0
    public var textColor: Int = Color.BLACK

    init {
        context.withStyledAttributes(attrs, R.styleable.TabCountView) {
            paint.color = getColor(R.styleable.TabCountView_tabIconColor, Color.BLACK)
            textColor = paint.color
            paint.textSize = getDimension(R.styleable.TabCountView_tabIconTextSize, 14F)
            borderRadius = getDimension(R.styleable.TabCountView_tabIconBorderRadius, 0F)
            borderWidth = getDimension(R.styleable.TabCountView_tabIconBorderWidth, 0F)
        }
    }

    /**
     * Update the number count displayed by the view.
     */
    fun updateCount(count: Int) {
        this.count = count
        // The chip only paints a number, so give TalkBack the context it is missing:
        // a bare "9" tells a screen-reader user nothing about what is being counted.
        contentDescription = context.resources.getQuantityString(
            R.plurals.tab_count_description, count, count
        )
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val text: String = if (count > MAX_DISPLAYABLE_NUMBER) {
            context.getString(R.string.infinity)
        } else {
            numberFormat.format(count)
        }

        // Legacy border: only drawn when a border width is requested. The Hatch design
        // puts the count inside a circular background drawable instead
        // (see hatch_chip_ripple), so the default styling draws no rect.
        if (borderWidth > 0F) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = borderWidth
            workingRect.set(0F, 0F, width.toFloat(), height.toFloat())
            // Inset by half the stroke so the border stays inside our own bounds.
            val halfStroke = borderWidth / 2F
            workingRect.inset(halfStroke, halfStroke)
            canvas.drawRoundRect(workingRect, borderRadius, borderRadius, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = textColor
        val xPos = width / 2F
        val yPos = height / 2F - (paint.descent() + paint.ascent()) / 2F
        canvas.drawText(text, xPos, yPos, paint)
    }

    companion object {
        private const val MAX_DISPLAYABLE_NUMBER = 999
    }

}
