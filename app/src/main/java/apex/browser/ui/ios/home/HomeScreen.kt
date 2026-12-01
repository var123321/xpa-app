package apex.browser.ui.ios.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import apex.browser.ui.ios.toast.ApexSnackbarHost
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import apex.browser.adblock.AdblockStats
import apex.browser.settings.preferences.UserPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.R
import apex.browser.ui.TouchTarget
import apex.browser.ui.ios.character.BuddyCharacter
import apex.browser.ui.ios.character.BuddyState
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import coil.compose.AsyncImage
import com.slapps.cupertino.CupertinoSwitch
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Immutable
data class QuickAccessSite(
    val title: String,
    val url: String,
    val domain: String,
    val brandColor: Color,
    val iconUrl: String? = null
)

/**
 * A Speed Dial group.
 *
 * [sites] is an immutable [List] on purpose: a `MutableList` inside a `data` class makes the
 * instance compare equal after an in-place edit, which both hides the change from Compose
 * (no recomposition) and from the auto-save effect (same key, no write) — so renaming a tile,
 * editing its URL or deleting one was silently lost on the next launch. Edits now produce a
 * new instance through [copy], which Compose and the persistence key can both observe.
 */
@Immutable
data class SiteGroup(
    val id: String,
    val name: String,
    val emoji: String,
    val color: Color,
    val sites: List<QuickAccessSite>
)

