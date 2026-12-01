package apex.browser.view

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintJob
import android.print.PrintManager
import android.text.TextUtils
import android.text.format.Formatter
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.WebView
import androidx.annotation.ColorInt
import androidx.core.text.parseAsHtml
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import apex.browser.R
import apex.browser.di.HiltEntryPoint
import apex.browser.di.configPrefs
import apex.browser.extensions.ihs
import apex.browser.extensions.snackbar
import android.view.Gravity
import dagger.hilt.android.EntryPointAccessors
import timber.log.Timber

/**
 * What the user approved in the blob download dialog, as opposed to the WebView-wide
 * boolean it used to be recorded in.
 *
 * The dialog describes one resource (a name, a type, a size) and the download that
 * follows is expected to be that same resource. Keeping the description lets
 * [LightningDownloadListener] refuse to spend the approval on a different download,
 * which the old flag allowed: any blob: download arriving afterwards, on any page,
 * consumed it silently.
 */
data class BlobDownloadConsent(
    val filename: String,
    val mimeType: String,
    val totalBytes: Long,
    val createdAtMs: Long,
) {
    /** True when this approval plausibly describes the download that just started. */
    fun matchesMimeType(actual: String): Boolean {
        val approved = mimeType.substringBefore(';').trim().lowercase()
        val arriving = actual.substringBefore(';').trim().lowercase()
        // WebView reports octet-stream or nothing when it cannot tell.
        if (arriving.isBlank() || arriving == "application/octet-stream") return true
        return approved.isBlank() || approved == arriving
    }
}

/**
 * Specialising WebView could be useful at some point.
 * We may want to get rid of [WebPageTab].
 *
 * We used that to try debug our issue with ALT + TAB scrolling back to the top of the page.
 * We could not figure out that issue though.
 */
