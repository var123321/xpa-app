package apex.browser.ui

import android.content.Context
import apex.browser.R
import apex.browser.enums.HeaderInfo
import apex.browser.utils.Utils

/**
 * Resolves what the address bar (and the task description) shows for a given [HeaderInfo] mode.
 *
 * This used to be a private method on the activity, which made a pure string mapping depend on a
 * 7k-line class, a data-binding instance and the tab manager. It is now a function of the tab's
 * state only, so it can be read - and tested - without a running browser.
 */
object ToolbarLabel {

    /**
     * @param isLoading while a page loads the bar shows the URL, whatever [info] asks for
     * @param isHomePage true when the tab shows the app's own homepage, whose HTML title is
     *   longer than the address field and used to clip mid-word
     * @param sessionName only called for [HeaderInfo.Session] - the session store is not free
     */
    fun resolve(
        context: Context,
        info: HeaderInfo,
        url: String,
        title: String,
        isLoading: Boolean,
        isHomePage: () -> Boolean,
        sessionName: () -> String
    ): String {
        if (isLoading) return url
        return when (info) {
            HeaderInfo.Url -> url
            HeaderInfo.ShortUrl -> Utils.trimmedProtocolFromURL(url)
            HeaderInfo.Domain -> Utils.getDisplayDomainName(url)
            HeaderInfo.Title ->
                if (isHomePage()) context.getString(R.string.app_name)
                else title.ifBlank { context.getString(R.string.untitled) }
            HeaderInfo.Session -> sessionName()
            HeaderInfo.AppName -> context.getString(R.string.app_name)
        }
    }

    /** The label used when there is no tab at all. */
    fun fallback(context: Context): String = context.getString(R.string.app_name)
}