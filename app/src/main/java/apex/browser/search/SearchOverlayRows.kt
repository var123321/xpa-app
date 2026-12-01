/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Apex/blob/main/LICENSE.CPAL-1.0
 *
 * The Original Code is Apex.
 * All Rights Reserved.
 */

package apex.browser.search

import apex.browser.database.WebPage

/**
 * One line of the full-screen search overlay's result list (spec §5).
 *
 * While typing there are no section headers — one flat card of at most six rows,
 * best match nearest the bar:
 *   1. Go to address (only when the input is a URL)
 *   2. Search with the picked engine (only when it is not a URL)
 *   3. Matching quick-access sites (bookmarks), max 2
 *   4. Matching history entries, max 3
 *   5. Matching recent searches, max 2
 */
sealed class SearchOverlayRow {

    /** Stable identity for DiffUtil. */
    abstract val id: String

    /** Primary text; the part matching [highlightQuery] gets a mint background. */
    abstract val title: String

    /** Secondary text (e.g. "Go to website", "Search Google", the domain). */
    abstract val subtitle: String

    /** What the ↖ fill button inserts into the field without opening. */
    abstract val fillValue: String

    /** The typed query to highlight inside [title], or null for none. */
    abstract val highlightQuery: String?

    /**
     * A glyph row: "Go to address", "Search …" or a recent search.
     *
     * @param value what tapping the row opens: an address, or the text to run
     *   through the engine when [runAsSearch] is true
     */
    data class Action(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val fillValue: String,
        override val highlightQuery: String? = null,
        val value: String,
        val iconRes: Int,
        val runAsSearch: Boolean
    ) : SearchOverlayRow()

    /**
     * A bookmark or history entry with a real favicon.
     *
     * @param isHistory only history rows offer long-press → "Remove from history"
     */
    /**
     * A group label above a run of related rows: "Open website", "Search the web",
     * "Saved sites", "History". A header is dropped when its group has no rows, so
     * the list never shows an empty section.
     */
    data class Header(
        val group: String,
        override val title: String
    ) : SearchOverlayRow() {
        override val id: String get() = "header:$group"
        override val subtitle: String get() = ""
        override val fillValue: String get() = ""
        override val highlightQuery: String? get() = null
    }

    data class Site(
        val page: WebPage,
        val isHistory: Boolean,
        override val title: String = page.title,
        override val subtitle: String = page.url,
        override val fillValue: String = page.url,
        override val highlightQuery: String? = null
    ) : SearchOverlayRow() {
        override val id: String get() = "site:${page.url}"
    }
}
