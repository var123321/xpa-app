package apex.browser.html.homepage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomePageUrlTest {

    private val homePage = File("build/tmp/homepage-test/homepage.html").absoluteFile

    @Test
    fun matchesTheGeneratedFileUrl() {
        assertTrue(HomePageUrl.matches(homePage.toURI().toString(), homePage))
    }

    @Test
    fun rejectsAWebPageWithTheSameName() {
        assertFalse(HomePageUrl.matches("https://example.com/homepage.html", homePage))
    }

    @Test
    fun rejectsADifferentFileWithTheSameName() {
        val other = File("build/tmp/other/homepage.html").absoluteFile
        assertFalse(HomePageUrl.matches(other.toURI().toString(), homePage))
    }

    @Test
    fun rejectsBlankUrls() {
        assertFalse(HomePageUrl.matches(null, homePage))
        assertFalse(HomePageUrl.matches("", homePage))
    }
}
