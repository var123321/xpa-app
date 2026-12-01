package apex.browser.view

import android.Manifest
import android.annotation.TargetApi
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.core.text.parseAsHtml
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.EntryPointAccessors
import apex.browser.R
import apex.browser.browser.WebBrowser
import apex.browser.di.HiltEntryPoint
import apex.browser.di.configPrefs
import apex.browser.dialog.BrowserDialog
import apex.browser.dialog.DialogItem
import apex.browser.extensions.launch
import apex.browser.extensions.makeSnackbar
import apex.browser.extensions.topPrivateDomain
import apex.browser.extensions.originToDomain
import apex.browser.favicon.FaviconModel
import apex.browser.permissions.PermissionsManager
import apex.browser.permissions.PermissionsResultAction
import apex.browser.settings.preferences.UserPreferences
import apex.browser.view.webrtc.WebRtcPermissionsModel
import apex.browser.view.webrtc.WebRtcPermissionsView
import io.reactivex.Scheduler
import apex.browser.utils.isSpecialUrl
import apex.browser.utils.isStartPageUrl
import apex.browser.utils.isHomeUri
import timber.log.Timber

/**
 * We have one instance of this per [WebView].
 */
class WebPageChromeClient(
    private val activity: Activity,
    private val webPageTab: WebPageTab
) : WebChromeClient(),
    WebRtcPermissionsView {

    private val geoLocationPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    private val webBrowser: WebBrowser = activity as WebBrowser


    private val hiltEntryPoint = EntryPointAccessors.fromApplication(activity.applicationContext, HiltEntryPoint::class.java)
    val faviconModel: FaviconModel = hiltEntryPoint.faviconModel
    val userPreferences: UserPreferences = hiltEntryPoint.userPreferences
    val webRtcPermissionsModel: WebRtcPermissionsModel = hiltEntryPoint.webRtcPermissionsModel
    val diskScheduler: Scheduler = hiltEntryPoint.diskScheduler()
    private val themeColorJs = hiltEntryPoint.themeColorJs


    override fun onProgressChanged(view: WebView, newProgress: Int) {
        Timber.v("onProgressChanged: $newProgress")

        webBrowser.onProgressChanged(webPageTab, newProgress)

        // We don't need to run that when color mode is disabled
        if (userPreferences.colorModeEnabled) {
            if (newProgress > 10 && webPageTab.shouldFetchMetaTags)
            {
                webPageTab.shouldFetchMetaTags = false

                // Extract meta theme-color and setup observer for changes
                // Results are parsed from onConsoleMessage
                Timber.i("evaluateJavascript: theme color extraction and observer setup")
                view.evaluateJavascript(themeColorJs.provideJs(), null)
            }
        }
    }

    /**
     * Called once the favicon is ready
     */
    override fun onReceivedIcon(view: WebView, icon: Bitmap) {
        Timber.d("onReceivedIcon")
        webPageTab.titleInfo.setFavicon(icon)
        webBrowser.onTabChangedIcon(webPageTab)
        cacheFavicon(view.url, icon)
    }

    /**
     * Naive caching of the favicon according to the domain name of the URL
     *
     * @param icon the icon to cache
     */
    private fun cacheFavicon(url: String?, icon: Bitmap?) {
        if (icon == null || url == null) {
            return
        }

        faviconModel.cacheFaviconForUrl(icon, url)
            .subscribeOn(diskScheduler)
            .subscribe()
    }

    /**
     * From [WebChromeClient.onReceivedTitle]
     * Not called when going through page history on YouTube between entries with the same title.
     */
    override fun onReceivedTitle(view: WebView?, title: String?) {
        Timber.i("onReceivedTitle: $title")

        // First update web page property
        if (title?.isNotEmpty() == true) {
            webPageTab.titleInfo.setTitle(title)
        } else {
            webPageTab.titleInfo.setTitle(activity.getString(R.string.untitled))
        }

        // Then notify the browser
        webBrowser.onTabChangedTitle(webPageTab)
        if (view != null && view.url != null) {
            webBrowser.updateHistory(title, view.url as String)
        }
    }

    /**
     * This is some sort of alternate favicon. F-Droid and Wikipedia have one for instance.
     * BBC has lots of them.
     * Possibly higher resolution than your typical favicon?
     */
    override fun onReceivedTouchIconUrl(view: WebView?, url: String?, precomposed: Boolean) {
        Timber.d("onReceivedTouchIconUrl: $url")
        super.onReceivedTouchIconUrl(view, url, precomposed)
    }

    /**
     *
     */
    override fun onRequestFocus(view: WebView?) {
        Timber.d("onRequestFocus")
        super.onRequestFocus(view)
    }

    /**
     *
     */
    override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        // TODO: implement nicer dialog
        Timber.d("onJsAlert")
        return super.onJsAlert(view, url, message, result)
    }

    /**
     *
     */
    override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        // TODO: implement nicer dialog
        Timber.d("onJsConfirm")
        return super.onJsConfirm(view, url, message, result)
    }

    /**
     *
     */
    override fun onJsPrompt(view: WebView?, url: String?, message: String?, defaultValue: String?, result: JsPromptResult?): Boolean {
        // TODO: implement nicer dialog
        Timber.d("onJsPrompt")
        return super.onJsPrompt(view, url, message, defaultValue, result)
    }

    /**
     *
     */
    override fun onJsBeforeUnload(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
        // TODO: implement nicer dialog
        Timber.d("onJsBeforeUnload")
        return super.onJsBeforeUnload(view, url, message, result)
    }

    /**
     *
     */
    @Deprecated("Deprecated in Java")
    override fun onJsTimeout(): Boolean {
        // Should never get there
        Timber.d("onJsTimeout")
        return super.onJsTimeout()
    }

    /**
     * From [WebRtcPermissionsView]
     */
    override fun requestPermissions(permissions: Set<String>, onGrant: (Boolean) -> Unit) {
        val missingPermissions = permissions
            // Filter out the permissions that we don't have
            .filter { !PermissionsManager.getInstance().hasPermission(activity, it) }

        if (missingPermissions.isEmpty()) {
            // We got all permissions already, notify caller then
            onGrant(true)
        } else {
            // Ask user for the missing permissions
            PermissionsManager.getInstance().requestPermissionsIfNecessaryForResult(
                activity,
                missingPermissions.toTypedArray(),
                object : PermissionsResultAction() {
                    override fun onGranted() = onGrant(true)

                    override fun onDenied(permission: String?) = onGrant(false)
                }
            )
        }
    }

    /**
     * From [WebRtcPermissionsView]
     */
    override fun requestResources(source: String,
                                  resources: Array<String>,
                                  onGrant: (Boolean) -> Unit) {
        // Ask user to grant resource access
        activity.runOnUiThread {
            val resourcesString = resources.joinToString(separator = "\n")
            BrowserDialog.showPositiveNegativeDialog(
                aContext = activity,
                title = R.string.title_permission_request,
                message = R.string.message_permission_request,
                messageArguments = arrayOf(source, resourcesString),
                positiveButton = DialogItem(title = R.string.action_allow) { onGrant(true) },
                negativeButton = DialogItem(title = R.string.action_dont_allow) { onGrant(false) },
                onCancel = { onGrant(false) }
            )
        }
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    override fun onPermissionRequest(request: PermissionRequest) {
        Timber.d("onPermissionRequest")
        if (userPreferences.webRtcEnabled) {
            webRtcPermissionsModel.requestPermission(request, this)
        } else {
            //TODO: display warning message as snackbar I guess
            request.deny()
        }
    }

    /**
     * From [WebChromeClient.onGeolocationPermissionsShowPrompt]
     *
     * Called when a domain location permission is requested.
     */
    override fun onGeolocationPermissionsShowPrompt(origin: String,
                                                    callback: GeolocationPermissions.Callback) {
        Timber.d("onGeolocationPermissionsShowPrompt: $origin")

        // Strip URL scheme, port, and trailing slash
        val domain = origin.originToDomain()
        val displayDomain = if (domain.length > 50) {
            "${domain.subSequence(0, 50)}..."
        } else {
            domain
        }

        // Inflate layout with checkbox
        val dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_with_checkbox, null)
        val checkboxView = dialogView.findViewById<android.widget.CheckBox>(R.id.checkBoxDontAskAgain)

        // Show dialog first
        MaterialAlertDialogBuilder(activity).apply {
            setIcon(R.drawable.ic_location)
            setTitle(activity.getString(R.string.dialog_title_grant_location_access))
            setMessage(activity.getString(R.string.dialog_message_grant_location_access, displayDomain).parseAsHtml())
            setView(dialogView)
            setCancelable(true)
            setPositiveButton(activity.getString(R.string.action_yes)) { _, _ ->
                val remember = checkboxView.isChecked
                // User accepted in dialog, now request Android permissions if needed
                PermissionsManager.getInstance().requestPermissionsIfNecessaryForResult(
                    activity,
                    geoLocationPermissions,
                    object : PermissionsResultAction() {
                        override fun onGranted() {
                            callback.invoke(origin, true, remember)
                        }

                        override fun onDenied(permission: String) {
                            callback.invoke(origin, false, false)
                        }
                    }
                )
            }
            setNegativeButton(activity.getString(R.string.action_no)) { _, _ ->
                val remember = checkboxView.isChecked
                callback.invoke(origin, false, remember)
            }
            setOnCancelListener {
                callback.invoke(origin, false, false)
            }
        }.launch()
    }


    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
        Timber.d("onCreateWindow - isUserGesture: $isUserGesture")

        // Suppress script-initiated popups (ads, redirects); keep genuine user gestures
        // (long-press menu "open in new tab", target=_blank link taps).
        if (!isUserGesture) {
            val host = (webPageTab.url ?: view.url)?.toUri()?.host
            val domain = host?.topPrivateDomain ?: host ?: view.url ?: "page"
            activity.runOnUiThread {
                activity.makeSnackbar(
                    activity.getString(R.string.message_popup_blocked, domain),
                    com.google.android.material.snackbar.Snackbar.LENGTH_LONG,
                    if (activity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
                ).show()
            }
            return false
        }

        webBrowser.onCreateWindow(resultMsg)
        return true
    }

    override fun onCloseWindow(window: WebView) {
        Timber.d("onCloseWindow")
        webBrowser.onCloseWindow(webPageTab)
    }

    @Suppress("unused", "UNUSED_PARAMETER")
    fun openFileChooser(uploadMsg: ValueCallback<Uri>) = webBrowser.openFileChooser(uploadMsg)

    @Suppress("unused", "UNUSED_PARAMETER")
    fun openFileChooser(uploadMsg: ValueCallback<Uri>, acceptType: String) =
        webBrowser.openFileChooser(uploadMsg)

    @Suppress("unused", "UNUSED_PARAMETER")
    fun openFileChooser(uploadMsg: ValueCallback<Uri>, acceptType: String, capture: String) =
        webBrowser.openFileChooser(uploadMsg)

    override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>,
                                   fileChooserParams: FileChooserParams): Boolean {
        Timber.d("onShowFileChooser - acceptTypes: ${fileChooserParams.acceptTypes.contentToString()}")

        // Default file chooser for file inputs
        webBrowser.showFileChooser(filePathCallback)
        return true
    }


    /**
     * Obtain an image that is displayed as a placeholder on a video until the video has initialized
     * and can begin loading.
     *
     * @return a Bitmap that can be used as a place holder for videos.
     */
    override fun getDefaultVideoPoster(): Bitmap? {
        Timber.d("getDefaultVideoPoster")
        // TODO: In theory we could even load site specific icons here or just tint that drawable using the site theme color
        val bitmap = AppCompatResources.getDrawable(activity, R.drawable.ic_filmstrip)?.toBitmap(1024,1024)
        if (bitmap==null) {
            Timber.d("Failed to load video poster")
        }
        return bitmap
    }

    /**
     * Inflate a view to send to a [WebPageTab] when it needs to display a video and has to
     * show a loading dialog. Inflates a progress view and returns it.
     *
     * @return A view that should be used to display the state
     * of a video's loading progress.
     */
    override fun getVideoLoadingProgressView(): View {
        // Not sure that's ever being used anymore
        Timber.d("getVideoLoadingProgressView")
        return LayoutInflater.from(activity).inflate(R.layout.video_loading_progress, null)
    }


    override fun onHideCustomView() {
        Timber.d("onHideCustomView")
        webBrowser.onHideCustomView()
    }

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        Timber.d("onShowCustomView")
        webBrowser.onShowCustomView(view, callback)
    }


    @Deprecated("Deprecated in Java")
    override fun onShowCustomView(view: View, requestedOrientation: Int, callback: CustomViewCallback) {
        Timber.d("onShowCustomView: $requestedOrientation")
        webBrowser.onShowCustomView(view, callback, requestedOrientation)
    }


    /**
     * Needed to display javascript console message in logcat.
     */
    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
        //Timber.tag(tag).d("message")

        consoleMessage.apply {
            val tag = "JavaScript"
            val log = "${messageLevel()} - ${message()} -- from line ${lineNumber()} of ${sourceId()}"

            // Collect the console message object in WebPageTab
            webPageTab.addConsoleMessage(consoleMessage)

            // Check if this is an Apex meta tag notification from our MutationObserver
            val msg = message()

            // Our homepage reports the zine theme the user picked (also on page load) so the
            // floating toolbar pill can tint to subtly match it. Not gated by color mode:
            // this is our own page's theming, not website color adaptation.
            // Only the generated homepage file may drive these native channels: a website
            // can print the same console line (and can even be named homepage.html).
            if (msg.startsWith("apex: apex-theme: ") && isOurHomepage()) {
                val level = messageLevel()
                if (level == ConsoleMessage.MessageLevel.TIP || level == ConsoleMessage.MessageLevel.LOG) {
                    webBrowser.onHomepageThemeChanged(msg.substringAfter("apex: apex-theme: ").trim())
                }
            }

            // Our homepage enters an immersive mode (e.g. the full-screen pack editor) and
            // asks for the native tool bar to stay hidden while it is up. Same console.debug
            // channel as the apex-theme message above.
            if (msg.startsWith("apex: apex-immersive: ") && isOurHomepage()) {
                val level = messageLevel()
                if (level == ConsoleMessage.MessageLevel.TIP || level == ConsoleMessage.MessageLevel.LOG) {
                    val active = msg.substringAfter("apex: apex-immersive: ").trim() == "1"
                    webBrowser.onHomepageImmersive(webPageTab, active)
                }
            }

            // Our homepage polls the protection stats: reply with the real counters from
            // the ad blocker (ads/trackers blocked, estimated data saved) plus the live
            // tab count, the blocker on/off state and the Secure proxy toggle. Same
            // console.debug channel as apex-theme above. Only answered on our own zine
            // homepage so websites can't pull our statistics.
            if (msg.startsWith("apex: apex-stats-request:") && isOurHomepage()) {
                val level = messageLevel()
                if (level == ConsoleMessage.MessageLevel.TIP || level == ConsoleMessage.MessageLevel.LOG) {
                    pushProtectionStats()
                }
            }

            // Homepage requests currently open browser tabs to bundle into a Community Pack
            if (msg.startsWith("apex: apex-tabs-request") && isOurHomepage()) {
                val level = messageLevel()
                if (level == ConsoleMessage.MessageLevel.TIP || level == ConsoleMessage.MessageLevel.LOG) {
                    pushOpenTabs()
                }
            }

            // Homepage requests bookmark folders and bookmarks to bundle into a Community Pack
            if (msg.startsWith("apex: apex-bookmarks-request") && isOurHomepage()) {
                val level = messageLevel()
                if (level == ConsoleMessage.MessageLevel.TIP || level == ConsoleMessage.MessageLevel.LOG) {
                    pushBookmarks()
                }
            }

            // Our homepage reports the Secure proxy toggle: persist it natively so the
            // choice survives restarts and is reflected in the onboarding/banner state.
            // Same homepage-only guard as the stats request above.
            if (msg.startsWith("apex: apex-proxy: ") && isOurHomepage()) {
                val level = messageLevel()
                if (level == ConsoleMessage.MessageLevel.TIP || level == ConsoleMessage.MessageLevel.LOG) {
                    val enabled = msg.substringAfter("apex: apex-proxy: ").trim() == "1"
                    if (userPreferences.homepageSecureProxy != enabled) {
                        Timber.i("Secure proxy toggled: $enabled")
                        userPreferences.homepageSecureProxy = enabled
                    }
                }
            }

            if (messageLevel() == ConsoleMessage.MessageLevel.TIP
                && userPreferences.colorModeEnabled
                && msg.startsWith("apex: ")) {
                when {
                    msg.startsWith("apex: meta-theme-color: ") -> {
                        // Extract theme-color value after the prefix
                        val colorValue = msg.substringAfter("apex: meta-theme-color: ").trim()
                        try {
                            // Color.parseColor handles hex (#RGB, #RRGGBB, #AARRGGBB), rgb(), rgba(), and named colors
                            val color = Color.parseColor(colorValue)
                            if (webPageTab.htmlMetaThemeColor != color) {
                                // Format as 8-digit hex with alpha (AARRGGBB)
                                val hexColor = String.format("#%08X", color)
                                Timber.i("New meta theme-color: '$colorValue' == $hexColor (ARGB: ${Color.alpha(color)}, ${Color.red(color)}, ${Color.green(color)}, ${Color.blue(color)})")
                                webPageTab.htmlMetaThemeColor = color
                                webBrowser.onTabChanged(webPageTab)
                            }
                        } catch (e: Exception) {
                            Timber.w("Could not parse theme color: $colorValue - ${e.message}")
                        }
                    }
                    msg.startsWith("apex: meta-color-scheme: ") -> {
                        // Extract color-scheme value after the prefix
                        val schemeValue = msg.substringAfter("apex: meta-color-scheme: ").trim()
                        Timber.i("New meta color-scheme: $schemeValue")
                        // TODO: Handle color-scheme changes (light, dark, light dark, etc.)
                        // This could be used to automatically switch between light/dark themes
                    }
                }
            }

            // Here is what we got on HONOR Magic V2:
            // - console.log: LOG
            // - console.info: LOG
            // - console.trace: LOG
            // - console.group: LOG
            // - console.error: ERROR
            // - console.assert: ERROR
            // - console.warn: WARNING
            // - console.debug: TIP
            // - console.timer: TIP

            when (messageLevel()) {
                ConsoleMessage.MessageLevel.DEBUG -> Timber.tag(tag).d(log)
                ConsoleMessage.MessageLevel.WARNING -> Timber.tag(tag).w(log)
                ConsoleMessage.MessageLevel.ERROR -> Timber.tag(tag).e(log)
                ConsoleMessage.MessageLevel.TIP -> Timber.tag(tag).i(log)
                ConsoleMessage.MessageLevel.LOG -> Timber.tag(tag).v(log)
                null -> Timber.tag(tag).d(log)
            }
        }
        return true
    }

    /**
     * True only when this tab shows our own zine homepage: the stats reply is
     * only ever sent there so websites cannot pull our statistics, change the
     * zine theme, or hide the toolbar by printing the request marker.
     *
     * Matches the generated file URL exactly rather than a URL suffix, which
     * any site can satisfy (e.g. `https://evil.test/homepage.html`).
     */
    private fun isOurHomepage(): Boolean {
        return try {
            hiltEntryPoint.homePageFactory.isHomePageUrl(webPageTab.url)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Push the real protection numbers into the homepage: persistent counters
     * from [AdblockStats], the live tab count and the blocker on/off state.
     * ChromeClient callbacks run on the UI thread, so evaluateJavascript is fine.
     */
    private fun pushProtectionStats() {
        try {
            val tabsOpen = hiltEntryPoint.tabsManager.allTabs.size
            val json = hiltEntryPoint.adblockStats.toJson(
                tabsOpen,
                userPreferences.adBlockEnabled,
                userPreferences.homepageSecureProxy
            )
            webPageTab.webView?.evaluateJavascript("window.apexStats&&window.apexStats($json)", null)
        } catch (e: Exception) {
            Timber.w(e, "could not push protection stats to homepage")
        }
    }

    private fun pushOpenTabs() {
        try {
            val tabs = hiltEntryPoint.tabsManager.allTabs
                .filter { tab ->
                    val u = tab.url
                    !u.isNullOrBlank() && !u.isSpecialUrl() && !u.isStartPageUrl() && !u.isHomeUri()
                }
                .map { tab ->
                    val rawTitle = tab.title?.takeIf { it.isNotBlank() } ?: tab.url.originToDomain() ?: "Web Page"
                    val title = org.json.JSONObject.quote(rawTitle)
                    val url = org.json.JSONObject.quote(tab.url ?: "")
                    """{"title":$title,"url":$url}"""
                }
            val json = "[${tabs.joinToString(",")}]"
            webPageTab.webView?.evaluateJavascript("window.apexReceiveOpenTabs&&window.apexReceiveOpenTabs($json)", null)
        } catch (e: Exception) {
            Timber.w(e, "could not push open tabs to homepage")
        }
    }

    private fun pushBookmarks() {
        try {
            hiltEntryPoint.bookmarkRepository.getAllBookmarksSorted()
                .subscribeOn(hiltEntryPoint.databaseScheduler())
                .observeOn(hiltEntryPoint.mainScheduler())
                .subscribe({ list ->
                    val items = list
                        .filter { b -> !b.url.isNullOrBlank() && !b.url.isSpecialUrl() }
                        .map { b ->
                            val rawTitle = b.title.takeIf { it.isNotBlank() } ?: b.url.originToDomain() ?: "Bookmark"
                            val title = org.json.JSONObject.quote(rawTitle)
                            val url = org.json.JSONObject.quote(b.url)
                            val folder = org.json.JSONObject.quote(b.folder.title.ifBlank { "All Bookmarks" })
                            """{"title":$title,"url":$url,"folder":$folder}"""
                        }
                    val json = "[${items.joinToString(",")}]"
                    webPageTab.webView?.evaluateJavascript("window.apexReceiveBookmarks&&window.apexReceiveBookmarks($json)", null)
                }, { err ->
                    Timber.w(err, "could not load bookmarks for homepage")
                })
        } catch (e: Exception) {
            Timber.w(e, "could not push bookmarks to homepage")
        }
    }

}
