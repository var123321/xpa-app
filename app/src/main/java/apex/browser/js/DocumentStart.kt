package apex.browser.js

import com.anthonycr.mezzanine.FileStream

/**
 * Runner for installed `@run-at document-start` userscripts.
 *
 * Registered through `WebViewCompat.addDocumentStartJavaScript()`, the only way to reach a page
 * before it starts parsing. The script body is a JSON array of
 * `{ name, code, match[], include[], exclude[] }`, substituted for the `__APEX_SCRIPTS__`
 * placeholder by [apex.browser.userscript.UserScriptManager].
 */
@FileStream("src/main/js/DocumentStart.js")
interface DocumentStart {
    fun provideJs(): String
}
