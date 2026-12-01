package apex.browser.search

import apex.browser.di.SuggestionsClient
import apex.browser.settings.preferences.UserPreferences
import android.app.Application
import dagger.Reusable
import apex.browser.search.engine.AskSearch
import apex.browser.search.engine.BaiduSearch
import apex.browser.search.engine.BaseSearchEngine
import apex.browser.search.engine.BingSearch
import apex.browser.search.engine.BraveSearch
import apex.browser.search.engine.CustomSearch
import apex.browser.search.engine.DuckLiteNoJSSearch
import apex.browser.search.engine.DuckLiteSearch
import apex.browser.search.engine.DuckNoJSSearch
import apex.browser.search.engine.DuckSearch
import apex.browser.search.engine.EcosiaSearch
import apex.browser.search.engine.EkoruSearch
import apex.browser.search.engine.GoogleSearch
import apex.browser.search.engine.MojeekSearch
import apex.browser.search.engine.NaverSearch
import apex.browser.search.engine.PerplexitySearch
import apex.browser.search.engine.QwantLiteSearch
import apex.browser.search.engine.QwantSearch
import apex.browser.search.engine.SearxSearch
import apex.browser.search.engine.StartPageMobileSearch
import apex.browser.search.engine.StartPageSearch
import apex.browser.search.engine.YahooNoJSSearch
import apex.browser.search.engine.YahooSearch
import apex.browser.search.engine.YandexSearch
import apex.browser.search.suggestions.BaiduSuggestionsModel
import apex.browser.search.suggestions.BingSuggestionsModel
import apex.browser.search.suggestions.BraveSuggestionsModel
import apex.browser.search.suggestions.DuckSuggestionsModel
import apex.browser.search.suggestions.GoogleSuggestionsModel
import apex.browser.search.suggestions.NaverSuggestionsModel
import apex.browser.search.suggestions.NoOpSuggestionsRepository
import apex.browser.search.suggestions.RequestFactory
import apex.browser.search.suggestions.SuggestionsRepository
import io.reactivex.Single
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * The model that provides the search engine based
 * on the user's preference.
 */
@Reusable
class SearchEngineProvider @Inject constructor(
    private val userPreferences: UserPreferences,
    @SuggestionsClient private val okHttpClient: Single<OkHttpClient>,
    private val requestFactory: RequestFactory,
    private val application: Application
) {

    /**
     * Provide the [SuggestionsRepository] that maps to the user's current search
     * engine: engines with a public autosuggest endpoint suggest from themselves
     * (Google, DuckDuckGo, Brave, Bing, Baidu, Naver), so the typed suggestions
     * follow the engine picked on the search screen. Engines without a public
     * endpoint (Perplexity guards its autosuggest behind its SPA session; custom
     * and long-tail engines have no known endpoint) fall back to the user's
     * chosen "Search suggestions" provider. An explicit Off preference always
     * wins — following the engine must not resurrect suggestions the user disabled.
     */
    fun provideSearchSuggestions(): SuggestionsRepository {
        if (userPreferences.searchSuggestionChoice == Suggestions.NONE.index) {
            return NoOpSuggestionsRepository()
        }
        return engineSuggestions(provideSearchEngine())
            ?: when (userPreferences.searchSuggestionChoice) {
                1 -> GoogleSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
                2 -> DuckSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
                3 -> BaiduSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
                4 -> NaverSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
                else -> GoogleSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
            }
    }

    /** The suggestions model native to [engine], or null when none exists. */
    private fun engineSuggestions(engine: BaseSearchEngine): SuggestionsRepository? = when (engine) {
        is GoogleSearch -> GoogleSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
        is DuckSearch, is DuckNoJSSearch, is DuckLiteSearch, is DuckLiteNoJSSearch ->
            DuckSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
        is BraveSearch -> BraveSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
        is BingSearch -> BingSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
        is BaiduSearch -> BaiduSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
        is NaverSearch -> NaverSuggestionsModel(okHttpClient, requestFactory, application, userPreferences)
        else -> null
    }

    /**
     * Provide the [BaseSearchEngine] that maps to the user's current preference.
     */
    fun provideSearchEngine(): BaseSearchEngine =
        when (userPreferences.searchChoice) {
            0 -> CustomSearch(userPreferences.searchUrl, userPreferences)
            1 -> GoogleSearch()
            2 -> AskSearch()
            3 -> BaiduSearch()
            4 -> BingSearch()
            5 -> BraveSearch()
            6 -> DuckSearch()
            7 -> DuckNoJSSearch()
            8 -> DuckLiteSearch()
            9 -> DuckLiteNoJSSearch()
            10 -> EcosiaSearch()
            11 -> EkoruSearch()
            12 -> MojeekSearch()
            13 -> NaverSearch()
            14 -> QwantSearch()
            15 -> QwantLiteSearch()
            16 -> SearxSearch()
            17 -> StartPageSearch()
            18 -> StartPageMobileSearch()
            19 -> YahooSearch()
            20 -> YahooNoJSSearch()
            21 -> YandexSearch()
            22 -> PerplexitySearch()
            else -> GoogleSearch()
        }

    /**
     * Return the serializable index of of the provided [BaseSearchEngine].
     */
    fun mapSearchEngineToPreferenceIndex(searchEngine: BaseSearchEngine): Int =
        when (searchEngine) {
            is CustomSearch -> 0
            is GoogleSearch -> 1
            is AskSearch -> 2
            is BaiduSearch -> 3
            is BingSearch -> 4
            is BraveSearch -> 5
            is DuckSearch -> 6
            is DuckNoJSSearch -> 7
            is DuckLiteSearch -> 8
            is DuckLiteNoJSSearch -> 9
            is EcosiaSearch -> 10
            is EkoruSearch -> 11
            is MojeekSearch -> 12
            is NaverSearch -> 13
            is QwantSearch -> 14
            is QwantLiteSearch -> 15
            is SearxSearch -> 16
            is StartPageSearch -> 17
            is StartPageMobileSearch -> 18
            is YahooSearch -> 19
            is YahooNoJSSearch -> 20
            is YandexSearch -> 21
            is PerplexitySearch -> 22
            else -> throw UnsupportedOperationException("Unknown search engine provided: " + searchEngine.javaClass)
        }

    /**
     * Provide a list of all supported search engines.
     */
    fun provideAllSearchEngines(): List<BaseSearchEngine> = listOf(
        CustomSearch(userPreferences.searchUrl, userPreferences),
        GoogleSearch(),
        AskSearch(),
        BaiduSearch(),
        BingSearch(),
        BraveSearch(),
        DuckSearch(),
        DuckNoJSSearch(),
        DuckLiteSearch(),
        DuckLiteNoJSSearch(),
        EcosiaSearch(),
        EkoruSearch(),
        MojeekSearch(),
        NaverSearch(),
        QwantSearch(),
        QwantLiteSearch(),
        SearxSearch(),
        StartPageSearch(),
        StartPageMobileSearch(),
        YahooSearch(),
        YahooNoJSSearch(),
        YandexSearch(),
        PerplexitySearch()
    )

}
