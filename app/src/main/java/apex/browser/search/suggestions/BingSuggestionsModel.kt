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
 * The search suggestions provider for the Bing search engine.
 *
 * `https://api.bing.com/osjson.aspx?query={query}` answers the classic
 * OpenSearch JSON pair: `["weath", ["weather", "weather radar", ...]]`.
 */
class BingSuggestionsModel(
    okHttpClient: Single<OkHttpClient>,
    requestFactory: RequestFactory,
    application: Application,
    userPreferences: UserPreferences
) : BaseSuggestionsModel(okHttpClient, requestFactory, UTF8, application.preferredLocale, userPreferences) {

    private val searchSubtitle = application.getString(R.string.suggestion)

    override fun createQueryUrl(query: String, language: String): HttpUrl = HttpUrl.Builder()
        .scheme("https")
        .host("api.bing.com")
        .encodedPath("/osjson.aspx")
        .addEncodedQueryParameter("query", query)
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
