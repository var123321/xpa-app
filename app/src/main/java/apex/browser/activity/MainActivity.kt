package apex.browser.activity

import android.content.Intent
import android.webkit.CookieManager
import dagger.hilt.android.AndroidEntryPoint
import io.reactivex.Completable
import javax.inject.Inject

/**
 * Not used in incognito mode
 */
@AndroidEntryPoint
class MainActivity : WebBrowserActivity() {


    public override fun updateCookiePreference(): Completable = Completable.fromAction {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(userPreferences.cookiesEnabled)
    }


    override fun onNewIntent(intent: Intent) =
        if (intent.action == INTENT_PANIC_TRIGGER) {
            // Same guard as the cold-start path: the trigger only asks, it never erases
            // on its own, and the intent is consumed so it cannot fire twice.
            setIntent(null)
            confirmPanicClean()
        } else {
            handleNewIntent(intent)
            super.onNewIntent(intent)
        }

    override fun updateHistory(title: String?, url: String) = addItemToHistory(title, url)

    override fun isIncognito() = false

}
