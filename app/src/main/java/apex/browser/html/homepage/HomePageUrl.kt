package apex.browser.html.homepage

import java.io.File
import java.net.URI

/**
 * Exact matching between a page URL and the generated homepage file.
 *
 * The console bridge from the homepage to native code used to compare the URL
 * suffix (`endsWith("/homepage.html")`), which any website can satisfy by
 * serving a page with that name. Compare the canonical file path instead.
 */
object HomePageUrl {

    fun matches(url: String?, homePage: File): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = URI(url)
            uri.scheme.equals("file", ignoreCase = true) &&
                uri.path != null &&
                File(uri.path).canonicalPath == homePage.canonicalPath
        } catch (e: Exception) {
            false
        }
    }
}
