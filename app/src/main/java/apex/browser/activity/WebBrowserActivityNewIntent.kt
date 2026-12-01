package apex.browser.activity

import android.app.SearchManager
import android.content.Intent
import android.view.Gravity
import android.webkit.URLUtil
import androidx.core.net.toUri
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import apex.browser.R
import apex.browser.app
import apex.browser.browser.sessions.FocusSpaces
import apex.browser.constant.INTENT_ORIGIN
import apex.browser.di.configPrefs
import apex.browser.enums.IncomingUrlAction
import apex.browser.extensions.log
import apex.browser.extensions.ToastKind
import apex.browser.extensions.makeSnackbar
import apex.browser.extensions.topPrivateDomain
import apex.browser.settings.preferences.DomainPreferences
import apex.browser.utils.QUERY_PLACE_HOLDER
import apex.browser.utils.extractUrlFromText
import apex.browser.utils.isSpecialUrl
import apex.browser.utils.smartUrlFilter
import apex.browser.view.UrlInitializer
import timber.log.Timber

/**
 * Returns the URL for a search [Intent].
 * If the query is empty, then a null URL will be returned.
 */
fun WebBrowserActivity.extractSearchFromIntent(intent: Intent): String? {
    val query = intent.getStringExtra(SearchManager.QUERY)
    val searchUrl = "${searchEngineProvider.provideSearchEngine().queryUrl}$QUERY_PLACE_HOLDER"

    return if (query?.isNotBlank() == true) {
        smartUrlFilter(query, true, searchUrl).first
    } else {
        null
    }
}

/**
 * Extract a shared-space link (`apex://space/v1/…`) from an intent, if there is one.
 *
 * Handles both ways a link can arrive:
 *
 *  * `ACTION_VIEW` with the link as the intent data — tapping the link;
 *  * `ACTION_SEND` with the link embedded in shared text — forwarding a chat message
 *    that mentions it. The share text we generate wraps the link in a sentence, so the
 *    link is located rather than assumed to be the whole body.
 *
 * @return the link, or `null` when the intent is not about a space.
 */
private fun WebBrowserActivity.focusSpaceLinkFrom(aIntent: Intent?): String? {
    if (aIntent == null) {
        return null
    }
    aIntent.dataString?.let { data ->
        if (FocusSpaces.isSpaceLink(data)) {
            return data.trim()
        }
    }
    if (aIntent.action == Intent.ACTION_SEND) {
        val text = aIntent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        val start = text.indexOf(FocusSpaces.PREFIX, ignoreCase = true)
        if (start >= 0) {
            // The payload is base64url: no spaces, so the first space ends the link.
            return text.substring(start).trim().substringBefore(' ').trim()
        }
    }
    return null
}

/**
 * Handle a new intent from the the main BrowserActivity.
 * TODO: That implementation is so ugly… try and improve that.
 * @param aIntent the intent to handle, may be null.
 * @param aIncognitoStartup True if the intent is received at incognito startup, meaning we need to close the initial tab.
 */
