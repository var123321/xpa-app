// Force recompilation for homepage template update v12 (Community Packs 2.0 with Supabase and 3 creation sources)
package apex.browser.html.homepage

import com.anthonycr.mezzanine.FileStream

/**
 * The store for the homepage HTML.
 */
@FileStream("src/main/html/homepage.html")
interface HomePageReader {

    fun provideHtml(): String

}