fun initialGroups(context: Context): List<SiteGroup> = listOf(
    SiteGroup(
        id = "anime",
        name = context.getString(R.string.group_anime),
        emoji = "A",
        color = Color(0xFFAF52DE),
        sites = listOf(
            QuickAccessSite("AniList", "https://anilist.co", "anilist.co", Color(0xFF0B1622)),
            QuickAccessSite("MyAnimeList", "https://myanimelist.net", "myanimelist.net", Color(0xFF2E51A2)),
            QuickAccessSite("Crunchyroll", "https://crunchyroll.com", "crunchyroll.com", Color(0xFFF47521)),
            QuickAccessSite("Kitsu", "https://kitsu.io", "kitsu.io", Color(0xFFFD755C)),
            QuickAccessSite("HIDIVE", "https://hidive.com", "hidive.com", Color(0xFF00A3E0)),
            QuickAccessSite("WEBTOON", "https://webtoons.com", "webtoons.com", Color(0xFF00D564))
        )
    ),
    SiteGroup(
        id = "media",
        name = context.getString(R.string.group_media),
        emoji = "M",
        color = Color(0xFFFF9500),
        sites = listOf(
            QuickAccessSite("YouTube", "https://youtube.com", "youtube.com", Color(0xFFFF0000)),
            QuickAccessSite("Twitch", "https://twitch.tv", "twitch.tv", Color(0xFF9146FF)),
            QuickAccessSite("Netflix", "https://netflix.com", "netflix.com", Color(0xFFE50914)),
            QuickAccessSite("Spotify", "https://spotify.com", "spotify.com", Color(0xFF1DB954)),
            QuickAccessSite("SoundCloud", "https://soundcloud.com", "soundcloud.com", Color(0xFFFF5500)),
            QuickAccessSite("Prime Video", "https://primevideo.com", "primevideo.com", Color(0xFF00A8E1))
        )
    ),
    SiteGroup(
        id = "dev",
        name = context.getString(R.string.group_dev),
        emoji = "D",
        color = Color(0xFF007AFF),
        sites = listOf(
            QuickAccessSite("GitHub", "https://github.com", "github.com", Color(0xFF181717)),
            QuickAccessSite("Stack Overflow", "https://stackoverflow.com", "stackoverflow.com", Color(0xFFF48024)),
            QuickAccessSite("MDN Web", "https://developer.mozilla.org", "developer.mozilla.org", Color(0xFF000000)),
            QuickAccessSite("Reddit", "https://reddit.com", "reddit.com", Color(0xFFFF4500)),
            QuickAccessSite("Hacker News", "https://news.ycombinator.com", "news.ycombinator.com", Color(0xFFFF6600)),
            QuickAccessSite("Figma", "https://figma.com", "figma.com", Color(0xFF0ACF83))
        )
    ),
    SiteGroup(
        id = "reading",
        name = context.getString(R.string.group_reading),
        emoji = "R",
        color = Color(0xFF34C759),
        sites = listOf(
            QuickAccessSite("Wikipedia", "https://wikipedia.org", "wikipedia.org", Color(0xFFFFFFFF)),
            QuickAccessSite("Medium", "https://medium.com", "medium.com", Color(0xFF000000)),
            QuickAccessSite("The Verge", "https://theverge.com", "theverge.com", Color(0xFFE2127A)),
            QuickAccessSite("BBC News", "https://bbc.com/news", "bbc.com", Color(0xFFBB1919)),
            QuickAccessSite("Reuters", "https://reuters.com", "reuters.com", Color(0xFFFF8000)),
            QuickAccessSite("Dev.to", "https://dev.to", "dev.to", Color(0xFF0A0A0A))
        )
    ),
    SiteGroup(
        id = "social",
        name = context.getString(R.string.group_social),
        emoji = "S",
        color = Color(0xFFFF2D55),
        sites = listOf(
            QuickAccessSite("X", "https://x.com", "x.com", Color(0xFF000000)),
            QuickAccessSite("Discord", "https://discord.com", "discord.com", Color(0xFF5865F2)),
            QuickAccessSite("Instagram", "https://instagram.com", "instagram.com", Color(0xFFE4405F)),
            QuickAccessSite("Bluesky", "https://bsky.app", "bsky.app", Color(0xFF0285FF)),
            QuickAccessSite("Mastodon", "https://mastodon.social", "mastodon.social", Color(0xFF6364FF)),
            QuickAccessSite("Threads", "https://threads.net", "threads.net", Color(0xFF101010))
        )
    ),

    // --- The catalogue behind the onboarding picker ---------------------------------
    // These groups are offered during setup and start switched off: the five above are
    // what a new install seeds with, and picking any of these adds one. Their ids are
    // the contract with onboarding.html's GROUPS table — keep the two in sync.
    SiteGroup(
        id = "shopping",
        name = context.getString(R.string.group_shopping),
        emoji = "S",
        color = Color(0xFFFF9900),
        sites = listOf(
            QuickAccessSite("Amazon", "https://amazon.com", "amazon.com", Color(0xFFFF9900)),
            QuickAccessSite("eBay", "https://ebay.com", "ebay.com", Color(0xFFE53238)),
            QuickAccessSite("AliExpress", "https://aliexpress.com", "aliexpress.com", Color(0xFFFF4747)),
            QuickAccessSite("Etsy", "https://etsy.com", "etsy.com", Color(0xFFF1641E)),
            QuickAccessSite("Walmart", "https://walmart.com", "walmart.com", Color(0xFF0071CE)),
            QuickAccessSite("Temu", "https://temu.com", "temu.com", Color(0xFFFB7701))
        )
    ),
    SiteGroup(
        id = "gaming",
        name = context.getString(R.string.group_gaming),
        emoji = "G",
        color = Color(0xFF7C4DFF),
        sites = listOf(
            QuickAccessSite("Steam", "https://store.steampowered.com", "steampowered.com", Color(0xFF1B2838)),
            QuickAccessSite("IGN", "https://ign.com", "ign.com", Color(0xFFBF1313)),
            QuickAccessSite("Epic Games", "https://epicgames.com", "epicgames.com", Color(0xFF313131)),
            QuickAccessSite("PlayStation", "https://playstation.com", "playstation.com", Color(0xFF0070D1)),
            QuickAccessSite("Xbox", "https://xbox.com", "xbox.com", Color(0xFF107C10)),
            QuickAccessSite("Nintendo", "https://nintendo.com", "nintendo.com", Color(0xFFE60012))
        )
    ),
    SiteGroup(
        id = "music",
        name = context.getString(R.string.group_music),
        emoji = "M",
        color = Color(0xFF1DB954),
        sites = listOf(
            QuickAccessSite("Spotify", "https://open.spotify.com", "spotify.com", Color(0xFF1DB954)),
            QuickAccessSite("SoundCloud", "https://soundcloud.com", "soundcloud.com", Color(0xFFFF5500)),
            QuickAccessSite("Bandcamp", "https://bandcamp.com", "bandcamp.com", Color(0xFF1DA0C3)),
            QuickAccessSite("Last.fm", "https://last.fm", "last.fm", Color(0xFFD51007)),
            QuickAccessSite("Genius", "https://genius.com", "genius.com", Color(0xFFE3C85A)),
            QuickAccessSite("Discogs", "https://discogs.com", "discogs.com", Color(0xFF333333))
        )
    ),
    SiteGroup(
        id = "sports",
        name = context.getString(R.string.group_sports),
        emoji = "S",
        color = Color(0xFFCC0000),
        sites = listOf(
            QuickAccessSite("ESPN", "https://espn.com", "espn.com", Color(0xFFCC0000)),
            QuickAccessSite("BBC Sport", "https://bbc.com/sport", "bbc.com", Color(0xFFBB1919)),
            QuickAccessSite("Bleacher Report", "https://bleacherreport.com", "bleacherreport.com", Color(0xFF111111)),
            QuickAccessSite("Sky Sports", "https://skysports.com", "skysports.com", Color(0xFFFF6600)),
            QuickAccessSite("ESPNcricinfo", "https://espncricinfo.com", "espncricinfo.com", Color(0xFF0B5C9E)),
            QuickAccessSite("Eurosport", "https://eurosport.com", "eurosport.com", Color(0xFF00ADEF))
        )
    ),
    SiteGroup(
        id = "learning",
        name = context.getString(R.string.group_learning),
        emoji = "L",
        color = Color(0xFF0056D2),
        sites = listOf(
            QuickAccessSite("Coursera", "https://coursera.org", "coursera.org", Color(0xFF0056D2)),
            QuickAccessSite("Khan Academy", "https://khanacademy.org", "khanacademy.org", Color(0xFF14BF96)),
            QuickAccessSite("Duolingo", "https://duolingo.com", "duolingo.com", Color(0xFF58CC02)),
            QuickAccessSite("Udemy", "https://udemy.com", "udemy.com", Color(0xFFA435F0)),
            QuickAccessSite("edX", "https://edx.org", "edx.org", Color(0xFF02262B)),
            QuickAccessSite("Brilliant", "https://brilliant.org", "brilliant.org", Color(0xFF3A3A3A))
        )
    ),
    SiteGroup(
        id = "finance",
        name = context.getString(R.string.group_finance),
        emoji = "F",
        color = Color(0xFF0052FF),
        sites = listOf(
            QuickAccessSite("Bloomberg", "https://bloomberg.com", "bloomberg.com", Color(0xFF111111)),
            QuickAccessSite("Yahoo Finance", "https://finance.yahoo.com", "yahoo.com", Color(0xFF6001D2)),
            QuickAccessSite("CoinMarketCap", "https://coinmarketcap.com", "coinmarketcap.com", Color(0xFF3861FB)),
            QuickAccessSite("TradingView", "https://tradingview.com", "tradingview.com", Color(0xFF131722)),
            QuickAccessSite("Coinbase", "https://coinbase.com", "coinbase.com", Color(0xFF0052FF)),
            QuickAccessSite("MarketWatch", "https://marketwatch.com", "marketwatch.com", Color(0xFF00A0DF))
        )
    ),
    SiteGroup(
        id = "travel",
        name = context.getString(R.string.group_travel),
        emoji = "T",
        color = Color(0xFF003580),
        sites = listOf(
            QuickAccessSite("Booking", "https://booking.com", "booking.com", Color(0xFF003580)),
            QuickAccessSite("Airbnb", "https://airbnb.com", "airbnb.com", Color(0xFFFF5A5F)),
            QuickAccessSite("Skyscanner", "https://skyscanner.net", "skyscanner.net", Color(0xFF0770E3)),
            QuickAccessSite("Expedia", "https://expedia.com", "expedia.com", Color(0xFF00355F)),
            QuickAccessSite("Tripadvisor", "https://tripadvisor.com", "tripadvisor.com", Color(0xFF34E0A1)),
            QuickAccessSite("Google Maps", "https://maps.google.com", "google.com", Color(0xFF4285F4))
        )
    ),
    SiteGroup(
        id = "food",
        name = "Food",
        emoji = "F",
        color = Color(0xFFE1251B),
        sites = listOf(
            QuickAccessSite("Allrecipes", "https://allrecipes.com", "allrecipes.com", Color(0xFFE1251B)),
            QuickAccessSite("Serious Eats", "https://seriouseats.com", "seriouseats.com", Color(0xFFE8590C)),
            QuickAccessSite("Yelp", "https://yelp.com", "yelp.com", Color(0xFFFF1A1A)),
            QuickAccessSite("Tasty", "https://tasty.co", "tasty.co", Color(0xFFFF3F00)),
            QuickAccessSite("Food Network", "https://foodnetwork.com", "foodnetwork.com", Color(0xFFE4002B)),
            QuickAccessSite("OpenTable", "https://opentable.com", "opentable.com", Color(0xFFDA3743))
        )
    ),
    SiteGroup(
        id = "design",
        name = context.getString(R.string.group_design),
        emoji = "D",
        color = Color(0xFFEA4C89),
        sites = listOf(
            QuickAccessSite("Dribbble", "https://dribbble.com", "dribbble.com", Color(0xFFEA4C89)),
            QuickAccessSite("Behance", "https://behance.net", "behance.net", Color(0xFF1769FF)),
            QuickAccessSite("Awwwards", "https://awwwards.com", "awwwards.com", Color(0xFF111111)),
            QuickAccessSite("Unsplash", "https://unsplash.com", "unsplash.com", Color(0xFF111111)),
            QuickAccessSite("Figma", "https://figma.com", "figma.com", Color(0xFF0ACF83)),
            QuickAccessSite("Muzli", "https://muz.li", "muz.li", Color(0xFF001E36))
        )
    ),
    SiteGroup(
        id = "ai",
        name = context.getString(R.string.group_ai),
        emoji = "A",
        color = Color(0xFF10A37F),
        sites = listOf(
            QuickAccessSite("ChatGPT", "https://chatgpt.com", "chatgpt.com", Color(0xFF10A37F)),
            QuickAccessSite("Claude", "https://claude.ai", "claude.ai", Color(0xFFD97757)),
            QuickAccessSite("Gemini", "https://gemini.google.com", "google.com", Color(0xFF4285F4)),
            QuickAccessSite("Perplexity", "https://perplexity.ai", "perplexity.ai", Color(0xFF20808D)),
            QuickAccessSite("Hugging Face", "https://huggingface.co", "huggingface.co", Color(0xFFFFD21E)),
            QuickAccessSite("Midjourney", "https://midjourney.com", "midjourney.com", Color(0xFF111111))
        )
    )
)

