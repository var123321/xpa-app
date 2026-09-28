/*
 * Copyright © 2020-2021 Jamal Rothfuchs
 * Copyright © 2020-2021 Stéphane Lenclud
 * Copyright © 2015 Anthony Restaino
 */

package apex.browser.html.incognito

import com.anthonycr.mezzanine.FileStream

/**
 * The store for the incognito HTML.
 */
@FileStream("src/main/html/private.html")
interface IncognitoPageReader {

    fun provideHtml(): String

}