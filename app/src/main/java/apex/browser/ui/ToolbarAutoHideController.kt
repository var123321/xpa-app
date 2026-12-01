package apex.browser.ui

import android.os.Handler

/**
 * Owns the "Hide tool bar after" countdown.
 *
 * The activity used to keep a bare `Runnable?` field plus three methods for this; none of that
 * belongs in a class that also owns tabs, WebViews and menus. The behaviour is unchanged: the
 * countdown is armed only from the deliberate points documented on the activity, a timeout of 0
 * disables it, and an elapsed timer whose guards fail is simply consumed (nothing re-arms it until
 * the web view regains focus).
 */
class ToolbarAutoHideController(
    private val handler: Handler,
    /** Timeout in milliseconds; 0 (or less) disables the feature. Read on every [schedule]. */
    private val timeoutMillis: () -> Long,
    private val isToolBarVisible: () -> Boolean,
    /** Whether the bar may hide right now (window focus, web view focus, no menu/drawer/fullscreen). */
    private val canAutoHide: () -> Boolean,
    private val onHide: () -> Unit
) {
    private var pending: Runnable? = null

    val isPending: Boolean get() = pending != null

    /** (Re)arm the countdown, cancelling any pending one first. */
    fun schedule() {
        val timeout = timeoutMillis()
        cancel()
        if (timeout <= 0L) return
        pending = Runnable { fire() }.also { handler.postDelayed(it, timeout) }
    }

    fun cancel() {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
    }

    private fun fire() {
        // The countdown is consumed even when a guard keeps the bar shown.
        pending = null
        if (!isToolBarVisible()) return
        if (!canAutoHide()) return
        onHide()
    }
}