/**
 * Read/write access to [UserPreferences] and the block counters from this screen.
 *
 * The home screen is plain Compose with no activity handle, so it borrows the same Hilt entry
 * point the View-side classes use instead of re-deriving the SharedPreferences file name.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HomeUserPreferencesEntryPoint {
    val userPreferences: UserPreferences

    /** Real ad/tracker counters behind the protection card (see [ProtectionCard]). */
    val adblockStats: AdblockStats
}

/** The groups a fresh install starts with, before the onboarding picker has a say. */
val STARTER_GROUP_IDS = listOf("media", "anime", "dev", "reading", "social")

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onNavigate: (String) -> Unit,
    onOpenSearch: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onScrollCompact: (Boolean) -> Unit = {}
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Character State & Lip-sync
    var buddyState by remember { mutableStateOf(BuddyState.IDLE) }
    var buddySpeech by remember { mutableStateOf<String?>(null) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastInteraction by remember { mutableStateOf(System.currentTimeMillis()) }

    // Protection state — the ad blocker's real preference, not a local flag. It used to be a
    // `remember { mutableStateOf(true) }`, so the card always claimed "Protection on" and the
    // switch only changed its own copy of the truth while the blocker state never moved.
    val homeEntryPoint = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            HomeUserPreferencesEntryPoint::class.java
        )
    }
    val userPreferences = homeEntryPoint.userPreferences
    val adblockStats = homeEntryPoint.adblockStats

    // The counters are plain longs inside a @Singleton, not Compose state, so poll them while the
    // home screen is composed. A read is a volatile field load — this costs nothing measurable,
    // and it means the card is right the moment a user comes back from a page that blocked ads.
    var adsBlocked by remember { mutableLongStateOf(adblockStats.adsBlockedCount) }
    var trackersBlocked by remember { mutableLongStateOf(adblockStats.trackersBlockedCount) }
    var bytesSaved by remember { mutableLongStateOf(adblockStats.bytesSavedEstimate) }
    LaunchedEffect(adblockStats) {
        while (true) {
            adsBlocked = adblockStats.adsBlockedCount
            trackersBlocked = adblockStats.trackersBlockedCount
            bytesSaved = adblockStats.bytesSavedEstimate
            delay(2_000L)
        }
    }
    var protectionEnabled by remember(userPreferences) {
        mutableStateOf(userPreferences.adBlockEnabled)
    }

    // Folded group state
    val foldedGroups = remember { mutableStateListOf<String>() }

    // Sheets state
    var showManageSheet by remember { mutableStateOf(false) }
    var showPacksSheet by remember { mutableStateOf(false) }
    var showCustomiseSheet by remember { mutableStateOf(false) }

    // Home presentation settings — cards per row, labels, tile shape, which blocks show,
    // the order of the groups, and the pinned favorites. Kept in their own prefs file
    // (HomePrefs) so resetting the layout can never touch the speed-dial library.
    var settings by remember { mutableStateOf(HomePrefs.load(context)) }
    val updateSettings: (HomeSettings) -> Unit = { next ->
        settings = next
        HomePrefs.save(context, next)
    }

    // Data groups (persisted across app restarts)
    val library = remember { SpeedDialPersistence.load(context) }
    val groups = remember(library) {
        mutableStateListOf<SiteGroup>().apply {
            when (library) {
                is SpeedDialPersistence.Library.Saved -> addAll(library.groups)
                // Unreadable payload: show the last good generation rather than re-seeding the
                // stock library over it (the damaged bytes stay on disk for recovery).
                is SpeedDialPersistence.Library.Damaged -> addAll(library.recovered)
                SpeedDialPersistence.Library.Empty -> {
                    // First run: seed with what the onboarding picker kept. Without a picker
                    // answer (old install, skipped setup) fall back to the stock five.
                    val wanted = SpeedDialPersistence.pendingGroups(context)
                        ?: STARTER_GROUP_IDS
                    val seed = initialGroups(context).filter { it.id in wanted }
                        .ifEmpty { initialGroups(context).filter { it.id in STARTER_GROUP_IDS } }
                    seed.forEach { g ->
                        add(SiteGroup(g.id, g.name, g.emoji, g.color, g.sites.toMutableList()))
                    }
                }
            }
        }
    }

    // Auto-save groups whenever their content changes.
    // The key used to be `groups.size` + total site count, so renaming a group, editing a
    // site URL or deleting a tile never triggered a write — the edit vanished on restart.
    // The snapshot is structurally compared, so any real change re-runs the save and an
    // unchanged list does not.
    val groupsSnapshot = groups.toList()
    LaunchedEffect(groupsSnapshot) {
        // Nothing could be recovered from an unreadable library, so do not write an empty list
        // over it until the user actually edits something.
        if (library is SpeedDialPersistence.Library.Damaged && groupsSnapshot.isEmpty()) {
            return@LaunchedEffect
        }
        // The save is a checked commit() (it fsyncs), so it runs off the main thread. That
        // commit is also what consumes the onboarding choice, so the two can't drift apart.
        withContext(Dispatchers.IO) { SpeedDialPersistence.saveGroups(context, groupsSnapshot) }
    }

    // Every site-list edit goes through here: the group is replaced by a copy, never mutated
    // in place, so Compose sees the change and the auto-save above persists it.
    val setGroupSites: (SiteGroup, List<QuickAccessSite>) -> Unit = { g, sites ->
        val gIdx = groups.indexOfFirst { it.id == g.id }
        if (gIdx >= 0) groups[gIdx] = g.copy(sites = sites)
    }

    // Current Time
    var currentTime by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Date()
            delay(60000)
        }
    }

    // Inactivity check for buddy sleepy state (30s)
    LaunchedEffect(lastInteraction) {
        delay(30000)
        if (System.currentTimeMillis() - lastInteraction >= 30000 && buddyState == BuddyState.IDLE) {
            buddyState = BuddyState.SLEEPY
        }
    }

    val cal = Calendar.getInstance().apply { time = currentTime }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> stringResource(R.string.home_greeting_morning)
        in 12..17 -> stringResource(R.string.home_greeting_afternoon)
        in 18..21 -> stringResource(R.string.home_greeting_evening)
        else -> stringResource(R.string.home_greeting_night)
    }

    val dateFormatter = remember {
        val locale = Locale.getDefault()
        // getBestDateTimePattern keeps the locale's own field order and punctuation
        // ("السبت، ٢٩ نوفمبر" in Arabic, "Saturday, 29 November" in English) instead of
        // forcing the US "EEEE, MMMM d" ordering onto every locale.
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
    }
    val dateString = remember(currentTime) {
        dateFormatter.format(currentTime.toInstant().atZone(ZoneId.systemDefault())).uppercase()
    }

    val config = LocalConfiguration.current
    val screenWidth = config.screenWidthDp
    val autoColumns = when {
        screenWidth >= 900 -> 6
        screenWidth >= 600 -> 5
        else -> 4
    }
    // "Auto" follows the window; 3/4/5 are the user's explicit choice.
    val columns = if (settings.cardsPerRow in 3..5) settings.cardsPerRow else autoColumns

    // Groups in the saved order, and the favorites resolved against the live library.
    val displayGroups = orderedGroups(groups, settings.groupOrder)
    val favorites = favoriteEntries(groups, settings.groupOrder, settings.favorites)

    // Detect scroll to shrink toolbar pill on scroll down
    LaunchedEffect(gridState) {
        androidx.compose.runtime.snapshotFlow {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 30
        }.collect { isScrolledDown ->
            onScrollCompact(isScrolledDown)
        }
    }

    val hazeMod = if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.ds_bg_app)
            .then(hazeMod)
            .statusBarsPadding()
    ) {
        val gridWidth = if (maxWidth != androidx.compose.ui.unit.Dp.Infinity && maxWidth > 0.dp) maxWidth else config.screenWidthDp.dp
        val gridHeight = if (maxHeight != androidx.compose.ui.unit.Dp.Infinity && maxHeight > 0.dp) maxHeight else config.screenHeightDp.dp

        // Icon size is derived from the cell so a 5-up grid never clips its tiles.
        val cellWidth = (
            gridWidth - ApexTokens.Spacing.screenSide * 2 - GridGap * (columns - 1)
            ) / columns
        val tileIconSize = (cellWidth * 0.88f).coerceIn(40.dp, 60.dp)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = PaddingValues(
                start = ApexTokens.Spacing.screenSide,
                end = ApexTokens.Spacing.screenSide,
                top = 16.dp,
                bottom = 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(GridGap),
            modifier = Modifier.width(gridWidth).height(gridHeight)
        ) {
            // ── 1.1 Header Row (Mascot + Greeting + Palette) ──
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Buddy Mascot — only when the greeting is shown. The mascot owns the
                        // tap (it draws its own squish/ear-wiggle), so the handler is passed down
                        // instead of wrapping it in a second clickable that would swallow the tap.
                        if (settings.showHeader) {
                            BuddyCharacter(
                                state = buddyState,
                                speech = buddySpeech,
                                size = 72.dp,
                                onClick = {
                                    lastInteraction = System.currentTimeMillis()
                                    tapCount++
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

                                    if (tapCount % 10 == 0) {
                                        buddyState = BuddyState.EXCITED
                                        buddySpeech = null
                                        scope.launch {
                                            delay(2500)
                                            buddyState = BuddyState.IDLE
                                        }
                                    } else {
                                        val quotes = listOf(
                                            context.getString(R.string.home_buddy_quote_1),
                                            context.getString(R.string.home_buddy_quote_2),
                                            context.getString(R.string.home_buddy_quote_3),
                                            context.getString(R.string.home_buddy_quote_4)
                                        )
                                        val speechText = quotes[(tapCount - 1) % quotes.size]
                                        buddyState = BuddyState.TALKING
                                        buddySpeech = speechText
                                        scope.launch {
                                            delay(speechText.length * 60L + 1200L)
                                            buddyState = BuddyState.IDLE
                                            buddySpeech = null
                                        }
                                    }
                                }
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Theme Toggle Button
                            TouchTarget(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        lastInteraction = System.currentTimeMillis()
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onToggleTheme()
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.ds_bg_surface)
                                        .border(0.5.dp, colors.ds_separator, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_palette_rounded),
                                        contentDescription = stringResource(R.string.a11y_toggle_theme),
                                        tint = colors.ds_text_secondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Customise Home — the presentation sheet. Deliberately separate
                            // from the Manage pill: that edits the library, this edits the layout.
                            TouchTarget(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        lastInteraction = System.currentTimeMillis()
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        showCustomiseSheet = true
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.ds_bg_surface)
                                        .border(0.5.dp, colors.ds_separator, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_settings_rounded),
                                        contentDescription = stringResource(R.string.a11y_customise_home),
                                        tint = colors.ds_tint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // The date and greeting are the "greeting & mascot" section — the icon
                    // row above stays even with it off, so settings is never unreachable.
                    if (settings.showHeader) {
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = buddySpeech ?: dateString,
                            style = ApexTokens.Typography.caption,
                            color = if (buddySpeech != null) colors.ds_tint else colors.ds_text_secondary
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = greeting,
                            style = ApexTokens.Typography.largeTitle.copy(
                                fontSize = 28.sp,
                                letterSpacing = (-0.02).sp
                            ),
                            color = colors.ds_text_primary
                        )
                    }
                }
            }

            // ── 1.2 Bigger Protection Card with Bar Chart & Totals ──
            if (settings.showProtection) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ProtectionCard(
                        protectionEnabled = protectionEnabled,
                        onToggle = { enabled ->
                            protectionEnabled = enabled
                            userPreferences.adBlockEnabled = enabled
                            lastInteraction = System.currentTimeMillis()
                        },
                        adsBlocked = adsBlocked,
                        trackersBlocked = trackersBlocked,
                        bytesSaved = bytesSaved
                    )
                }
            }

            // ── 1.3 Quick Access Title Row ──
            if (settings.showQuickAccessTitle) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.home_quick_access),
                            style = ApexTokens.Typography.largeTitle.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.02).sp
                            ),
                            color = colors.ds_text_primary
                        )
                        val totalSites = groups.sumOf { it.sites.size }
                        Text(
                            text = stringResource(R.string.home_sites_groups, totalSites, groups.size),
                            fontSize = 12.sp,
                            color = colors.ds_text_secondary
                        )
                    }

                    // Manage Pill button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(colors.ds_fill_control)
                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.pill))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                lastInteraction = System.currentTimeMillis()
                                showManageSheet = true
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tune_rounded),
                                contentDescription = null,
                                tint = colors.ds_text_secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_manage),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ds_text_primary
                            )
                        }
                    }
                }
            }
            }

            // ── 1.4 Community Packs — a glass band with a deck of packs ──
            if (settings.showPacks) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val packsShape = RoundedCornerShape(ApexTokens.Radius.r16)
                val chipShape = RoundedCornerShape(12.dp)
                // Midnight's cool blue in the dark, the app's blue in the light.
                val packsAccent = if (dark) Color(0xFFA9D2FF) else colors.ds_tint
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 8.dp,
                            shape = packsShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.32f),
                            spotColor = Color.Black.copy(alpha = 0.42f)
                        )
                        .clip(packsShape)
                        .background(colors.ds_bg_surface)
                        .border(1.dp, colors.ds_separator, packsShape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            lastInteraction = System.currentTimeMillis()
                            showPacksSheet = true
                        }
                        .padding(start = 13.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // The deck sits on the page colour, rimmed — not a tinted square.
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(chipShape)
                            .background(colors.ds_bg_app)
                            .border(1.dp, colors.ds_separator, chipShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_download_rounded),
                            contentDescription = null,
                            tint = packsAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(11.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_community_packs),
                            fontFamily = FontFamily.Serif,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.012).sp,
                            color = colors.ds_text_primary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = stringResource(R.string.home_community_packs_subtitle),
                            fontSize = 11.sp,
                            color = colors.ds_text_secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // The chevron gets its own rimmed disc, matching the deck.
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.ds_bg_app)
                            .border(1.dp, colors.ds_separator, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right_rounded),
                            contentDescription = null,
                            tint = colors.ds_text_primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            }

            // ── 1.4b Favorites — pinned sites, below Quick Access and the packs band.
            // Nothing renders when there are none: no empty row, no "Favorites 0" label.
            if (settings.showFavorites && favorites.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "favorites_header") {
                    FavoritesHeaderRow(count = favorites.size, colors = colors)
                }
                itemsIndexed(
                    favorites,
                    key = { index, entry -> "fav:${entry.second.url}:$index" }
                ) { _, entry ->
                    val site = entry.second
                    SiteWidgetTile(
                        site = site,
                        iconSize = tileIconSize,
                        showLabel = settings.showLabels,
                        shape = settings.tileShape,
                        isFavorite = true,
                        // Unpinning is the only destructive action a favorite tile should
                        // offer — deleting a site belongs to its group, not to this row.
                        canRemoveFromLibrary = false,
                        onClick = {
                            lastInteraction = System.currentTimeMillis()
                            onNavigate(site.url)
                        },
                        onToggleFavorite = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            updateSettings(settings.toggleFavorite(site.url))
                        },
                        onRemove = {}
                    )
                }
            }

            // With every section hidden the grid still shows the groups, so say how to undo it.
            val noSectionsVisible = !settings.showHeader && !settings.showProtection &&
                !settings.showPacks && !settings.showQuickAccessTitle &&
                !(settings.showFavorites && favorites.isNotEmpty())
            if (noSectionsVisible) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "sections_hint") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_all_sections_hidden),
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = colors.ds_text_secondary
                        )
                    }
                }
            }

            // ── 1.5 & 1.6 Groups and Site Cards ──
            displayGroups.forEach { group ->
                val isFolded = foldedGroups.contains(group.id)

                // Group Header
                item(span = { GridItemSpan(maxLineSpan) }, key = "header_${group.id}") {
                    GroupHeaderRow(
                        group = group,
                        isFolded = isFolded,
                        colors = colors,
                        onToggleFold = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            lastInteraction = System.currentTimeMillis()
                            if (isFolded) foldedGroups.remove(group.id) else foldedGroups.add(group.id)
                        }
                    )
                }

                // If Folded: show collapsed preview row
                if (isFolded) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "folded_${group.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                .background(colors.ds_bg_surface)
                                .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    lastInteraction = System.currentTimeMillis()
                                    foldedGroups.remove(group.id)
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val previewSites = group.sites.take(5)
                            Box(modifier = Modifier.weight(1f)) {
                                previewSites.forEachIndexed { i, site ->
                                    val fav = site.iconUrl ?: "https://www.google.com/s2/favicons?domain=${site.domain}&sz=64"
                                    Box(
                                        modifier = Modifier
                                            .padding(start = (i * 22).dp)
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(colors.ds_bg_surface)
                                            .border(1.dp, colors.ds_separator, RoundedCornerShape(7.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AsyncImage(
                                            model = fav,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = pluralStringResource(R.plurals.sites_count, group.sites.size, group.sites.size),
                                fontSize = 12.sp,
                                color = colors.ds_text_secondary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right_rounded),
                                contentDescription = null,
                                tint = colors.ds_text_secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    // Site items in this group
                    if (group.sites.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                    .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.home_group_empty),
                                    fontSize = 13.sp,
                                    color = colors.ds_text_secondary
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            group.sites,
                            key = { index, _ -> siteTileKey(group, index) }
                        ) { _, site ->
                            SiteWidgetTile(
                                site = site,
                                iconSize = tileIconSize,
                                showLabel = settings.showLabels,
                                shape = settings.tileShape,
                                isFavorite = settings.isFavorite(site.url),
                                canRemoveFromLibrary = true,
                                onClick = {
                                    lastInteraction = System.currentTimeMillis()
                                    onNavigate(site.url)
                                },
                                onToggleFavorite = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    updateSettings(settings.toggleFavorite(site.url))
                                },
                                onRemove = {
                                    val idx = group.sites.indexOf(site)
                                    setGroupSites(group, group.sites.filterNot { it == site })
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.home_site_removed, site.title),
                                            actionLabel = context.getString(R.string.action_undo),
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            // Re-read the group: other edits may have landed while the
                                            // snackbar was up, and `group` here is the pre-removal copy.
                                            val current = groups.firstOrNull { it.id == group.id } ?: return@launch
                                            val insertAt = idx.coerceIn(0, current.sites.size)
                                            setGroupSites(
                                                current,
                                                current.sites.toMutableList().apply { add(insertAt, site) }
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Floating Craft Snackbar host
        ApexSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 78.dp)
        )
    }

    // Manage Library Sheet
    if (showManageSheet) {
        ManageLibrarySheet(
            groups = groups,
            favorites = settings.favorites,
            onToggleFavorite = { url -> updateSettings(settings.toggleFavorite(url)) },
            onDismiss = { showManageSheet = false },
            onOpenCommunityPacks = {
                showManageSheet = false
                showPacksSheet = true
            }
        )
    }

    // Customise Home Sheet — presentation only, nothing here can delete library data
    if (showCustomiseSheet) {
        CustomiseHomeSheet(
            settings = settings,
            groups = groups,
            onChange = updateSettings,
            onDismiss = { showCustomiseSheet = false }
        )
    }

    // Community Packs Sheet
    if (showPacksSheet) {
        CommunityPacksSheet(
            groups = groups,
            onDismiss = { showPacksSheet = false }
        )
    }
}

/** Horizontal gap between grid cells — the icon size maths depends on it. */
private val GridGap = 12.dp

/** The star-and-count heading of the Favorites row. */
@Composable
private fun FavoritesHeaderRow(count: Int, colors: ApexTokens.Colors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_star_full),
            contentDescription = null,
            tint = Color(0xFFFFB300),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = stringResource(R.string.home_favorites),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.011).sp,
            color = colors.ds_text_primary
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$count",
            style = ApexTokens.Typography.footnote,
            color = colors.ds_text_secondary
        )
    }
}

