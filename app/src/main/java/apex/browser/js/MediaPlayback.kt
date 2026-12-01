package apex.browser.js

import com.anthonycr.mezzanine.FileStream

/**
 * Tracks whether the page is playing media, and whether that media is video (with its size) or
 * audio only.
 *
 * Two features depend on it:
 *  - picture-in-picture for an *inline* video, without the user having to go fullscreen first;
 *  - keeping audio alive in the background instead of pausing the WebView when the app is
 *    backgrounded.
 */
@FileStream("src/main/js/MediaPlayback.js")
interface MediaPlayback {
    fun provideJs(): String
}
