package apex.browser.ui

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * Decides whether the Haze frosted-glass blur can be used on this device.
 *
 * Haze renders a real `RenderEffect` blur, which needs two things:
 *
 *  * **API 31 (Android 12) or newer** — `RenderEffect` does not exist before
 *    that, so on API 30 the library falls back to a plain scrim but still pays
 *    for the extra layer.
 *  * **Not a low-RAM device** — blurring a live WebView is one of the most
 *    expensive things this UI does (it re-samples the page every frame the bar
 *    animates). On a 1–2 GB TV box or an entry-level phone that costs frames.
 *
 * When this returns `false` every call site draws its opaque/tinted fallback
 * background instead, which looks close to the frosted version and costs
 * nothing. See [apex.browser.ui.ios.toolbar.BottomToolbar] for the main one.
 */
object BlurSupport {

    /**
     * Cached per process: neither the API level nor `isLowRamDevice` change
     * while the app runs, and `getSystemService` in a per-frame Compose path
     * would be wasteful.
     */
    @Volatile
    private var cached: Boolean? = null

    fun isAvailable(context: Context): Boolean {
        cached?.let { return it }
        val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isLowRam(context)
        cached = supported
        return supported
    }

    /** Test seam / config change support. Not needed at runtime. */
    fun resetCache() {
        cached = null
    }

    private fun isLowRam(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        return manager.isLowRamDevice
    }
}