/**
 * Protection Card: Squircle Shield badge + title + live counters + [CupertinoSwitch].
 *
 * The numbers are the real ones from [apex.browser.adblock.AdblockStats] — every request our
 * blocker actually dropped, the third-party subset, and an explicitly labelled *estimate* of
 * saved bytes. This card used to show hard-coded "1,284 blocked today", a made-up 24-hour bar
 * chart and "972 / 312 / 41 MB" while the blocker reported nothing, which is the fastest way to
 * lose a user's trust the first time they open a page and count three blocked items.
 *
 * When switched off the card turns orange and says the blocker is paused; the counters keep
 * showing the lifetime totals because those requests really were blocked.
 */
@Composable
fun ProtectionCard(
    protectionEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    adsBlocked: Long = 0L,
    trackersBlocked: Long = 0L,
    bytesSaved: Long = 0L
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    var isRevealed by remember { mutableStateOf(false) }

    val activeColor = if (protectionEnabled) Color(0xFF22C55E) else Color(0xFFF97316)
    val cardBg = if (dark) {
        if (protectionEnabled) Color(0xFF0F1B14) else Color(0xFF21140A)
    } else {
        if (protectionEnabled) Color(0xFFF0FDF4) else Color(0xFFFFF7ED)
    }

    val cardBorder = if (protectionEnabled) {
        activeColor.copy(alpha = 0.35f)
    } else {
        activeColor.copy(alpha = 0.40f)
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isRevealed) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(0.8.dp, cardBorder, RoundedCornerShape(20.dp))
            .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
    ) {
        // ── 1. Compact Header Banner (Always Visible, Tap to Reveal/Hide) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    isRevealed = !isRevealed
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Squircle Shield Badge
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(activeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_privacy_shield),
                    contentDescription = stringResource(R.string.a11y_shield),
                    tint = if (dark) Color(0xFF08150C) else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (protectionEnabled) stringResource(R.string.protection_on) else stringResource(R.string.protection_paused_state),
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ds_text_primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_arrow_down_rounded),
                        contentDescription = if (isRevealed) stringResource(R.string.a11y_hide_details) else stringResource(R.string.a11y_reveal_details),
                        tint = colors.ds_text_secondary,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (protectionEnabled) {
                        if (adsBlocked > 0) {
                            stringResource(R.string.protection_requests_blocked, formatCount(adsBlocked))
                        } else {
                            stringResource(R.string.protection_none_blocked)
                        }
                    } else {
                        stringResource(R.string.protection_paused)
                    },
                    fontSize = 12.5.sp,
                    color = colors.ds_text_secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            CupertinoSwitch(
                checked = protectionEnabled,
                onCheckedChange = { checked ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onToggle(checked)
                }
            )
        }

        // ── 2. Revealed Expanded Content (Smooth Animation) ──
        AnimatedVisibility(
            visible = isRevealed,
            enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(cardBorder.copy(alpha = 0.2f))
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Large Blocked Count
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatCount(adsBlocked),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = colors.ds_text_primary,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.protection_blocked_so_far),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ds_text_secondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // No hourly histogram here: nothing in the app samples blocks per hour, so the old
                // chart was invented data. These counters come straight from AdblockStats.
                Text(
                    text = stringResource(R.string.protection_counted_note),
                    fontSize = 11.sp,
                    color = colors.ds_text_secondary
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Three totals
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Ads
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color(0xFF16251C) else Color(0xFFE8F8EE))
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                    ) {
                        Text(
                            text = formatCount(adsBlocked),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "Ads",
                            fontSize = 11.5.sp,
                            color = colors.ds_text_secondary
                        )
                    }

                    // Trackers
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color(0xFF16251C) else Color(0xFFE8F8EE))
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                    ) {
                        Text(
                            text = formatCount(trackersBlocked),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = stringResource(R.string.protection_trackers),
                            fontSize = 11.5.sp,
                            color = colors.ds_text_secondary
                        )
                    }

                    // Data saved
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color(0xFF16251C) else Color(0xFFE8F8EE))
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                    ) {
                        Text(
                            text = formatBytes(bytesSaved),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = stringResource(R.string.protection_data_saved),
                            fontSize = 11.5.sp,
                            color = colors.ds_text_secondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SiteWidgetTile(
    site: QuickAccessSite,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 60.dp,
    showLabel: Boolean = true,
    shape: TileShape = TileShape.SQUIRCLE,
    isFavorite: Boolean = false,
    canRemoveFromLibrary: Boolean = true,
    onToggleFavorite: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var menuExpanded by remember { mutableStateOf(false) }
    val tileShape = if (shape == TileShape.CIRCLE) CircleShape else RoundedCornerShape(18.dp)

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                },
                onLongClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    menuExpanded = true
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Squircle (or circle) app icon matching reference image
        Box(
            modifier = Modifier
                .size(iconSize)
                .shadow(
                    elevation = if (dark) 4.dp else 2.dp,
                    shape = tileShape,
                    clip = false
                )
                .clip(tileShape)
                .background(site.brandColor)
                .then(
                    if (site.brandColor == Color.White || site.brandColor == Color(0xFFFFFFFF)) {
                        Modifier.border(0.5.dp, if (dark) Color(0xFF333333) else Color(0xFFE5E7EB), tileShape)
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            SiteBrandGraphic(site = site, isDark = dark)
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))

            // Title label below the squircle icon
            Text(
                text = site.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ds_text_primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
            )
        }

        // Long press context menu
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_ctx_open)) },
                onClick = {
                    menuExpanded = false
                    onClick()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isFavorite) stringResource(R.string.home_remove_from_favorites) else stringResource(R.string.home_add_to_favorites)) },
                onClick = {
                    menuExpanded = false
                    onToggleFavorite()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_ctx_copy_link)) },
                onClick = {
                    menuExpanded = false
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", site.url))
                }
            )
            if (canRemoveFromLibrary) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.a11y_remove), color = colors.ds_red) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}

