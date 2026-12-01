package apex.browser.ui

import android.content.Context
import apex.browser.R
import apex.browser.enums.HeaderInfo
import com.nhaarman.mockito_kotlin.mock
import com.nhaarman.mockito_kotlin.whenever
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for [ToolbarLabel] — what the address bar shows for each [HeaderInfo] mode.
 *
 * This mapping used to be a private method on the 7k-line activity, so it was only reachable by
 * running the whole browser. The interesting rules are ordering rules: while a page loads the URL
 * always wins, and the expensive callbacks (homepage test, session name) are only consulted for the
 * modes that need them.
 */
class ToolbarLabelTest {

    private val context: Context = mock()
    private var homePageChecks = 0
    private var sessionLookups = 0

    @Before
    fun stubStrings() {
        whenever(context.getString(R.string.app_name)).thenReturn("Apex Browser")
        whenever(context.getString(R.string.untitled)).thenReturn("Untitled")
    }

    private fun resolve(
        info: HeaderInfo,
        url: String = "https://www.example.com/page",
        title: String = "Example",
        isLoading: Boolean = false,
        homePage: Boolean = false
    ): String = ToolbarLabel.resolve(
        context,
        info,
        url,
        title,
        isLoading,
        { homePageChecks++; homePage },
        { sessionLookups++; "Session 3" }
    )

    @Test
    fun urlModeShowsTheFullUrl() {
        assertEquals("https://www.example.com/page", resolve(HeaderInfo.Url))
        assertEquals("about:blank", resolve(HeaderInfo.Url, url = "about:blank"))
    }

    @Test
    fun shortUrlModeDropsTheProtocolAndWww() {
        assertEquals("example.com/page", resolve(HeaderInfo.ShortUrl))
        assertEquals("example.org", resolve(HeaderInfo.ShortUrl, url = "http://example.org"))
    }

    @Test
    fun domainModeKeepsOnlyTheHost() {
        assertEquals("example.com", resolve(HeaderInfo.Domain))
        assertEquals(
            "example.com",
            resolve(HeaderInfo.Domain, url = "https://www.example.com/a/b?c=d#e")
        )
    }

    @Test
    fun titleModeShowsThePageTitle() {
        assertEquals("Example", resolve(HeaderInfo.Title))
    }

    @Test
    fun titleModeFallsBackForBlankTitles() {
        assertEquals("Untitled", resolve(HeaderInfo.Title, title = ""))
        assertEquals("Untitled", resolve(HeaderInfo.Title, title = "   \t"))
    }

    @Test
    fun titleModeShowsTheAppNameOnTheHomePage() {
        // The homepage's HTML title is long enough to clip mid-word in the field.
        assertEquals("Apex Browser", resolve(HeaderInfo.Title, title = "A very long homepage title", homePage = true))
    }

    @Test
    fun sessionModeShowsTheSessionName() {
        assertEquals("Session 3", resolve(HeaderInfo.Session))
    }

    @Test
    fun appNameModeIgnoresTheTab() {
        assertEquals("Apex Browser", resolve(HeaderInfo.AppName))
    }

    @Test
    fun loadingAlwaysShowsTheUrl() {
        for (info in HeaderInfo.values()) {
            assertEquals(
                "while loading, $info must show the URL",
                "https://www.example.com/page",
                resolve(info, isLoading = true)
            )
        }
    }

    @Test
    fun loadingDoesNotConsultTheExpensiveCallbacks() {
        for (info in HeaderInfo.values()) {
            resolve(info, isLoading = true)
        }
        assertEquals(0, homePageChecks)
        assertEquals(0, sessionLookups)
    }

    @Test
    fun onlyTheModesThatNeedACallbackPayForIt() {
        resolve(HeaderInfo.Url)
        resolve(HeaderInfo.ShortUrl)
        resolve(HeaderInfo.Domain)
        resolve(HeaderInfo.AppName)
        assertEquals("the homepage test is a Title-only cost", 0, homePageChecks)
        assertEquals("the session store is a Session-only cost", 0, sessionLookups)

        resolve(HeaderInfo.Title)
        assertEquals(1, homePageChecks)
        resolve(HeaderInfo.Session)
        assertEquals(1, sessionLookups)
    }

    @Test
    fun fallbackIsTheAppName() {
        assertEquals("Apex Browser", ToolbarLabel.fallback(context))
    }
}