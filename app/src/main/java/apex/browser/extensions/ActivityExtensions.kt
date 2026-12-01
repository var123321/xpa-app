/*
 * Copyright © 2020-2021 Stéphane Lenclud
 */

@file:JvmName("ActivityExtensions")

package apex.browser.extensions

import apex.browser.R
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.google.android.material.snackbar.Snackbar
import apex.browser.app
import apex.browser.utils.Utils
import timber.log.Timber


// Define our snackbar popup duration
const val KDuration: Int = 4000; // Snackbar.LENGTH_LONG

/**
 * Displays a snackbar to the user with a [StringRes] message.
 *
 * NOTE: If there is an accessibility manager enabled on
 * the device, such as LastPass, then the snackbar animations
 * will not work.
 *
 * @param resource the string resource to display to the user.
 */
fun Activity.snackbar(@StringRes resource: Int, aGravity: Int = Gravity.BOTTOM) {
    makeSnackbar(getString(resource), KDuration, aGravity).show()
}

/**
 * Displays a snackbar with a [StringRes] message and an explicit [kind], which
 * selects the icon and its tint.
 */
fun Activity.snackbar(@StringRes resource: Int, kind: ToastKind, aGravity: Int = Gravity.BOTTOM) {
    makeSnackbar(getString(resource), KDuration, aGravity, kind).show()
}

/**
 * Display a snackbar to the user with a [String] message.
 *
 * @param message the message to display to the user.
 * @see snackbar
 */
fun Activity.snackbar(message: String, aGravity: Int = Gravity.BOTTOM) {
    makeSnackbar(message, KDuration, aGravity).show()
}

/**
 * Displays a snackbar with a [String] message and an explicit [kind], which
 * selects the icon and its tint.
 */
fun Activity.snackbar(message: String, kind: ToastKind, aGravity: Int = Gravity.BOTTOM) {
    makeSnackbar(message, KDuration, aGravity, kind).show()
}

/**
 * Creates and customizes a Craft-tier floating pill snackbar following the
 * UX Notifications & Toasts design specification:
 * - Color + Icon urgency coding (never color alone)
 * - Rounded capsule pill with frosted glass surface styling
 * - Elevated with safe margins to avoid colliding with the floating bottom toolbar
 * - High-contrast scannable typography and prominent action buttons
 */
/**
 * The urgency of a transient message.
 *
 * This is passed explicitly by the caller rather than inferred from the message
 * text: the previous implementation matched English keywords ("copied",
 * "blocked", "error"), so every translated message fell through to the neutral
 * icon.
 */
enum class ToastKind { INFO, SUCCESS, WARNING, ERROR }

/**
 * Creates a customized snackbar in the app's own zine language.
 *
 * The bar is a printed plate, not a Material surface: the light theme prints
 * cream on an ink plate, and the dark theme flips it to ink on a cream plate, so
 * a message always reads as paper on ink. Urgency is carried by the icon *and*
 * the tint together, never by colour alone.
 */
