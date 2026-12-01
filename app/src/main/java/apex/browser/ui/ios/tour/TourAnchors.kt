package apex.browser.ui.ios.tour

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

/**
 * Where the three things the first-run tour points at actually are.
 *
 * The bottom bar is Compose, so the tour cannot look its targets up as Views. Instead
 * [apex.browser.ui.ios.toolbar.BottomToolbar] reports each control's window bounds here
 * as it lays out, and the overlay reads them back. They are mutable Compose state, so the
 * overlay recomposes the moment the bar moves (rotation, the bar collapsing on scroll,
 * the page taking focus).
 */
object TourAnchors {

    /** The address pill — tap to type a URL or a search. */
    var address by mutableStateOf<Rect?>(null)

    /** The tabs button, rightmost in the bar. */
    var tabs by mutableStateOf<Rect?>(null)

    /** The bolt, which opens the menu sheet. */
    var menu by mutableStateOf<Rect?>(null)

    /** True once every target has been measured at least once. */
    fun ready(): Boolean = address != null && tabs != null && menu != null
}
