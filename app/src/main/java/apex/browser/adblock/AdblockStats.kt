package apex.browser.adblock

import android.app.Application
import android.content.Context
import jp.hazuki.yuzubrowser.adblock.core.ContentRequest
import jp.hazuki.yuzubrowser.adblock.filter.unified.STRICT_THIRD_PARTY
import jp.hazuki.yuzubrowser.adblock.filter.unified.THIRD_PARTY
import org.json.JSONObject
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Real counters for the homepage Protection card, persisted across launches:
 *
 * - [adsBlocked]: every content request actually blocked by our ad blocker
 * - [trackersBlocked]: the subset blocked on third-party hosts, i.e. content not
 *   owned by the page being visited (the standard "tracker" definition)
 * - [bytesSaved]: an *estimate* of data we avoided downloading. There is no way to
 *   know what a blocked request would have weighed, so we use coarse averages per
 *   content type (see [estimateBytes]). The homepage labels this accordingly.
 *
 * Counters live in memory and are flushed to a small SharedPreferences file
 * periodically so per-block writes don't add cost to the request path.
 */
@Singleton
class AdblockStats @Inject constructor(
    application: Application
) {

    private val prefs by lazy {
        application.getSharedPreferences("adblock_stats", Context.MODE_PRIVATE)
    }

    @Volatile private var adsBlocked: Long = 0
    @Volatile private var trackersBlocked: Long = 0
    @Volatile private var bytesSaved: Long = 0
    private var unsavedEvents = 0
    private var lastFlushTime = 0L

    init {
        adsBlocked = prefs.getLong(KEY_ADS, 0L)
        trackersBlocked = prefs.getLong(KEY_TRACKERS, 0L)
        bytesSaved = prefs.getLong(KEY_BYTES, 0L)
    }

    val adsBlockedCount: Long get() = adsBlocked
    val trackersBlockedCount: Long get() = trackersBlocked
    val bytesSavedEstimate: Long get() = bytesSaved

    /**
     * Record one blocked content request. Called from the blocker's request path,
     * which can run on several WebView threads at once.
     */
    @Synchronized
    fun record(contentRequest: ContentRequest) {
        adsBlocked++
        val thirdPartyFlag = contentRequest.isThirdParty
        if (thirdPartyFlag == THIRD_PARTY || thirdPartyFlag == STRICT_THIRD_PARTY)
            trackersBlocked++
        bytesSaved += estimateBytes(contentRequest.type)

        // Throttle the disk write: flush after 32 events or 60 s, whichever comes first
        val now = System.currentTimeMillis()
        if (++unsavedEvents >= FLUSH_EVENT_THRESHOLD || now - lastFlushTime >= FLUSH_INTERVAL_MS) {
            flush()
        }
    }

    @Synchronized
    fun flush() {
        try {
            prefs.edit()
                .putLong(KEY_ADS, adsBlocked)
                .putLong(KEY_TRACKERS, trackersBlocked)
                .putLong(KEY_BYTES, bytesSaved)
                .apply()
        } catch (e: Exception) {
            // Stats must never take blocking down
            Timber.e(e, "adblock stats flush failed")
        }
        unsavedEvents = 0
        lastFlushTime = System.currentTimeMillis()
    }

    /**
     * Compact JSON payload for the homepage protection panel:
     * ads, trackers, bytesSaved + the live tab count, the blocker on/off state
     * and the Secure proxy toggle state.
     */
    fun toJson(tabsOpen: Int, adBlockEnabled: Boolean, secureProxy: Boolean = false): String {
        return JSONObject()
            .put("ads", adsBlockedCount)
            .put("trackers", trackersBlockedCount)
            .put("bytes", bytesSavedEstimate)
            .put("tabs", tabsOpen)
            .put("enabled", adBlockEnabled)
            .put("proxy", secureProxy)
            .toString()
    }

    /**
     * Coarse average payload size per content type. These are honest estimates —
     * the real size of a blocked request is unknowable — used to display a data
     * savings figure rather than pretending the numbers are exact.
     */
    private fun estimateBytes(type: Int): Long = when {
        type and ContentRequest.TYPE_IMAGE != 0 -> 30_000L          // typical ad/banner image
        type and ContentRequest.TYPE_MEDIA != 0 -> 1_000_000L       // audio/video content
        type and ContentRequest.TYPE_SCRIPT != 0 -> 100_000L        // typical ad/tracker script
        type and ContentRequest.TYPE_SUB_DOCUMENT != 0 -> 200_000L  // iframes (page-sized)
        type and ContentRequest.TYPE_STYLE_SHEET != 0 -> 20_000L
        type and ContentRequest.TYPE_FONT != 0 -> 40_000L
        type and (ContentRequest.TYPE_XHR or ContentRequest.TYPE_WEB_SOCKET) != 0 -> 20_000L
        else -> 15_000L
    }

    companion object {
        private const val PREFS_NAME = "adblock_stats"
        private const val KEY_ADS = "ads_blocked"
        private const val KEY_TRACKERS = "trackers_blocked"
        private const val KEY_BYTES = "bytes_saved"
        private const val FLUSH_EVENT_THRESHOLD = 32
        private const val FLUSH_INTERVAL_MS = 60_000L
    }
}