// @JvmOverloads keeps the plain (message, duration, gravity) signature available
// to the Java callers (DownloadHandler) now that kind has a default.
@SuppressLint("WrongConstant")
@JvmOverloads
fun Activity.makeSnackbar(
    message: String,
    aDuration: Int,
    aGravity: Int,
    kind: ToastKind = ToastKind.INFO
): Snackbar {
    val targetView = findViewById<View>(R.id.web_view_frame) ?: findViewById<View>(android.R.id.content)
    val snackbar = Snackbar.make(targetView, message, aDuration)
    snackbar.animationMode = BaseTransientBottomBar.ANIMATION_MODE_SLIDE

    val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    // Ink plate in the light theme, cream plate in the dark one.
    val plateColor = if (isDark) 0xFFF5F4F0.toInt() else 0xF70B0B0B.toInt()
    val inkColor = if (isDark) 0xFF0B0B0B.toInt() else 0xFFF5F4F0.toInt()
    val hairlineColor = if (isDark) 0x1F0B0B0B else 0x2EF5F4F0
    // Mint is the signature action colour on ink; on the cream plate it needs the
    // dark half of the same green to stay legible.
    val actionColor = if (isDark) 0xFF0A6B4A.toInt() else 0xFF99FFCC.toInt()

    // Crisp 14dp corners with a single hairline: the same printed-block geometry
    // the tool bar and the start page use, not a Material pill.
    val bg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = Utils.dpToPx(14f).toFloat()
        setColor(plateColor)
        setStroke(Utils.dpToPx(0.75f), hairlineColor)
    }
    snackbar.view.background = bg
    snackbar.view.elevation = Utils.dpToPx(10f).toFloat()

    // Keep the message clear of the floating bottom tool bar and the status bar.
    // The bar lives in a CoordinatorLayout, whose snackbar behaviour re-applies
    // its own margins while showing, so the placement is applied here and once
    // more after the bar is shown.
    val horizontalMargin = Utils.dpToPx(24f)
    val verticalMargin = if (aGravity == Gravity.TOP) Utils.dpToPx(60f) else Utils.dpToPx(96f)
    fun applyPlacement() {
        val params = snackbar.view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        params.width = ViewGroup.LayoutParams.WRAP_CONTENT
        params.leftMargin = horizontalMargin
        params.rightMargin = horizontalMargin
        if (aGravity == Gravity.TOP) params.topMargin = verticalMargin else params.bottomMargin = verticalMargin
        (params as? CoordinatorLayout.LayoutParams)?.gravity = Gravity.CENTER_HORIZONTAL or aGravity
        (params as? FrameLayout.LayoutParams)?.gravity = Gravity.CENTER_HORIZONTAL or aGravity
        snackbar.view.layoutParams = params
    }
    applyPlacement()
    snackbar.addCallback(object : BaseTransientBottomBar.BaseCallback<Snackbar>() {
        override fun onShown(transientBottomBar: Snackbar?) {
            applyPlacement()
        }
    })

    val textView = snackbar.view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text)
    textView?.apply {
        setTextColor(inkColor)
        textSize = 13.5f
        maxLines = 2
    }

    val actionView = snackbar.view.findViewById<TextView>(com.google.android.material.R.id.snackbar_action)
    actionView?.apply {
        setTextColor(actionColor)
        typeface = Typeface.DEFAULT_BOLD
        textSize = 13.5f
    }

    // Icon + tint together, so the meaning survives a colour-blind viewer and a
    // monochrome screenshot alike.
    val (iconRes, iconTint) = when (kind) {
        ToastKind.SUCCESS -> Pair(R.drawable.ic_check_rounded, if (isDark) 0xFF0A6B4A.toInt() else 0xFF99FFCC.toInt())
        ToastKind.WARNING -> Pair(R.drawable.ic_warning_rounded, if (isDark) 0xFF8A4B00.toInt() else 0xFFFFB27A.toInt())
        ToastKind.ERROR -> Pair(R.drawable.ic_close_rounded, if (isDark) 0xFFA31515.toInt() else 0xFFFF8A8A.toInt())
        ToastKind.INFO -> Pair(R.drawable.ic_info_rounded, if (isDark) 0xFF6B6B6B.toInt() else 0xFFB9B6AE.toInt())
    }

    AppCompatResources.getDrawable(this, iconRes)?.let { d ->
        val wrapped = DrawableCompat.wrap(d.mutate())
        DrawableCompat.setTint(wrapped, iconTint)
        textView?.setCompoundDrawablesWithIntrinsicBounds(wrapped, null, null, null)
        textView?.compoundDrawablePadding = Utils.dpToPx(10f)
    }

    return snackbar
}

/**
 * Picks the system bar icons' colour: [dark] paints dark icons, for a light bar.
 *
 * Both bars are transparent under edge-to-edge and targetSdk 35 ignores
 * statusBarColor, so the icon appearance is what keeps the clock, the battery and the
 * nav icons readable over whatever is painted behind them. The per-theme default lives
 * in styles.xml (android:windowLightStatusBar / windowLightNavigationBar on every
 * Theme.App.*.Base); a screen whose bar is not the theme's own surface — the browser
 * repaints it with the page's theme colour, settings with settingsBackground — overrides
 * it here at runtime.
 *
 * The old implementation set SYSTEM_UI_FLAG_LIGHT_STATUS_BAR on the decor view, which
 * only ever covered the status bar and is a no-op for navigation icons.
 */
fun Window.setStatusBarIconsColor(dark: Boolean)
{
    val controller = WindowCompat.getInsetsController(this, decorView)
    controller.isAppearanceLightStatusBars = dark
    controller.isAppearanceLightNavigationBars = dark
}


/**
 * Change the text displayed in task switcher or window title on WSA
 */
fun Activity.setTaskLabel(aLabel: String?) {
    Timber.v("setTaskLabel: $aLabel")
    if (aLabel==null) {
        return
    }

    if (!app.incognito) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setTaskDescription(ActivityManager.TaskDescription.Builder().setLabel(aLabel).build())
        } else {
            setTaskDescription(ActivityManager.TaskDescription(aLabel))
        }
    }
}

/**
 * Make sure our view does not extends over system bars from API 35 onwards
 */
fun Activity.applyWindowInsets() {
    // From API 35 we need to make room for status bars ourselves
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        // Handle window insets to add padding for system bars
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }
}