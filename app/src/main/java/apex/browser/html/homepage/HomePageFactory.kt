package apex.browser.html.homepage

import apex.browser.App
import apex.browser.R
import apex.browser.constant.FILE
import apex.browser.constant.UTF8
import apex.browser.html.HtmlPageFactory
import apex.browser.search.SearchEngineProvider
import apex.browser.settings.preferences.UserPreferences
import apex.browser.utils.ThemeUtils
import apex.browser.utils.htmlColor
import android.app.Application
import dagger.Reusable
import apex.browser.html.jsoup.andBuild
import apex.browser.html.jsoup.body
import apex.browser.html.jsoup.charset
import apex.browser.html.jsoup.id
import apex.browser.html.jsoup.parse
import apex.browser.html.jsoup.tag
import io.reactivex.Single
import java.io.File
import java.io.FileWriter
import javax.inject.Inject

/**
 * A factory for the home page.
 */
@Reusable
class HomePageFactory @Inject constructor(
    private val application: Application,
    private val searchEngineProvider: SearchEngineProvider,
    private val homePageReader: HomePageReader,
    private var userPreferences: UserPreferences
) : HtmlPageFactory {

    override fun buildPage(): Single<String> = Single
        .just(searchEngineProvider.provideSearchEngine())
        .map { (iconUrl, queryUrl, _) ->
	    App.setLocale() // Make sure locale is set as user specified
            val imageSrc = if (userPreferences.searchChoice == 0) userPreferences.imageUrlString else iconUrl
            val baseUrlSafe = queryUrl.replace("&", "\\u0026")
            homePageReader.provideHtml()
                .replace("\${TITLE}", application.getString(R.string.home))
                // Only \${backgroundColor} is still referenced by
                // the template (the meta theme-color tag). These four were
                // substituted but unused, so their colour lookups were pure
                // overhead on every rebuild:/n                //   searchBarColor, searchBarTextColor, borderColor, accent
                .replace("\${backgroundColor}", htmlColor(ThemeUtils.getSurfaceColor(App.currentContext())))
                .replace("\${search}", application.getString(R.string.search_homepage))
                .replace("\${IMAGE}", imageSrc)
                .replace("\${BASE_URL}", baseUrlSafe)
        }
        .map { content -> Pair(createHomePage(), content) }
        .doOnSuccess { (page, content) ->
            FileWriter(page, false).use {
                it.write(content)
            }
        }
        .map { (page, _) -> "$FILE$page" }

    /**
     * Create the home page file.
     */
    fun createHomePage() = File(application.filesDir, FILENAME)

    /**
     * True only when [url] is the generated homepage file itself, not merely a
     * page whose name happens to end with `homepage.html`.
     */
    fun isHomePageUrl(url: String?): Boolean = HomePageUrl.matches(url, createHomePage())

    companion object {

        const val FILENAME = "homepage.html"

    }

}
