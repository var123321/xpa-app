package apex.browser.ui.ios.search

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * One engine in the search screen's chip row.
 *
 * [logoDomain] is the site whose *mark* is shown: real brand icons are fetched from it
 * (square, 128px, cached by Coil) instead of the bundled wordmark PNGs in `assets/`,
 * which are wide logos that turned into an unreadable speck in a 18dp slot — and
 * instead of the emoji this row used to print, which looked nothing like the brands.
 * When the mark cannot be loaded the engine's initial is drawn instead, so a chip is
 * never an empty hole (offline, first frame).
 */
data class SearchEngineItem(
    val id: String,
    val name: String,
    val queryUrl: String,
    val logoDomain: String,
    val prefChoice: Int = 1,
    val brandColorHex: Long = 0xFF4285F4
) {

    /** Initial painted behind the mark as the offline/first-frame fallback. */
    val markLetter: String get() = name.take(1).uppercase()

    /** Square brand mark. Same favicon service the rest of this screen already uses. */
    val logoUrl: String get() = "https://www.google.com/s2/favicons?domain=$logoDomain&sz=128"
}

val DEFAULT_SEARCH_ENGINES = listOf(
    SearchEngineItem("brave", "Brave", "https://search.brave.com/search?q=", "brave.com", prefChoice = 5, brandColorHex = 0xFFFB542B),
    SearchEngineItem("google", "Google", "https://www.google.com/search?q=", "google.com", prefChoice = 1, brandColorHex = 0xFF4285F4),
    SearchEngineItem("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=", "duckduckgo.com", prefChoice = 6, brandColorHex = 0xFFDE5833),
    SearchEngineItem("bing", "Bing", "https://www.bing.com/search?q=", "bing.com", prefChoice = 4, brandColorHex = 0xFF008373),
    SearchEngineItem("perplexity", "Perplexity", "https://www.perplexity.ai/search?q=", "perplexity.ai", prefChoice = 22, brandColorHex = 0xFF20B2AA),
    SearchEngineItem("wikipedia", "Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search=", "wikipedia.org", prefChoice = -1, brandColorHex = 0xFF636466),
    SearchEngineItem("ecosia", "Ecosia", "https://www.ecosia.org/search?q=", "ecosia.org", prefChoice = 10, brandColorHex = 0xFF00A551)
)

data class ResolvedInput(
    val url: String,
    val isSearch: Boolean
)

data class HistoryItem(
    val url: String,
    val title: String,
    val at: Long = System.currentTimeMillis(),
    val blocked: Boolean = false
)

object SearchLogic {

    /** "https://www.Example.com/#top" → "example.com" */
    fun normalizeUrl(u: String): String {
        return u.trim()
            .lowercase()
            .replace(Regex("^https?://"), "")
            .replace(Regex("^www\\."), "")
            .replace(Regex("#.*$"), "")
            .replace(Regex("/+$"), "")
    }

    /** Extracts normalized host from URL */
    fun hostOf(u: String): String {
        return normalizeUrl(u).split(Regex("[/?#]"))[0]
    }

    fun safeDecode(s: String): String {
        return try {
            URLDecoder.decode(s, "UTF-8")
        } catch (_: Exception) {
            s
        }
    }

    /** Is this input an address (not a search)? */
    fun isUrlInput(raw: String): Boolean {
        val v = raw.trim()
        if (v.isEmpty() || Regex("\\s").containsMatchIn(v)) return false
        if (Regex("^(https?://|about:|file:|chrome:)", RegexOption.IGNORE_CASE).containsMatchIn(v)) return true
        if (Regex("^localhost(:\\d+)?([/?#]\\S*)?$", RegexOption.IGNORE_CASE).containsMatchIn(v)) return true
        if (Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?([/?#]\\S*)?$").containsMatchIn(v)) return true
        return Regex("^([a-z0-9-]+\\.)+[a-z]{2,}(:\\d+)?([/?#]\\S*)?$", RegexOption.IGNORE_CASE).containsMatchIn(v)
    }

    /** Input → ready-to-load URL. Searches are encoded exactly once, never quoted. */
    fun resolveInput(raw: String, engineUrl: String): ResolvedInput {
        val v = raw.trim()
        if (isUrlInput(v)) {
            val url = if (Regex("^[a-z]+:", RegexOption.IGNORE_CASE).containsMatchIn(v)) v else "https://$v"
            return ResolvedInput(url, isSearch = false)
        }
        val encoded = try {
            URLEncoder.encode(v, "UTF-8")
        } catch (_: Exception) {
            v
        }
        return ResolvedInput(engineUrl + encoded, isSearch = true)
    }

    /** What the field shows for a page URL: the query on search pages, else the decoded URL. */
    fun displayFromUrl(url: String): String {
        try {
            val uri = URI(url)
            val host = (uri.host ?: "").replace(Regex("^www\\."), "")
            val query = uri.query ?: ""

            fun getParam(paramName: String): String? {
                val pairs = query.split('&')
                for (pair in pairs) {
                    val idx = pair.indexOf('=')
                    if (idx > 0) {
                        val key = pair.substring(0, idx)
                        if (key.equals(paramName, ignoreCase = true)) {
                            return safeDecode(pair.substring(idx + 1))
                        }
                    }
                }
                return null
            }

            val q = when {
                Regex("(^|\\.)youtube\\.com$").containsMatchIn(host) -> getParam("search_query")
                Regex("(^|\\.)wikipedia\\.org$").containsMatchIn(host) -> getParam("search")
                Regex("(^|\\.)(google\\.[a-z.]+|bing\\.com|duckduckgo\\.com|search\\.brave\\.com)$").containsMatchIn(host) -> getParam("q")
                else -> null
            }
            if (!q.isNullOrBlank()) return q
        } catch (_: Exception) {
            /* not a full URL */
        }
        return safeDecode(url)
    }

    /** No blocked/error pages, no junk, no duplicates — newest first. */
    fun cleanHistory(items: List<HistoryItem>): List<HistoryItem> {
        val seen = mutableSetOf<String>()
        val out = mutableListOf<HistoryItem>()
        items.sortedByDescending { it.at }.forEach { h ->
            if (h.blocked) return@forEach
            if (Regex("request blocked|blocked by|page not found|^err_|net::err", RegexOption.IGNORE_CASE).containsMatchIn(h.title)) return@forEach
            if (Regex("^search\\s+[\"“”']?https?:", RegexOption.IGNORE_CASE).containsMatchIn(h.title)) return@forEach
            if (Regex("^about:blank", RegexOption.IGNORE_CASE).containsMatchIn(h.url)) return@forEach
            val key = normalizeUrl(h.url)
            if (key.isEmpty() || seen.contains(key)) return@forEach
            seen.add(key)
            out.add(h)
        }
        return out
    }

    fun addToHistory(list: List<HistoryItem>, item: HistoryItem): List<HistoryItem> {
        val mutable = list.toMutableList()
        mutable.add(0, item)
        return cleanHistory(mutable).take(200)
    }
}