/**
 * Pixel-perfect vector/canvas brand graphics matching the reference image icons:
 * AniList, YouTube, GitHub, Reddit, Netflix, Wikipedia, X, Discord, and universal fallback.
 */
@Composable
fun SiteBrandGraphic(site: QuickAccessSite, isDark: Boolean) {
    val norm = site.title.lowercase().trim()
    val domain = site.domain.lowercase()

    when {
        norm == "anilist" || domain.contains("anilist") -> {
            // AniList navy background with iconic cyan & white stylized A
            androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
                val w = size.width
                val h = size.height
                val cyan = Color(0xFF02A9FF)
                // Left diagonal
                val cyanLeft = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.40f, h * 0.12f)
                    lineTo(w * 0.54f, h * 0.12f)
                    lineTo(w * 0.32f, h * 0.88f)
                    lineTo(w * 0.16f, h * 0.88f)
                    close()
                }
                drawPath(cyanLeft, color = cyan)
                // Crossbar
                val crossbar = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.26f, h * 0.58f)
                    lineTo(w * 0.82f, h * 0.58f)
                    lineTo(w * 0.78f, h * 0.70f)
                    lineTo(w * 0.22f, h * 0.70f)
                    close()
                }
                drawPath(crossbar, color = cyan)
                // Right white diagonal
                val whiteRight = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.54f, h * 0.12f)
                    lineTo(w * 0.68f, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.88f)
                    lineTo(w * 0.74f, h * 0.88f)
                    close()
                }
                drawPath(whiteRight, color = Color.White)
            }
        }
        norm == "youtube" || domain.contains("youtube") -> {
            // YouTube red background with solid white play triangle
            androidx.compose.foundation.Canvas(modifier = Modifier.size(26.dp)) {
                val w = size.width
                val h = size.height
                val playPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.36f, h * 0.24f)
                    lineTo(w * 0.74f, h * 0.50f)
                    lineTo(w * 0.36f, h * 0.76f)
                    close()
                }
                drawPath(playPath, color = Color.White)
            }
        }
        norm == "netflix" || domain.contains("netflix") -> {
            // Netflix black background with iconic bold red N
            Text(
                text = "N",
                color = Color(0xFFE50914),
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )
        }
        norm == "wikipedia" || domain.contains("wikipedia") -> {
            // Wikipedia white background with classic serif W
            Text(
                text = "W",
                color = Color(0xFF101010),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center
            )
        }
        norm == "x" || norm == "twitter" || domain.contains("x.com") || domain.contains("twitter") -> {
            // X black background with mathematical double-struck 𝕏
            Text(
                text = "\uD835\uDD4F",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        norm == "reddit" || domain.contains("reddit") -> {
            // Reddit orange background with white Snoo face
            androidx.compose.foundation.Canvas(modifier = Modifier.size(32.dp)) {
                val w = size.width
                val h = size.height
                val orange = Color(0xFFFF4500)
                // Left ear
                drawCircle(color = Color.White, radius = w * 0.10f, center = androidx.compose.ui.geometry.Offset(w * 0.16f, h * 0.44f))
                // Right ear
                drawCircle(color = Color.White, radius = w * 0.10f, center = androidx.compose.ui.geometry.Offset(w * 0.84f, h * 0.44f))
                // Head oval
                drawOval(
                    color = Color.White,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.26f),
                    size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.50f)
                )
                // Eyes
                drawCircle(color = orange, radius = w * 0.055f, center = androidx.compose.ui.geometry.Offset(w * 0.38f, h * 0.46f))
                drawCircle(color = orange, radius = w * 0.055f, center = androidx.compose.ui.geometry.Offset(w * 0.62f, h * 0.46f))
                // Smile
                drawArc(
                    color = orange,
                    startAngle = 10f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.36f, h * 0.52f),
                    size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.16f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.045f)
                )
            }
        }
        norm == "discord" || domain.contains("discord") -> {
            // Discord blurple background with white Clyde face
            androidx.compose.foundation.Canvas(modifier = Modifier.size(32.dp)) {
                val w = size.width
                val h = size.height
                val blurple = Color(0xFF5865F2)
                val bodyPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.24f, h * 0.30f)
                    cubicTo(w * 0.35f, h * 0.25f, w * 0.65f, h * 0.25f, w * 0.76f, h * 0.30f)
                    cubicTo(w * 0.90f, h * 0.40f, w * 0.88f, h * 0.70f, w * 0.75f, h * 0.75f)
                    lineTo(w * 0.68f, h * 0.68f)
                    cubicTo(w * 0.60f, h * 0.72f, w * 0.40f, h * 0.72f, w * 0.32f, h * 0.68f)
                    lineTo(w * 0.25f, h * 0.75f)
                    cubicTo(w * 0.12f, h * 0.70f, w * 0.10f, h * 0.40f, w * 0.24f, h * 0.30f)
                    close()
                }
                drawPath(bodyPath, color = Color.White)
                drawOval(
                    color = blurple,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.44f),
                    size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.14f)
                )
                drawOval(
                    color = blurple,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.57f, h * 0.44f),
                    size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.14f)
                )
            }
        }
        norm == "github" || domain.contains("github") -> {
            // GitHub black background with white Octocat/G mark
            androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
                val w = size.width
                val h = size.height
                // Octocat head and ears silhouette
                val catPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.22f, h * 0.26f)
                    lineTo(w * 0.32f, h * 0.36f)
                    cubicTo(w * 0.42f, h * 0.32f, w * 0.58f, h * 0.32f, w * 0.68f, h * 0.36f)
                    lineTo(w * 0.78f, h * 0.26f)
                    lineTo(w * 0.76f, h * 0.48f)
                    cubicTo(w * 0.85f, h * 0.62f, w * 0.75f, h * 0.86f, w * 0.50f, h * 0.88f)
                    cubicTo(w * 0.25f, h * 0.86f, w * 0.15f, h * 0.62f, w * 0.24f, h * 0.48f)
                    close()
                }
                drawPath(catPath, color = Color.White)
            }
        }
        else -> {
            // General site: crisp favicon or high-contrast white monogram initial
            val favUrl = site.iconUrl ?: "https://www.google.com/s2/favicons?domain=${site.domain}&sz=128"
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = site.title.take(1).uppercase(),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (site.brandColor == Color.White) Color.Black else Color.White
                )
                coil.compose.AsyncImage(
                    model = favUrl,
                    contentDescription = site.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Group header: a quiet section label — a small dot carrying the group colour,
// the name in sentence case, and the site count as plain secondary text. The
// colour never carries meaning on its own (the dot is a cue, not the label), so
// legibility is unaffected by how saturated a group's colour happens to be.
// ─────────────────────────────────────────────────────────────────────────────
/**
 * LazyGrid item key for a site tile.
 *
 * Compose requires keys to be unique across the *whole* grid, not merely within one
 * `items` block — and the same site legitimately appears in several groups (the curated
 * "Cinema" and "TV Series" packs both ship BingeBang and Watched). Keying by domain
 * alone therefore threw `IllegalArgumentException: Key "…" was already used` as soon as
 * scrolling composed the second copy, killing the home screen. Keys are validated
 * lazily, so the collision only surfaced on scroll, never on first paint.
 *
 * Group id plus position is unique by construction, whatever the group data holds —
 * including the same domain twice in one group, which a pack or a manual add can
 * produce. Tiles carry no per-item state, so the positional component costs nothing.
 */
internal fun siteTileKey(group: SiteGroup, index: Int): String = "${group.id}:$index"

@Composable
private fun GroupHeaderRow(
    group: SiteGroup,
    isFolded: Boolean,
    colors: ApexTokens.Colors,
    onToggleFold: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(group.color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = group.name,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.011).sp,
            color = colors.ds_text_primary
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${group.sites.size}",
            style = ApexTokens.Typography.footnote,
            color = colors.ds_text_secondary
        )

        Spacer(modifier = Modifier.weight(1f))

        TouchTarget(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onToggleFold)
        ) {
            val rotation by animateFloatAsState(
                targetValue = if (isFolded) -90f else 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            )
            Icon(
                painter = painterResource(R.drawable.ic_keyboard_arrow_down_rounded),
                contentDescription = if (isFolded) stringResource(R.string.a11y_expand_group) else stringResource(R.string.a11y_fold_group),
                tint = colors.ds_text_secondary,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(rotation)
            )
        }
    }
}

/**
 * Compact counter text for the protection card: `972`, `12.4K`, `1.2M`.
 *
 * Pinned to [Locale.US] on purpose — these are figures read inside a sentence, and letting the
 * user's locale pick the digits would render them in Eastern Arabic numerals inside otherwise
 * Latin text on an Arabic phone.
 */
private fun formatCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 10_000L -> String.format(Locale.US, "%.0fK", count / 1_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

/**
 * Bytes as a human figure. `AdblockStats` only ever produces an estimate, which is why the card
 * labels this stringResource(R.string.protection_data_saved) with an "estimate" note rather than presenting it as measured traffic.
 */
private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0)
    bytes >= 1_000L -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
    else -> "$bytes B"
}
