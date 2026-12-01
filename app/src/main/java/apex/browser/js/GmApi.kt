package apex.browser.js

import com.anthonycr.mezzanine.FileStream

/**
 * The subset of the Greasemonkey / Tampermonkey API that userscripts actually rely on
 * (`GM_xmlhttpRequest`, `GM_setValue`/`GM_getValue`, `GM_addStyle`, `unsafeWindow`, ...).
 *
 * Injected before every userscript batch. Without it a Greasy Fork script dies on its first
 * `GM_` call with a ReferenceError, which the injection wrapper swallows — the script appears to
 * do nothing at all.
 *
 * The native half lives in [apex.browser.view.WebViewEx] as the `ApexGM` JavaScript interface.
 */
@FileStream("src/main/js/GmApi.js")
interface GmApi {
    fun provideJs(): String
}
