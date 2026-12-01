package apex.browser.ui.comet.model

import androidx.compose.runtime.Immutable

/**
 * Quick Access site item representation.
 */
@Immutable
data class QuickAccessSite(
    val id: String,
    val title: String,
    val url: String,
    val badgeLetter: String = title.take(1).uppercase(),
    val accentHex: String = "#7BBBFF"
)

/**
 * Quick Access collection category (Movies, Anime, Books, TV Shows, etc.).
 * Fully preserves Fulguris dataset integrity and naming conventions.
 */
@Immutable
data class QuickAccessCollection(
    val id: String,
    val name: String,
    val iconEmoji: String,
    val accentColorHex: String,
    val sites: List<QuickAccessSite>
)

/**
 * Adblocker shield metrics state mirror connected to [apex.browser.adblock.AdblockStats].
 */
@Immutable
data class AdblockShieldState(
    val isEnabled: Boolean = true,
    val adsBlockedCount: Long = 1842L,
    val trackersBlockedCount: Long = 629L,
    val bytesSavedFormatted: String = "18.4 MB"
)

/**
 * Search provider configuration matching Fulguris search engine models.
 */
@Immutable
data class SearchEngineItem(
    val id: String,
    val name: String,
    val domain: String,
    val queryTemplate: String
)

/**
 * Historical indexing / suggestion row.
 */
@Immutable
data class HistorySuggestionItem(
    val id: String,
    val title: String,
    val url: String,
    val isBookmark: Boolean = false,
    val timestampFormatted: String = ""
)

/**
 * Default datasets strictly preserving Fulguris / Apex collection structures.
 */
object CometDefaults {
    val SearchEngines = listOf(
        SearchEngineItem("google", "Google", "google.com", "https://www.google.com/search?q="),
        SearchEngineItem("duckduckgo", "DuckDuckGo", "duckduckgo.com", "https://duckduckgo.com/?q="),
        SearchEngineItem("brave", "Brave", "search.brave.com", "https://search.brave.com/search?q="),
        SearchEngineItem("perplexity", "Perplexity", "perplexity.ai", "https://www.perplexity.ai/search?q="),
        SearchEngineItem("bing", "Bing", "bing.com", "https://www.bing.com/search?q=")
    )

    val Collections = listOf(
        QuickAccessCollection(
            id = "movies",
            name = "Movies",
            iconEmoji = "🎬",
            accentColorHex = "#EA580C",
            sites = listOf(
                QuickAccessSite("m1", "IMDb", "https://www.imdb.com", "I", "#FFCC99"),
                QuickAccessSite("m2", "Letterboxd", "https://letterboxd.com", "L", "#99FFCC"),
                QuickAccessSite("m3", "Rotten Tomatoes", "https://www.rottentomatoes.com", "R", "#F5F28E"),
                QuickAccessSite("m4", "TMDB", "https://www.themoviedb.org", "T", "#7BBBFF"),
                QuickAccessSite("m5", "JustWatch", "https://www.justwatch.com", "J", "#FFD9EC"),
                QuickAccessSite("m6", "MUBI", "https://mubi.com", "M", "#E8E4F5")
            )
        ),
        QuickAccessCollection(
            id = "anime",
            name = "Anime",
            iconEmoji = "🌸",
            accentColorHex = "#0284C7",
            sites = listOf(
                QuickAccessSite("a1", "MyAnimeList", "https://myanimelist.net", "M", "#7BBBFF"),
                QuickAccessSite("a2", "AniList", "https://anilist.co", "A", "#99FFCC"),
                QuickAccessSite("a3", "Crunchyroll", "https://www.crunchyroll.com", "C", "#FFCC99"),
                QuickAccessSite("a4", "HIDIVE", "https://www.hidive.com", "H", "#D6E6FF"),
                QuickAccessSite("a5", "Anime-Planet", "https://www.anime-planet.com", "P", "#FFD9EC"),
                QuickAccessSite("a6", "Kitsu", "https://kitsu.io", "K", "#F5F28E")
            )
        ),
        QuickAccessCollection(
            id = "books",
            name = "Books",
            iconEmoji = "📚",
            accentColorHex = "#166534",
            sites = listOf(
                QuickAccessSite("b1", "Goodreads", "https://www.goodreads.com", "G", "#F5F28E"),
                QuickAccessSite("b2", "StoryGraph", "https://app.thestorygraph.com", "S", "#7BBBFF"),
                QuickAccessSite("b3", "Open Library", "https://openlibrary.org", "O", "#FFCC99"),
                QuickAccessSite("b4", "Google Books", "https://books.google.com", "B", "#CFF5E2"),
                QuickAccessSite("b5", "LibraryThing", "https://www.librarything.com", "L", "#FFD9EC"),
                QuickAccessSite("b6", "BookBub", "https://www.bookbub.com", "B", "#D6E6FF")
            )
        ),
        QuickAccessCollection(
            id = "tv",
            name = "TV shows",
            iconEmoji = "📺",
            accentColorHex = "#D97706",
            sites = listOf(
                QuickAccessSite("t1", "Netflix", "https://www.netflix.com", "N", "#FF99CC"),
                QuickAccessSite("t2", "TVmaze", "https://www.tvmaze.com", "T", "#CFF5E2"),
                QuickAccessSite("t3", "Trakt", "https://trakt.tv", "T", "#FFCC99"),
                QuickAccessSite("t4", "Hulu", "https://www.hulu.com", "H", "#99FFCC"),
                QuickAccessSite("t5", "Plex", "https://www.plex.tv", "P", "#F5F28E"),
                QuickAccessSite("t6", "Reelgood", "https://reelgood.com", "R", "#7BBBFF")
            )
        )
    )

    val RecentHistory = listOf(
        HistorySuggestionItem("h1", "GitHub - Slion / Fulguris", "github.com/Slion/Fulguris", isBookmark = true, "10m ago"),
        HistorySuggestionItem("h2", "Kotlin Coroutines & High Performance Compose", "kotlinlang.org/docs/coroutines-overview.html", isBookmark = false, "1h ago"),
        HistorySuggestionItem("h3", "Android Developers - Hardware Accelerated Rendering", "developer.android.com/guide/topics/graphics/hardware-accel", isBookmark = false, "3h ago"),
        HistorySuggestionItem("h4", "Vulnerability Research & Tracker Adblocking Engine", "easylist.to", isBookmark = true, "Yesterday")
    )
}
