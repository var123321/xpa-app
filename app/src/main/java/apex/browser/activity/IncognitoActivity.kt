package apex.browser.activity

import apex.browser.AccentTheme
import apex.browser.AppTheme
import apex.browser.Capabilities
import apex.browser.isSupported
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.webkit.CookieManager
import dagger.hilt.android.AndroidEntryPoint
import io.reactivex.Completable
import javax.inject.Inject

@AndroidEntryPoint
class IncognitoActivity : WebBrowserActivity() {

    override fun provideThemeOverride(): AppTheme =
        AppTheme.BLACK

    override fun provideAccentThemeOverride(): AccentTheme =
        AccentTheme.PINK

    /**
     *
     */
    public override fun updateCookiePreference(): Completable = Completable.fromAction {
        val cookieManager = CookieManager.getInstance()
        if (Capabilities.FULL_INCOGNITO.isSupported) {
            cookieManager.setAcceptCookie(userPreferences.cookiesEnabled)
        } else {
            cookieManager.setAcceptCookie(userPreferences.incognitoCookiesEnabled)
        }
    }

    /**
     *
     */
    override fun onNewIntent(intent: Intent) {
        if (intent.action == ACTION_CLOSE_ALL_INCOGNITO) {
            closeBrowser()
            return
        }
        handleNewIntent(intent)
        super.onNewIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (intent?.action == ACTION_CLOSE_ALL_INCOGNITO) {
            super.onCreate(savedInstanceState)
            closeBrowser()
            return
        }
        // Prevent screenshots and screen recordings
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
    }

    @Suppress("RedundantOverride")
    override fun onPause() = super.onPause() // saveOpenTabs();

    override fun updateHistory(title: String?, url: String) = Unit // addItemToHistory(title, url)

    override fun isIncognito() = true


    companion object {
        const val ACTION_CLOSE_ALL_INCOGNITO = "apex.browser.action.CLOSE_ALL_INCOGNITO"

        /**
         * Creates the intent with which to launch the activity. Adds the reorder to front flag.
         */
        fun createIntent(context: Context, uri: Uri? = null) = Intent(context, IncognitoActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            data = uri
        }
    }
}
