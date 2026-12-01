package apex.browser.ads

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import apex.browser.BuildConfig
import apex.browser.activity.WebBrowserActivity
import apex.browser.view.UrlInitializer
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.Executors

/**
 * Direct-Link Ad System
 * - Remote config from GitHub (urls, on/off switch, cooldown)
 * - In-memory and persistent cache for instant start
 * - Strict client-side validation of remote URLs (HTTPS only, valid domain structure)
 * - Opens ads exclusively inside WebBrowserActivity tabs (fails closed, zero ACTION_VIEW)
 * - Displays ad automatically after every 4 page loads without asking or interrupting with dialogs
 * - Ad tabs and their redirects are tracked so they never count toward subsequent ads
 * - Respects time cooldown and treats backward clock tampering safely (resets baseline without immediate bypass)
 */
class DirectAdSystem private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("direct_ads_prefs", Context.MODE_PRIVATE)
    private val io = Executors.newSingleThreadExecutor()

    @Volatile private var liveUrls: List<String> = emptyList()
    @Volatile private var cachedUrls: Set<String> =
        prefs.getStringSet(KEY_CACHED_URLS, null) ?: emptySet()
    @Volatile private var enabled = prefs.getBoolean(KEY_ENABLED, true)
    @Volatile private var cooldownMs = DEFAULT_COOLDOWN_MS

    private val adTabIds = Collections.synchronizedSet(HashSet<Int>())
    private var pageLoadCount = 0

    companion object {
        const val LOAD_THRESHOLD = 4

        private const val MONETAG_DIRECT_LINK = "https://uplcm.com/4/12249175"
        private const val CONFIG_URL =
            "https://raw.githubusercontent.com/var123321/AhmedHytworker-AdsConfig/main/ad_networks.json"
        private val DEFAULT_FALLBACK_URLS = listOf(MONETAG_DIRECT_LINK)

        private const val KEY_CACHED_URLS = "cached_urls"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_COOLDOWN = "cooldown_ms"
        private const val KEY_LAST_AD_TIME = "last_ad_time"

        private const val DEFAULT_COOLDOWN_MS = 15_000L   // 15 seconds for testing and regular browsing
        private const val MIN_COOLDOWN_MS = 5_000L         // safety floor
        private const val TIMEOUT_MS = 8_000

        @Volatile private var INSTANCE: DirectAdSystem? = null
        fun getInstance(context: Context): DirectAdSystem =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: DirectAdSystem(context).also { INSTANCE = it }
            }

        /**
         * Strict client-side validation:
         * Must be HTTPS, have a valid hostname with at least one dot (domain.tld),
         * and cannot point to localhost or raw IP addresses.
         */
        fun isValidAdUrl(url: String): Boolean {
            if (!url.startsWith("https://", ignoreCase = true)) return false
            val uri = try { Uri.parse(url) } catch (_: Exception) { return false }
            val host = uri.host?.lowercase() ?: return false
            if (host == "localhost" || host.startsWith("127.") || host.startsWith("192.168.") || host.startsWith("10.")) {
                return false
            }
            // Disallow raw IPv4/IPv6 addresses and single-word local hostnames
            if (!host.contains('.') || host.all { it.isDigit() || it == '.' || it == ':' }) {
                return false
            }
            return true
        }
    }

    /** Hardcoded mode: remote config disabled for now; only Monetag DirectLink is used. */
    fun refreshAdLinks() {
        // Kept for backward compatibility, remote fetch skipped in hardcoded mode
    }

    /** Hardcoded exclusively to Monetag DirectLink */
    fun getRandomAdUrl(): String {
        return MONETAG_DIRECT_LINK
    }

    fun registerAdTab(tabId: Int) {
        adTabIds.add(tabId)
    }

    fun unregisterAdTab(tabId: Int) {
        adTabIds.remove(tabId)
    }

    fun isAdTab(tabId: Int): Boolean {
        return adTabIds.contains(tabId)
    }

    /**
     * Whether direct-link ads are on, as the user left them.
     *
     * On by default: the system is what funds the app, so turning it off is an
     * explicit choice made through Settings → More → Direct-link ads.
     */
    fun isEnabled(): Boolean = enabled

    /**
     * Turn direct-link ads on or off and remember the choice.
     *
     * Writes through to the same ``direct_ads_prefs`` value (``enabled``) that is read at
     * startup and updates the in-memory flag, so the gate applies to the very next page
     * load (§[onPageLoaded], §[canShowNow]) without a restart. Switching off also drops
     * the pending load count, so turning it back on starts a fresh cycle instead of
     * firing an ad on the first page after the switch.
     */
    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) {
            pageLoadCount = 0
        }
        prefs.edit().putBoolean(KEY_ENABLED, value).apply()
    }

    /**
     * Checks if cooldown period has passed since last ad display.
     * If device clock was moved backwards, resets the timestamp baseline without bypassing cooldown.
     */
    fun canShowNow(): Boolean {
        if (!enabled) return false
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST_AD_TIME, 0L)
        if (last > now) {
            // Clock tampering / rollback detected: reset baseline to current time and enforce cooldown
            prefs.edit().putLong(KEY_LAST_AD_TIME, now).apply()
            return false
        }
        return now - last >= cooldownMs
    }

    /**
     * Called whenever a foreground page finishes loading.
     * Counts completed page loads and triggers ad in a new in-app tab after reaching threshold and passing cooldown.
     */
    fun onPageLoaded(activity: AppCompatActivity, url: String? = null, tabId: Int = -1) {
        if (!enabled) return

        // Ignore ad tabs so redirect bounces or user interaction on ads never count towards the next ad
        if (tabId != -1 && isAdTab(tabId)) {
            return
        }

        // Skip internal or special non-http/https pages (e.g. homepage, bookmarks, file://)
        if (url == null || (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true))) {
            return
        }

        // Avoid self-counting known ad destinations
        if (isAdUrl(url)) {
            return
        }

        pageLoadCount++
        if (BuildConfig.DEBUG) {
            Timber.d("DirectAdSystem onPageLoaded [%d/%d]", pageLoadCount, LOAD_THRESHOLD)
        }

        if (pageLoadCount >= LOAD_THRESHOLD) {
            if (canShowNow()) {
                pageLoadCount = 0
                showAd(activity)
            }
        }
    }

    /**
     * Show the ad immediately inside the app (never in an external browser and without asking).
     */
    fun showAd(activity: AppCompatActivity): Boolean {
        if (!enabled || !canShowNow() || activity.isFinishing || activity.isDestroyed) return false

        val adUrl = getRandomAdUrl()
        if (BuildConfig.DEBUG) {
            Timber.i("DirectAdSystem showing ad inside app")
        }

        prefs.edit().putLong(KEY_LAST_AD_TIME, System.currentTimeMillis()).apply()
        return openInApp(activity, adUrl)
    }

    /**
     * Opens the ad URL strictly inside a new tab in WebBrowserActivity.
     * Fails closed if context is not WebBrowserActivity (zero external ACTION_VIEW intents).
     */
    fun openInApp(context: Context, url: String): Boolean {
        val browserActivity = context as? WebBrowserActivity ?: return false
        return try {
            browserActivity.runOnUiThread {
                val tab = browserActivity.tabsManager.newTab(UrlInitializer(url), true)
                registerAdTab(tab.id)
            }
            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Timber.e(e, "DirectAdSystem failed to open ad in app")
            }
            false
        }
    }

    private fun isAdUrl(url: String): Boolean {
        val host = try { Uri.parse(url).host } catch (_: Exception) { null } ?: return false
        val monetagHost = try { Uri.parse(MONETAG_DIRECT_LINK).host } catch (_: Exception) { null } ?: "uplcm.com"
        return host.equals(monetagHost, ignoreCase = true) || host.endsWith(".$monetagHost", ignoreCase = true)
    }
}

