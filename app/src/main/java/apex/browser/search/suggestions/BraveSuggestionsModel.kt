package apex.browser.search.suggestions

import apex.browser.R
import apex.browser.constant.UTF8
import apex.browser.database.SearchSuggestion
import apex.browser.extensions.preferredLocale
import apex.browser.settings.preferences.UserPreferences
import android.app.Application
import io.reactivex.Single
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import org.json.JSONArray

/**
 * The search suggestions provider for the Brave search engine.
 *
 * `https://search.brave.com/api/suggest?q={query}` answers a flat JSON pair:
 * `["weath", ["weather", "weather radar", ...]]` — the first element is the
 * echoed query, the second the suggestion phrases.
 */
class BraveSuggestionsModel(
    okHttpClient: Single<OkHttpClient>,
    requestFactory: RequestFactory,
    application: Application,
    userPreferences: UserPreferences
) : BaseSuggestionsModel(okHttpClient, requestFactory, UTF8, application.preferredLocale, userPreferences) {

    private val searchSubtitle = application.getString(R.string.suggestion)

    override fun createQueryUrl(query: String, language: String): HttpUrl = HttpUrl.Builder()
        .scheme("https")
        .host("search.brave.com")
        .encodedPath("/api/suggest")
        .addEncodedQueryParameter("q", query)
        .build()

    @Throws(Exception::class)
    override fun parseResults(responseBody: ResponseBody): List<SearchSuggestion> {
        val array = JSONArray(responseBody.string())
        if (array.length() < 2) return emptyList()
        val phrases = array.optJSONArray(1) ?: return emptyList()
        return (0 until phrases.length())
            .mapNotNull { phrases.optString(it).takeIf(String::isNotBlank) }
            .map { SearchSuggestion("$searchSubtitle \"$it\"", it) }
    }
}