fun WebBrowserActivity.doOnNewIntent(aIntent: Intent?, aIncognitoStartup: Boolean = false)  {
    // Log intent details for debugging
    aIntent?.log("doOnNewIntent")

    // Shareable "Focus Spaces": an apex://space/v1/… link restores a whole session.
    // Checked before anything else so it never goes through the domain rules or a
    // tab load (the scheme is not loadable in a WebView).
    focusSpaceLinkFrom(aIntent)?.let { link ->
        // The payload is chosen by whichever app sent the link, so ask first.
        confirmImportFocusSpace(link)
        return
    }

    // Custom action that does not carry a URL: open the configuration settings bottom sheet
    // (works on cold start through onTabChanged's intent consumption and on hot start through
    // handleNewIntent).
    if (aIntent?.action == WebBrowserActivity.INTENT_OPEN_CONFIGURATION) {
        openConfigurationBottomSheet()
        return
    }

    var subject: String = app.getString(R.string.unknown)

    // Obtain a URL from the intent
    val url = if (aIntent?.action == Intent.ACTION_WEB_SEARCH) {
        // User performed a web search
        // Build search URL according to user preferences
        extractSearchFromIntent(aIntent)
    }
    else if (aIntent?.action == Intent.ACTION_SEND) {
        // TODO: Check if we received a valid URL, if so check the domain settings options
        // If it is not a URL we could fallback to a search I guess
        // See: https://github.com/Slion/Fulguris/issues/710
        // See: https://github.com/Slion/Fulguris/issues/628
        // User shared text with our app
        if ("text/plain" == aIntent.type || "text/x-uri" == aIntent.type) {
            // Get shared text
            val clue = aIntent.getStringExtra(Intent.EXTRA_TEXT)
            aIntent.getStringExtra(Intent.EXTRA_SUBJECT)?.let { subject = it }

            Timber.d("ACTION_SEND - Processing shared text: $clue")

            // Try to extract URL from the text first (handles cases where URL is embedded in text)
            val extractedUrl = extractUrlFromText(clue)
            if (extractedUrl != null) {
                Timber.d("ACTION_SEND - Extracted URL: $extractedUrl")
                extractedUrl
            } else {
                // Fallback to trying to parse the entire text as URI
                setAddressBarText(subject)
                // Cancel other operation as we won't open a tab here
                null
            }
        } else {
            null
        }
    } else {
        // Most likely Intent.ACTION_VIEW
        aIntent?.dataString
    }

    // I believe this is used to debounce
    val tabHashCode = aIntent?.extras?.getInt(INTENT_ORIGIN, 0) ?: 0
    Timber.d("onNewIntent - URL: $url, tabHashCode: $tabHashCode")
    if (tabHashCode != 0 && url != null) {
        Timber.d("onNewIntent - Loading URL in existing tab with hashCode: $tabHashCode")
        tabsManager.getTabForHashCode(tabHashCode)?.loadUrl(url)
    } else if (url != null) {

        // Define a lambda we can reuse below
        val createNewTab = {
            // Internal apex:// pages need their own initializer: handing the raw
            // scheme to the WebView shows ERR_UNKNOWN_URL_SCHEME.
            val initializer = if (url.isSpecialUrl()) {
                tabsManager.tabInitializerForSpecialUrl(url)
            } else {
                UrlInitializer(url)
            }
            tabsManager.newTab(initializer, true).iIntent = aIntent
            // Avoid showing two tabs when starting incognito mode
            if (aIncognitoStartup) {
                // Delete the default tab that was created at startup
                tabsManager.deleteTab(0)
            }
        }
        val uri = url.toUri()

        if (aIntent?.action != Intent.ACTION_WEB_SEARCH && uri.host != null) {

            // Will load defaults if domain does not exists yet
            val domainPreferences = DomainPreferences(app, uri.host!!)
            var action = domainPreferences.incomingUrlAction
            if (isIncognito() && action != IncomingUrlAction.BLOCK) {
                // In incognito mode we just open that tab unless blocked
                action = IncomingUrlAction.NEW_TAB
            }

            when (action) {
                IncomingUrlAction.NEW_TAB -> {
                    Timber.d("onNewIntent - Creating new tab as per domain settings: $url")
                    createNewTab()
                }

                IncomingUrlAction.BLOCK -> {
                    Timber.d("onNewIntent - Blocking URL as per domain settings: $url")
                    // Display snackbar to inform user
                    runOnUiThread {
                        val host = uri.host ?: "unknown"
                        val domain = host.topPrivateDomain ?: host
                        makeSnackbar(getString(R.string.message_blocked_domain, domain), Snackbar.LENGTH_LONG, if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM, ToastKind.WARNING)
                            .setAction(R.string.settings) {
                                showDomainSettings(domain)
                            }
                            .show()
                    }
                }

                IncomingUrlAction.ASK -> {
                    Timber.d("onNewIntent - Showing dialog for user to choose action: $url")
                    // Show dialog asking user what to do
                    runOnUiThread {
                        // Use String extension to extract effective TLD+1 (e.g., "example.com" from "www.example.com")
                        val host = uri.host ?: "unknown"
                        val domain = host.topPrivateDomain ?: host
                        MaterialAlertDialogBuilder(this)
                            .setTitle(getString(R.string.dialog_title_incoming_url, domain))
                            .setMessage(getString(R.string.dialog_message_incoming_url, subject, url))
                            .setPositiveButton(R.string.action_open) { _, _ ->
                                createNewTab()
                            }
                            .setNegativeButton(R.string.action_cancel, null)
                            .show()
                    }
                }
            }
        } else if (URLUtil.isFileUrl(url)) {
            Timber.d("onNewIntent - Creating new tab for file URL: $url")
            showBlockedLocalFileDialog {
                createNewTab()
            }
        } else {
            Timber.d("onNewIntent - Creating new tab for URL: $url")
            createNewTab()
        }
    }

    // TODO: Display something when URL is null?
}