class WebViewEx : WebView {
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        initNestedScrollDetection()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        initNestedScrollDetection()
    }

    //
    lateinit var proxy: WebPageTab

    private val hiltEntryPoint by lazy {
        EntryPointAccessors.fromApplication(context.applicationContext, HiltEntryPoint::class.java)
    }

    /**
     * URL of the document loaded in this view, written on the UI thread at each page start.
     *
     * [GmBridge] runs on the `JavaBridge` thread, where reading [proxy]`.url` touches the
     * WebView off its thread: Chromium answers with `A WebView method was called on thread
     * 'JavaBridge'`, which aborted every `ApexGM` call. The gate reads this value instead,
     * and only [WebPageClient.onPageStarted] writes it.
     */
    @Volatile var gmPageUrl: String = ""

    @Volatile private var gmAllowedUrl: String? = null
    @Volatile private var gmAllowedAt = 0L
    @Volatile private var gmAllowed = false

    /**
     * The Greasemonkey API is only usable when a userscript installed by the user
     * actually runs on the current page. Without this gate any website could read
     * the shared GM storage, bypass CORS, or trigger downloads through `ApexGM`.
     *
     * Matching is cached briefly because [apex.browser.userscript.UserScriptManager.getScriptsForUrl]
     * re-reads every installed script.
     */
    private fun isGmAllowed(): Boolean {
        if (!::proxy.isInitialized) return false
        val url = gmPageUrl
        if (url.isBlank()) return false
        val now = android.os.SystemClock.elapsedRealtime()
        if (url == gmAllowedUrl && now - gmAllowedAt < GM_ALLOW_CACHE_MS) return gmAllowed
        val allowed = try {
            hiltEntryPoint.userScriptManager.getScriptsForUrl(url).isNotEmpty()
        } catch (e: Exception) {
            Timber.w(e, "Could not check userscripts for the GM bridge")
            false
        }
        gmAllowedUrl = url
        gmAllowedAt = now
        gmAllowed = allowed
        return allowed
    }

    /**
     * True when the current touch gesture started on a nested CSS scrollable element
     * (e.g. a div with overflow:auto/scroll whose content overflows).
     * Set from JavaScript via [NestedScrollBridge] on `touchstart`, reset on `touchend`/`touchcancel`.
     * Read from [PullRefreshLayout.canChildScrollUp] on the UI thread.
     */
    @Volatile
    var isTouchOnNestedScrollable: Boolean = false

    /**
     * True once [initGmHttpPort] installed the message port.
     *
     * Read by [GmBridge.xhr] to decide whether the legacy `@JavascriptInterface` request path
     * still has to serve; once the port is live that path is a no-op, so a page cannot fall back
     * to the origin-blind version.
     */
    @Volatile
    private var gmHttpPortReady: Boolean = false

    @SuppressLint("JavascriptInterface")
    private fun initNestedScrollDetection() {
        addJavascriptInterface(NestedScrollBridge(), NESTED_SCROLL_JS_INTERFACE)
        addJavascriptInterface(BlobDownloadBridge(), BLOB_JS_INTERFACE)
        addJavascriptInterface(MediaPlaybackBridge(), MEDIA_PLAYBACK_JS_INTERFACE)
        val gm = GmBridge()
        addJavascriptInterface(gm, GM_JS_INTERFACE)
        initGmHttpPort(gm)
    }

    /**
     * Installs the port `GM_xmlhttpRequest` uses when the WebView supports it.
     *
     * `addWebMessageListener` is the only way to learn which frame posted a message
     * ([WebViewCompat.WebMessageReplyProxy] answers that same frame), so it is what makes an
     * origin check possible at all. It reached WebView stable channel in 85; on the odd older
     * WebView the JS prelude falls back to the bridge, whose own mitigations still apply.
     */
    private fun initGmHttpPort(aGm: GmBridge) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            Timber.w("GM: WEB_MESSAGE_LISTENER unavailable, GM_xmlhttpRequest uses the JS bridge")
            return
        }
        try {
            WebViewCompat.addWebMessageListener(
                this,
                GM_HTTP_JS_OBJECT,
                // "*" because a scheme-wildcard rule is not guaranteed to parse and an
                // IllegalArgumentException here would silently drop the port. Letting every
                // origin install it is harmless: [GmBridge.onHttpMessage] compares each
                // message's own origin against the tab and refuses anything else.
                setOf("*"),
                object : WebViewCompat.WebMessageListener {
                    override fun onPostMessage(
                        aWebView: WebView,
                        aMessage: androidx.webkit.WebMessageCompat,
                        aSourceOrigin: android.net.Uri,
                        aIsMainFrame: Boolean,
                        aReply: androidx.webkit.JavaScriptReplyProxy
                    ) {
                        aGm.onHttpMessage(
                            aMessage.data ?: "",
                            aSourceOrigin.toString(),
                            aIsMainFrame,
                            aReply
                        )
                    }
                }
            )
            gmHttpPortReady = true
        } catch (e: Exception) {
            // Not fatal: the prelude keeps working through the bridge.
            Timber.e(e, "GM: could not install the web message port")
        }
    }

    /**
     * Set this callback before calling evaluateJavascript with the blob-reading script.
     * It will be invoked on the main thread with the data URL ("data:<mime>;base64,...")
     * and the filename captured from the HTML5 download attribute (may be empty).
     */
    var onBlobDownload: ((dataUrl: String, filename: String) -> Unit)? = null

    /**
     * Map of blob: URL → filename, populated by [BlobDownloadBridge.onFilename]
     * when BlobHook.js intercepts a programmatic anchor click with a download attribute.
     * Read (and consumed) by [LightningDownloadListener] to show the correct name in the dialog.
     */
    val blobFilenames: MutableMap<String, String> = mutableMapOf()

    /**
     * Token minted for the current page load, injected into the *top* document only
     * next to BlobHook.js (see [WebPageClient.onPageFinished]).
     *
     * It is the only thing that proves a call to [BlobDownloadBridge.onConfirmDownload]
     * comes from the document that actually received the hook. A cross-origin subframe
     * cannot read it (same-origin policy) and was never given the hook anyway, so it can
     * no longer raise our download dialog. Same-origin frames can read it, but they are
     * the same principal as the page they belong to.
     */
    @Volatile
    var blobDownloadToken: String? = null
        private set

    /**
     * The download the user approved, if any. Consumed (and cleared) by
     * [consumeBlobDownloadConsent] the moment a blob: download arrives.
     */
    @Volatile
    private var blobDownloadConsent: BlobDownloadConsent? = null

    /** True while one of our download dialogs is on screen, so calls cannot stack them. */
    @Volatile
    private var blobConsentDialogShowing: Boolean = false

    /**
     * Starts a new blob-download page load and returns the token to inject with the hook.
     *
     * Any approval from the previous document dies here: it described a resource that
     * page load was fetching, not whatever the next page loads.
     */
    fun beginBlobDownloadPageLoad(): String {
        val token = java.util.UUID.randomUUID().toString()
        blobDownloadToken = token
        blobDownloadConsent = null
        blobConsentDialogShowing = false
        return token
    }

    /** Drops the current page load's token and approval, on navigation. */
    fun endBlobDownloadPageLoad() {
        blobDownloadToken = null
        blobDownloadConsent = null
    }

    /**
     * Returns the approval if it describes this download, and forgets it either way.
     *
     * [strictFilename] is true when the page itself named the blob (its anchor carried a
     * download attribute), in which case the name must match what the dialog showed. When
     * the page named nothing we only hold the type and the page load, which is weaker but
     * still bounds the approval to the resource the user was shown.
     */
    fun consumeBlobDownloadConsent(
        arrivingFilename: String,
        arrivingMimeType: String,
        strictFilename: Boolean,
    ): BlobDownloadConsent? {
        val consent = blobDownloadConsent ?: return null
        blobDownloadConsent = null
        if (SystemClock.elapsedRealtime() - consent.createdAtMs > BLOB_CONSENT_TTL_MS) {
            Timber.w("Blob download approval expired before the download arrived")
            return null
        }
        if (!consent.matchesMimeType(arrivingMimeType)) {
            Timber.w("Blob download approval is for %s, not %s", consent.mimeType, arrivingMimeType)
            return null
        }
        if (strictFilename && !consent.filename.equals(arrivingFilename, ignoreCase = true)) {
            Timber.w("Blob download approval is for %s, not %s", consent.filename, arrivingFilename)
            return null
        }
        return consent
    }

    /**
     * True while the page is playing any media, video or audio. Reported by MediaPlayback.js.
     * Drives two things: keeping audio alive when the app is backgrounded, and floating an
     * inline video into picture-in-picture.
     */
    @Volatile var isMediaPlaying: Boolean = false
        private set

    /** True while a *video* element is playing, i.e. something worth showing in PiP. */
    @Volatile var isVideoPlaying: Boolean = false
        private set

    /** Intrinsic size of the playing video, used as the PiP aspect ratio. 0 when unknown. */
    @Volatile var videoWidth: Int = 0
        private set
    @Volatile var videoHeight: Int = 0
        private set

    /**
     * URL the playing media element actually resolved to (`video.currentSrc`).
     *
     * This is how media with no file extension in its path — `…/videoplayback?id=…`, CDN signed
     * URLs, `…/stream/12345` — still gets found. Empty when nothing is playing, and a `blob:`
     * URL when the page feeds the element from MediaSource, which cannot be downloaded directly.
     */
    @Volatile var mediaSrc: String = ""
        private set

    /** Invoked on the main thread whenever [isMediaPlaying] flips. */
    var onMediaPlaybackChanged: ((playing: Boolean) -> Unit)? = null

    /**
     * JavaScript interface used by MediaPlayback.js to report whether the page is playing media.
     *
     * A page could call this directly, but all it can do is set these flags, which is harmless.
     */
    inner class MediaPlaybackBridge {
        @JavascriptInterface
        fun onStateChanged(playing: Boolean, videoPlaying: Boolean, width: Int, height: Int, src: String) {
            val wasPlaying = isMediaPlaying
            isMediaPlaying = playing
            isVideoPlaying = videoPlaying
            videoWidth = width
            videoHeight = height
            mediaSrc = src
            Timber.d("MediaPlayback: playing=$playing video=$videoPlaying ${width}x$height src=$src")
            if (wasPlaying != playing) {
                Handler(Looper.getMainLooper()).post { onMediaPlaybackChanged?.invoke(playing) }
            }
        }
    }

    /**
     * JavaScript interface backing the Greasemonkey API prelude (GmApi.js).
     *
     * Storage is a plain SharedPreferences file. Requests go through HttpURLConnection on a
     * worker thread, so they are not subject to the page's CORS policy — which is the entire
     * point of `GM_xmlhttpRequest`, and why a page-level fetch() cannot replace it.
     *
     * Every entry point is gated by [isGmAllowed]: the interface is registered for all pages,
     * but only pages that match an enabled userscript may use it.
     */
    inner class GmBridge {
        private val prefs = context.getSharedPreferences("gm_storage", Context.MODE_PRIVATE)

        @JavascriptInterface
        fun setValue(key: String, value: String) {
            if (!isGmAllowed()) return
            prefs.edit().putString(GM_STORAGE_PREFIX + key, value).apply()
        }

        @JavascriptInterface
        fun getValue(key: String): String? =
            if (!isGmAllowed()) null else prefs.getString(GM_STORAGE_PREFIX + key, null)

        @JavascriptInterface
        fun deleteValue(key: String) {
            if (!isGmAllowed()) return
            prefs.edit().remove(GM_STORAGE_PREFIX + key).apply()
        }

        @JavascriptInterface
        fun listValues(): String {
            if (!isGmAllowed()) return "[]"
            val keys = prefs.all.keys
                .filter { it.startsWith(GM_STORAGE_PREFIX) }
                .map { it.substring(GM_STORAGE_PREFIX.length) }
            return org.json.JSONArray(keys).toString()
        }

        @JavascriptInterface
        fun xhr(id: String, method: String, url: String, headersJson: String, data: String) {
            // Legacy entry point, only for WebViews without the message port. It is deliberately
            // inert once the port is live: a `@JavascriptInterface` object is handed to every
            // frame with no way to tell who called it, so leaving this reachable would let a page
            // keep using the origin-blind path and undo the check in [onHttpMessage].
            if (gmHttpPortReady) return
            if (!isGmAllowed()) return
            // The bridge runs with the app's network identity and bypasses CORS; keep it on
            // http(s) so a page cannot use it to read local content:// providers.
            if (!isHttpUrl(url)) return
            gmXhr(method, url, headersJson, data) { args ->
                Handler(Looper.getMainLooper()).post {
                    evaluateJavascript(
                        "window.__apexGmXhrDone && window.__apexGmXhrDone(" +
                            "${org.json.JSONObject.quote(id)}, ${org.json.JSONObject.quote(args)});",
                        null
                    )
                }
            }
        }

        /**
         * One `GM_xmlhttpRequest` posted through the web message port.
         *
         * This is the supported path because it is the only one that says *who* is asking:
         * [aSourceOrigin] names the calling frame and [aIsMainFrame] whether it is the top-level
         * document. A frame from another site is refused outright, which is what the JS bridge
         * could never do — so a cross-origin iframe can no longer use a userscript installed for
         * the page it is framed in to reach hosts the phone can see but the page cannot.
         */
        fun onHttpMessage(
            aData: String,
            aSourceOrigin: String,
            aIsMainFrame: Boolean,
            aReply: androidx.webkit.JavaScriptReplyProxy
        ) {
            if (!isGmAllowed()) {
                replyOnMain(aReply, xhrResult(0, "", "", "", "not-allowed"))
                return
            }
            val request = try {
                org.json.JSONObject(aData)
            } catch (e: Exception) {
                Timber.w(e, "GM: malformed message, ignoring")
                return
            }
            val id = request.optString("id")
            val url = request.optString("url")
            val method = request.optString("method", "GET").ifEmpty { "GET" }
            val pageUrl = this@WebViewEx.url
            val allowed = isHttpUrl(url) && isSameSite(hostOf(aSourceOrigin), hostOf(pageUrl))
            if (!allowed) {
                Timber.w("GM: refused xhr from '$aSourceOrigin' to '$url' (page: '$pageUrl')")
                replyOnMain(aReply, id, xhrResult(0, "", "", url, "cross-origin"))
                return
            }
            gmXhr(method, url, request.optString("headers"), request.optString("data")) { args ->
                replyOnMain(aReply, id, args)
            }
        }

        /** Reply to the posting frame from a worker thread. */
        private fun replyOnMain(aReply: androidx.webkit.JavaScriptReplyProxy, aId: String, aResultJson: String) {
            Handler(Looper.getMainLooper()).post {
                try {
                    aReply.postMessage(
                        org.json.JSONObject().put("id", aId).put("result", aResultJson).toString()
                    )
                } catch (e: Exception) {
                    Timber.d("GM: reply dropped, frame is gone")
                }
            }
        }

        private fun replyOnMain(aReply: androidx.webkit.JavaScriptReplyProxy, aResultJson: String) =
            replyOnMain(aReply, "", aResultJson)

        /**
         * True when [aUrl] points at a host that is neither this device nor the local network.
         *
         * Resolving here (on the worker thread) also covers hostnames that hide a private
         * address behind DNS, which a string-only check would miss.
         */
        private fun isPublicGmTarget(aUrl: String): Boolean {
            val host = try {
                java.net.URI(aUrl).host
            } catch (e: Exception) {
                null
            } ?: return false
            val h = host.lowercase().trimEnd('.')
            if (h.isEmpty() || h == "localhost" || h.endsWith(".localhost") ||
                h.endsWith(".local") || h.endsWith(".internal") || h.endsWith(".lan")
            ) {
                return false
            }
            val addresses = try {
                java.net.InetAddress.getAllByName(h)
            } catch (e: Exception) {
                return false
            }
            return addresses.isNotEmpty() && addresses.none { isPrivateAddress(it) }
        }

        private fun isPrivateAddress(aAddress: java.net.InetAddress): Boolean {
            if (aAddress.isAnyLocalAddress || aAddress.isLoopbackAddress ||
                aAddress.isLinkLocalAddress || aAddress.isSiteLocalAddress ||
                aAddress.isMulticastAddress
            ) {
                return true
            }
            val bytes = aAddress.address
            // IPv6 unique-local fc00::/7 (isSiteLocalAddress only covers the deprecated fec0::/10).
            if (bytes.size == 16 && (bytes[0].toInt() and 0xFE) == 0xFC) return true
            // IPv4 carrier-grade NAT 100.64.0.0/10.
            if (bytes.size == 4 && (bytes[0].toInt() and 0xFF) == 100 && (bytes[1].toInt() and 0xC0) == 64) return true
            return false
        }

        private fun isHttpUrl(aUrl: String): Boolean =
            aUrl.startsWith("http://", ignoreCase = true) ||
                aUrl.startsWith("https://", ignoreCase = true)

        /**
         * Runs the request off the main thread. [aOnDone] gets one JSON array — status, body,
         * headers, final URL, error — so the whole response crosses back in a single string.
         */
        private fun gmXhr(
            method: String,
            url: String,
            headersJson: String,
            data: String,
            aOnDone: (String) -> Unit
        ) {
            GM_XHR_POOL.execute {
                // A userscript runs with the app's network identity and bypasses CORS, so the page
                // could otherwise reach this device (a dev server on 127.0.0.1) or the LAN (router
                // admin pages) through GM_xmlhttpRequest — something a plain fetch() cannot do.
                if (!isPublicGmTarget(url)) {
                    Timber.w("GM: refused xhr to non-public target '$url'")
                    aOnDone(xhrResult(0, "", "", url, "blocked-host"))
                    return@execute
                }
                var status = 0
                var body = ""
                var responseHeaders = ""
                var finalUrl = url
                var error: String? = null

                try {
                    val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = method
                        connectTimeout = 20000
                        readTimeout = 30000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", settings.userAgentString ?: "Mozilla/5.0")
                        // Without the page's cookies most scripts that talk to the site they run
                        // on get a 401 or a login wall.
                        if (canForwardPageCookies(url)) android.webkit.CookieManager.getInstance().getCookie(url)?.let {
                            setRequestProperty("Cookie", it)
                        }
                    }

                    if (headersJson.isNotEmpty()) {
                        val headers = org.json.JSONObject(headersJson)
                        headers.keys().forEach { name ->
                            if (isForbiddenHeader(name)) return@forEach
                            connection.setRequestProperty(name, headers.getString(name))
                        }
                    }

                    if (data.isNotEmpty() && method != "GET" && method != "HEAD") {
                        connection.doOutput = true
                        connection.outputStream.use { it.write(data.toByteArray()) }
                    }

                    status = connection.responseCode
                    finalUrl = connection.url.toString()
                    // A public host can redirect to a private one. The hop has already been made by
                    // the time we see it, so this only keeps the body from being handed back.
                    if (!isPublicGmTarget(finalUrl)) {
                        connection.disconnect()
                        aOnDone(xhrResult(0, "", "", url, "blocked-host"))
                        return@execute
                    }
                    responseHeaders = connection.headerFields.entries
                        .filter { it.key != null }
                        .joinToString("\r\n") { "${it.key}: ${it.value.joinToString(", ")}" }

                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    body = readCapped(stream)
                    connection.disconnect()
                } catch (e: Exception) {
                    error = e.toString()
                }

                aOnDone(xhrResult(status, body, responseHeaders, finalUrl, error))
            }
        }

        private fun xhrResult(
            aStatus: Int,
            aBody: String,
            aHeaders: String,
            aFinalUrl: String,
            aError: String?
        ): String = org.json.JSONArray().apply {
            put(aStatus)
            put(aBody)
            put(aHeaders)
            put(aFinalUrl)
            put(aError ?: org.json.JSONObject.NULL)
        }.toString()

        @JavascriptInterface
        fun download(url: String, name: String) {
            if (!isGmAllowed()) return
            Handler(Looper.getMainLooper()).post {
                // Reuses the normal download path, so permissions, the dialog and the completion
                // notification all behave like any other download.
                proxy.startDetectedDownload(url, "application/octet-stream")
            }
        }

        /**
         * Headers a page may not set through this bridge.
         *
         * Android exposes a `@JavascriptInterface` object to every frame of the page, including
         * cross-origin iframes, and nothing here can tell which frame is calling. Letting JS pick
         * these headers would therefore let a framed hostile document speak as the top-level
         * site: `Cookie` lets it plant or override a session, while `Host`/`Origin`/`Referer`
         * defeat the receiving server's own origin and CSRF checks. The rest of the header set
         * stays open, which is what `GM_xmlhttpRequest` exists for.
         */
        private fun isForbiddenHeader(aName: String): Boolean =
            aName.lowercase() in FORBIDDEN_GM_HEADERS

        /**
         * Only forward the page's cookies when the request targets the site the page is on.
         *
         * Same reasoning as [isForbiddenHeader]: the caller may be a cross-origin iframe, so
         * attaching the top-level page's cookies to an arbitrary URL handed in by JS would let
         * any framed document ride the victim site's authenticated session — and read the
         * response body back out.
         */
        private fun canForwardPageCookies(aUrl: String): Boolean {
            if (!::proxy.isInitialized) return false
            return isSameSite(hostOf(aUrl), hostOf(proxy.url))
        }

        private fun hostOf(aUrl: String?): String? = try {
            aUrl?.let { android.net.Uri.parse(it).host?.lowercase() }
        } catch (e: Exception) {
            null
        }

        /** True when both hosts belong to the same site, sub-domains included. */
        private fun isSameSite(aHost: String?, aPageHost: String?): Boolean {
            if (aHost == null || aPageHost == null) return false
            return aHost == aPageHost ||
                aHost.endsWith(".$aPageHost") ||
                aPageHost.endsWith(".$aHost")
        }

        /** Read at most [GM_MAX_RESPONSE_CHARS] so a hostile endpoint cannot exhaust the heap. */
        private fun readCapped(stream: java.io.InputStream?): String {
            if (stream == null) return ""
            val reader = stream.bufferedReader()
            val out = StringBuilder()
            val buffer = CharArray(8192)
            try {
                while (out.length < GM_MAX_RESPONSE_CHARS) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    val remaining = GM_MAX_RESPONSE_CHARS - out.length
                    out.append(buffer, 0, minOf(read, remaining))
                }
            } finally {
                reader.close()
            }
            return out.toString()
        }
    }

    private var documentStartHandler: androidx.webkit.ScriptHandler? = null

    /**
     * Register (or re-register) the `@run-at document-start` userscript runner.
     *
     * This is the only way to reach a page before it starts parsing. Registering from
     * onPageStarted is already too late for that page, so the script is refreshed on page
     * finished and applies from the next navigation on.
     */
    fun setDocumentStartScript(code: String) {
        if (!androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) {
            Timber.w("Document-start scripts are not supported by this WebView")
            return
        }
        try {
            documentStartHandler?.remove()
            documentStartHandler = if (code.isEmpty()) {
                null
            } else {
                androidx.webkit.WebViewCompat.addDocumentStartJavaScript(this, code, setOf("*"))
            }
        } catch (e: Exception) {
            Timber.w(e, "Failed to register the document-start script")
        }
    }

    /**
     * JavaScript interface that lets injected page scripts tell us whether the current
     * touch gesture started on a nested scrollable CSS element.
     */
    inner class NestedScrollBridge {
        @JavascriptInterface
        fun setNestedScrollable(value: Boolean) {
            isTouchOnNestedScrollable = value
        }
    }

    /**
     * JavaScript interface for receiving blob data URLs produced by the blob-download script.
     */
    inner class BlobDownloadBridge {
        @JavascriptInterface
        fun onData(dataUrl: String, filename: String) {
            val cb = onBlobDownload ?: return
            onBlobDownload = null
            Handler(Looper.getMainLooper()).post { cb(dataUrl, filename) }
        }

        @JavascriptInterface
        fun onError(message: String) {
            onBlobDownload = null
            Timber.w("Blob download JS error: %s", message)
        }

        /**
         * Called by BlobHook.js when it intercepts a click on an anchor with a blob: href
         * and a download attribute. This fires BEFORE onDownloadStart, allowing the
         * download dialog to show the correct filename.
         */
        @JavascriptInterface
        fun onFilename(blobUrl: String, filename: String) {
            synchronized(blobFilenames) {
                // Unlike the GM bridge this entry point has no userscript gate, and the map is
                // only ever read, never pruned. A hostile page could therefore grow it until
                // the app process runs out of memory — which kills the whole browser, since the
                // WebView shares our process. A page only ever needs the one name it is about
                // to download, so keep the most recent few and drop the oldest.
                if (blobFilenames.size >= BLOB_FILENAMES_MAX) {
                    blobFilenames.keys.firstOrNull()?.let { blobFilenames.remove(it) }
                }
                blobFilenames[blobUrl] = filename
            }
        }

        /**
         * Called by BlobHook.js when a large Response.blob() download is in progress.
         * Reports progress (loaded/total bytes) so the browser can show a progress bar.
         */
        @JavascriptInterface
        fun onProgress(loaded: Long, total: Long) {
            val percent = if (total > 0) (loaded * 100 / total).toInt().coerceIn(0, 100) else 0
            Handler(Looper.getMainLooper()).post {
                (context as? apex.browser.activity.WebBrowserActivity)?.onBlobDownloadProgress(percent)
            }
        }

        /**
         * Called by BlobHook.js when a Response with Content-Disposition: attachment
         * is about to be read as a blob. Shows the download confirmation dialog
         * BEFORE the body is fetched, so the user can decide immediately.
         *
         * @param callbackId  JS callback identifier (window[callbackId](true/false))
         * @param filename    filename extracted from headers or URL
         * @param totalBytes  body size as a string (to avoid JS number issues)
         * @param contentType MIME type from the response
         */
        @JavascriptInterface
        fun onConfirmDownload(
            token: String,
            callbackId: String,
            filename: String,
            totalBytes: String,
            contentType: String,
        ) {
            // Validate callbackId to prevent JS injection
            if (!callbackId.matches(Regex("^_bc\\d+$"))) return

            // Only the top document of the current page load holds this token; it is
            // injected with BlobHook.js and cannot be read by a cross-origin frame.
            val dialogToken = blobDownloadToken
            if (dialogToken == null || token.isEmpty() || token != dialogToken) {
                // Silence is the answer: no dialog, and no reply to a callback the
                // caller controls. A page that has no token has nothing to confirm.
                Timber.w("Blob dialog refused: the calling document has no current page token")
                return
            }
            if (blobConsentDialogShowing) {
                Timber.w("Blob dialog refused: one is already on screen")
                evaluateJavascript("window['$callbackId'](false)", null)
                return
            }

            val size = totalBytes.toLongOrNull() ?: 0L
            val sizeStr = if (size > 0) Formatter.formatFileSize(context, size)
                else context.getString(R.string.unknown_file_size)
            val displayName = filename.ifBlank { "download" }

            // Detect file type for display
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val fileType = if (contentType.isNotBlank() && contentType != "application/octet-stream") {
                contentType
            } else if (ext.isNotEmpty()) {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: contentType.ifBlank { context.getString(R.string.unknown_file_type) }
            } else {
                contentType.ifBlank { context.getString(R.string.unknown_file_type) }
            }

            // The message is parsed as HTML and two of its fields are page-controlled, so
            // only the app's own markup is allowed through as markup here.
            val message = context.getString(
                R.string.dialog_download_message,
                TextUtils.htmlEncode(displayName),
                TextUtils.htmlEncode(fileType),
                sizeStr,
            )

            Handler(Looper.getMainLooper()).post {
                // The page may have navigated while this post was queued.
                if (blobDownloadToken != dialogToken) return@post
                blobConsentDialogShowing = true
                MaterialAlertDialogBuilder(context)
                    .setIcon(R.drawable.ic_download_outline)
                    .setTitle(R.string.dialog_download_title)
                    .setMessage(message.parseAsHtml())
                    .setPositiveButton(R.string.action_download) { _, _ ->
                        // Record what the dialog showed. If the page navigated in the
                        // meantime the approval describes nothing and is dropped.
                        if (blobDownloadToken == dialogToken) {
                            blobDownloadConsent = BlobDownloadConsent(
                                filename = displayName,
                                mimeType = contentType,
                                totalBytes = size,
                                createdAtMs = SystemClock.elapsedRealtime(),
                            )
                        }
                        // Show pending snackbar immediately, before the body is fetched
                        (context as? android.app.Activity)?.let { activity ->
                            val gravity = if (activity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
                            activity.snackbar(activity.getString(R.string.download_pending) + ' ' + displayName, gravity)
                        }
                        evaluateJavascript("window['$callbackId'](true)", null)
                    }
                    .setNegativeButton(R.string.action_cancel) { _, _ ->
                        evaluateJavascript("window['$callbackId'](false)", null)
                    }
                    .setOnCancelListener {
                        evaluateJavascript("window['$callbackId'](false)", null)
                    }
                    .setOnDismissListener {
                        blobConsentDialogShowing = false
                    }
                    .show()
            }
        }
    }

    companion object {
        const val NESTED_SCROLL_JS_INTERFACE = "_apexScroll"
        const val BLOB_JS_INTERFACE = "_apexBlobDownload"

        /**
         * How long a confirmed blob-download dialog authorises the download it described.
         *
         * Long enough for a large body to finish streaming into JS, since the download
         * only reaches [LightningDownloadListener] once the page holds the whole blob;
         * short enough that a stale approval cannot be spent long after the dialog closed.
         */
        private const val BLOB_CONSENT_TTL_MS = 300_000L
        const val MEDIA_PLAYBACK_JS_INTERFACE = "ApexMediaPlayback"
        const val GM_JS_INTERFACE = "ApexGM"

        /** Window object carrying origin-checked `GM_xmlhttpRequest` calls. See [initGmHttpPort]. */
        const val GM_HTTP_JS_OBJECT = "ApexGMHttp"

        /** Namespace for GM_setValue entries inside the shared `gm_storage` preferences file. */
        const val GM_STORAGE_PREFIX = "gm_"

        /** How long a URL's userscript match is trusted before re-reading the scripts. */
        private const val GM_ALLOW_CACHE_MS = 2000L

        /**
         * How many pending blob download filenames to keep. The bridge entry point that fills
         * this map is reachable from every page, so it needs a hard bound: see
         * [BlobDownloadBridge.onFilename].
         */
        private const val BLOB_FILENAMES_MAX = 32

        /** Request headers JS may never set through [GmBridge.xhr]. See [GmBridge.isForbiddenHeader]. */
        private val FORBIDDEN_GM_HEADERS = setOf("cookie", "host", "origin", "referer")

        /** Upper bound on a GM_xmlhttpRequest response body (characters). */
        private const val GM_MAX_RESPONSE_CHARS = 2 * 1024 * 1024

        /**
         * Bounded pool for GM_xmlhttpRequest. Every request used to spawn a bare `Thread`, so a
         * userscript looping on GM_xmlhttpRequest could create unbounded threads and take the
         * whole process down. Four in flight is plenty for the scripts this bridge serves.
         */
        private val GM_XHR_POOL: java.util.concurrent.ExecutorService =
            java.util.concurrent.Executors.newFixedThreadPool(4) { runnable ->
                Thread(runnable, "apex-gm-xhr").apply { isDaemon = true }
            }
    }

    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {

        /*
        if (event?.keyCode == KeyEvent.KEYCODE_TAB) {
            Log.v("WebViewEx","Tab: " + event.action.toString())
        }
        */

        return super.dispatchKeyEvent(event)
    }

    /**
     * We use that to debug our beautiful color mess.
     */
    override fun setBackgroundColor(@ColorInt color: Int) {
        super<WebView>.setBackgroundColor(color)
    }


    /**
     * Start a print job, thus notably enabling saving a web page as PDF.
     */
    fun print() : PrintJob {
        val printManager: PrintManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val printAdapter: PrintDocumentAdapter = createPrintDocumentAdapter(title as String)
        val jobName = title as String
        val builder: PrintAttributes.Builder = PrintAttributes.Builder()
        builder.setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        return printManager.print(jobName, printAdapter, builder.build())
    }

    /**
     * We shied away from overriding [WebView.destroy] so here we have that function instead.
     */
    private fun destruction() {
        Timber.d("destruction")
        stopLoading()
        onPause()
        clearHistory()
        visibility = View.GONE
        removeAllViews()
        destroyDrawingCache()
        destroy()
    }

    /**
     * Tell if this object should be destroyed.
     */
    private var iNeedDestruction = false

    /**
     * Does just that.
     */
    fun destroyIfNeeded() {
        Timber.d("destroyIfNeeded: $iNeedDestruction")
        if (iNeedDestruction) {
            destruction()
        }
    }

    /**
     * Destroy self if no parent else mark this as needing destruction.
     * This is was needed to accommodate for WebView animation.
     */
    fun autoDestruction() {
        Timber.d("autoDestruction: $parent")
        if (parent!=null) {
            // There is probably still an animation running
            iNeedDestruction = true
        } else {
            destruction()
        }
    }

    /**
     *
     */
    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        //Timber.d("onGenericMotionEvent $event")
        return super.onGenericMotionEvent(event)
    }

    /**
     *
     */
    override fun onTouchEvent(event: MotionEvent?): Boolean {
        //Timber.d("onTouchEvent $event")
        return super.onTouchEvent(event)
    }

    /**
     *
     */
    override fun dispatchGenericMotionEvent(event: MotionEvent?): Boolean {
        //Timber.d("dispatchGenericMotionEvent $event")
        return super.dispatchGenericMotionEvent(event)
    }

    /**
     *
     */
    override fun dispatchTouchEvent(event: MotionEvent?): Boolean {
        //Timber.d("dispatchTouchEvent $event")
        return super.dispatchTouchEvent(event)
    }

    /**
     * Overrides [WebView.loadUrl(String)].
     */
    override fun loadUrl(url: String) {
        Timber.i("$ihs : loadUrl: $url")
        super.loadUrl(url)
    }

    /**
     * Overrides [WebView.loadUrl(String, Map)].
     */
    override fun loadUrl(url: String, additionalHttpHeaders: MutableMap<String, String>) {
        Timber.i("$ihs : loadUrl: $url (${additionalHttpHeaders.size} headers)")
        super.loadUrl(url, additionalHttpHeaders)
    }

}