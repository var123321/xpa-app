// Force recompilation for homepage template update v9
package apex.browser.html.homepage

import com.anthonycr.mezzanine.FileStream

/**
 * The store for the homepage HTML.
 */
@FileStream("src/main/html/homepage.html")
interface HomePageReader {

    fun provideHtml(): String

}