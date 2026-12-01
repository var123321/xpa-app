package apex.browser.ui.ios.home

import apex.browser.R
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import apex.browser.ui.ios.toast.ApexSheetToastOverlay
import apex.browser.ui.ios.toast.rememberApexToastState
import apex.browser.ui.ios.toast.ToastUrgency
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.activity.WebBrowserActivity
import apex.browser.database.Bookmark
import apex.browser.ui.TouchTarget
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CommunityPack(
    val id: String,
    val name: String,
    val emoji: String,
    val accentColor: Color,
    val category: String,
    val author: String,
    val authorEmoji: String,
    val verified: Boolean = false,
    val description: String,
    val installs: String,
    val likes: String,
    val updated: String,
    val tags: List<String>,
    val sites: List<QuickAccessSite>,
    val isUserCreated: Boolean = false,
    val isCloud: Boolean = false
)

/**
 * Display label for a pack category. The category itself stays the canonical
 * English key so filtering keeps matching user-made and cloud packs.
 */
@Composable
private fun communityCategoryLabel(category: String): String = when (category) {
    "All" -> stringResource(R.string.packs_category_all)
    "Entertainment" -> stringResource(R.string.packs_category_entertainment)
    "Anime & Manga" -> stringResource(R.string.packs_category_anime_manga)
    "Reading" -> stringResource(R.string.packs_category_reading)
    "Sports" -> stringResource(R.string.packs_category_sports)
    "Study" -> stringResource(R.string.packs_category_study)
    "Dev" -> stringResource(R.string.packs_category_dev)
    "Gaming" -> stringResource(R.string.packs_category_gaming)
    "Other" -> stringResource(R.string.packs_category_other)
    else -> category
}

object PackSafety {
    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "msclkid", "mc_eid", "yclid", "_hsenc", "_hsmi"
    )

    private val PHISHING_PATTERNS = listOf(
        "paypal.*security", "login.*verify", "account.*update", "banking.*secure",
        "wallet.*restore", "recover.*pass"
    )

    /**
     * Domains that redistribute films, series, anime or live sport without a
     * licence.
     *
     * Apex must not ship these as defaults and must not accept them from the
     * community either: Google Play reads "an app that curates links to
     * unlicensed streams" as facilitating copyright infringement, and the
     * developer - not the uploader - is the one who gets the strike.
     *
     * This list is a guard rail, not a complete list of every piracy site. It
     * covers the domains that were previously shipped as curated packs plus the
     * common mirrors, so a republished copy of an old pack is rejected instead
     * of slipping back in. Reports from users are the second line of defence,
     * see [reportPack].
     */
    private val BLOCKED_DOMAINS = setOf(
        // Anime / manga scanlation and streaming
        "9animetv.to", "9anime.to", "anichi.to", "anizone.to", "xanime.me",
        "gotaku.to", "animeparadise.moe", "guts.to", "gogoanime.lu", "zoro.to",
        "aniwatch.to", "hianime.to", "kissanime.com", "animeflv.net",
        // Films and series
        "bingebang.st", "watched.cx", "nexa.mov", "movieorca.bz", "fprime.at",
        "cinebros.net", "moviepal.live", "reelix.ac", "allflix.org", "movi47.site",
        "fmovies.to", "123movies.com", "soap2day.to", "putlocker.com", "hurawatch.cc",
        // Live sport
        "mirrors.st", "daddylive.pk", "gostreameast.link", "streameast.to",
        "streamsports99.com", "thetvapp.st", "sportsurge.net", "totalsportek.com"
    )

    /**
     * True when [host] (or one of its parent domains) is a known unlicensed
     * streaming/scanlation host.
     */
    fun isBlockedHost(host: String): Boolean {
        val bare = host.lowercase().removePrefix("www.")
        return BLOCKED_DOMAINS.any { bare == it || bare.endsWith(".$it") }
    }

    fun cleanUrl(raw: String): String {
        var u = raw.trim()
        if (!u.startsWith("http://", ignoreCase = true) && !u.startsWith("https://", ignoreCase = true)) {
            u = "https://$u"
        }
        return try {
            val uri = Uri.parse(u)
            val builder = uri.buildUpon().clearQuery()
            for (name in uri.queryParameterNames) {
                if (!TRACKING_PARAMS.contains(name.lowercase())) {
                    for (v in uri.getQueryParameters(name)) {
                        builder.appendQueryParameter(name, v)
                    }
                }
            }
            builder.build().toString()
        } catch (_: Exception) {
            u
        }
    }

    fun validateUrl(context: Context, raw: String): Pair<Boolean, String?> {
        val u = raw.trim()
        if (u.isEmpty()) return false to context.getString(R.string.packs_error_empty_url)
        if (!u.startsWith("http://", ignoreCase = true) && !u.startsWith("https://", ignoreCase = true)) {
            return false to context.getString(R.string.packs_error_scheme)
        }
        val uri = try { Uri.parse(u) } catch (_: Exception) { return false to context.getString(R.string.packs_error_malformed) }
        val host = uri.host?.lowercase() ?: return false to context.getString(R.string.packs_error_host)

        if (host == "localhost" || host.startsWith("127.") || host.startsWith("192.168.") || host.startsWith("10.")) {
            return false to context.getString(R.string.packs_error_private)
        }

        if (host.matches(Regex("^[0-9.]+$"))) {
            return false to context.getString(R.string.packs_error_ip)
        }

        for (p in PHISHING_PATTERNS) {
            if (u.lowercase().matches(Regex(".*$p.*"))) {
                return false to context.getString(R.string.packs_error_phishing)
            }
        }

        if (isBlockedHost(host)) {
            return false to context.getString(R.string.packs_error_blocked)
        }

        return true to null
    }
}

object UserPacksManager {
    private const val PREFS_NAME = "apex_community_packs"
    private const val KEY_PACKS = "user_created_packs_json"
    private const val KEY_PACKS_BACKUP = "user_created_packs_json_backup"
    private const val KEY_PACKS_DAMAGED = "user_created_packs_json_damaged"
    private const val KEY_LIKED = "user_liked_pack_ids"

    fun loadUserPacks(context: Context): List<CommunityPack> = loadUserPacksOrNull(context).orEmpty()

    /**
     * Installed packs, or the last good generation when the stored JSON is unreadable, or null
     * when nothing could be recovered. Every writer goes through this and aborts on null: the
     * old code rebuilt the list from an empty read, so one malformed payload replaced the whole
     * set of installed packs with nothing.
     */
    private fun loadUserPacksOrNull(context: Context): List<CommunityPack>? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_PACKS, null) ?: return emptyList()
        SupabasePacksService.parsePacksJsonOrNull(json, isCloud = false)?.let { return it }
        // Keep the exact bytes so the payload can still be salvaged, then fall back to the
        // previous generation instead of reporting an empty library.
        runCatching { prefs.edit().putString(KEY_PACKS_DAMAGED, json).commit() }
        val backup = prefs.getString(KEY_PACKS_BACKUP, null) ?: return null
        return SupabasePacksService.parsePacksJsonOrNull(backup, isCloud = false)
    }

    /** Serialises the installed packs, so install and uninstall can never drift apart. */
    private fun encodeUserPacks(packs: List<CommunityPack>): String {
        val arr = JSONArray()
        for (p in packs) {
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("emoji", p.emoji)
            val c = p.accentColor
            val hex = String.format("#%02X%02X%02X", (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
            obj.put("accent", hex)
            obj.put("category", p.category)
            obj.put("author", p.author)
            obj.put("authorEmoji", p.authorEmoji)
            obj.put("description", p.description)
            obj.put("installs", p.installs)
            obj.put("likes", p.likes)
            obj.put("updated", p.updated)
            val sArr = JSONArray()
            for (s in p.sites) {
                val so = JSONObject()
                so.put("title", s.title)
                so.put("url", s.url)
                so.put("domain", s.domain)
                val sc = s.brandColor
                val shex = String.format("#%02X%02X%02X", (sc.red * 255).toInt(), (sc.green * 255).toInt(), (sc.blue * 255).toInt())
                so.put("color", shex)
                sArr.put(so)
            }
            obj.put("sites", sArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    /**
     * Checked write with a one-generation backup, so a bad save is never the only copy of the
     * user's packs. The synchronous commit() (a few KB, only from an explicit install/create/
     * delete tap) is deliberate: fire-and-forget apply() is what let a lost pack go unnoticed.
     */
    private fun writeUserPacks(context: Context, packs: List<CommunityPack>): Boolean {
        val json = try {
            encodeUserPacks(packs)
        } catch (_: Exception) {
            return false
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = prefs.getString(KEY_PACKS, null)
        val editor = prefs.edit()
        if (previous != null && previous != json) editor.putString(KEY_PACKS_BACKUP, previous)
        editor.putString(KEY_PACKS, json)
        return runCatching { editor.commit() }.getOrDefault(false)
    }

    fun saveUserPack(context: Context, pack: CommunityPack): Boolean {
        val current = loadUserPacksOrNull(context) ?: return false
        val next = current.filterNot { it.id == pack.id }.toMutableList()
        next.add(0, pack)
        return writeUserPacks(context, next)
    }

    fun deleteUserPack(context: Context, packId: String): Boolean {
        val current = loadUserPacksOrNull(context) ?: return false
        return writeUserPacks(context, current.filterNot { it.id == packId })
    }

    fun isLiked(context: Context, packId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_LIKED, emptySet()) ?: emptySet()
        return set.contains(packId)
    }

    fun toggleLike(context: Context, packId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_LIKED, emptySet())?.toMutableSet() ?: mutableSetOf()
        val newState = if (set.contains(packId)) {
            set.remove(packId)
            false
        } else {
            set.add(packId)
            true
        }
        prefs.edit().putStringSet(KEY_LIKED, set).apply()
        return newState
    }
}

object SupabasePacksService {
    private const val BASE_URL = "https://npmiqctcikoillngapdr.supabase.co"
    private const val API_KEY = "sb_publishable_5sVA82doDaF9Zh_UKp_wJw_gVg-66-A"

    fun fetchPacks(): List<CommunityPack> {
        return try {
            val url = URL("$BASE_URL/rest/v1/community_packs?select=*&order=created_at.desc")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("apikey", API_KEY)
            conn.setRequestProperty("Authorization", "Bearer $API_KEY")
            conn.connectTimeout = 7000
            conn.readTimeout = 7000
            if (conn.responseCode in 200..299) {
                val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                parsePacksJson(jsonStr, isCloud = true)
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun uploadPack(pack: CommunityPack): Boolean {
        return try {
            val url = URL("$BASE_URL/rest/v1/community_packs")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("apikey", API_KEY)
            conn.setRequestProperty("Authorization", "Bearer $API_KEY")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Prefer", "return=minimal")
            conn.doOutput = true
            conn.connectTimeout = 7000
            conn.readTimeout = 7000

            val obj = JSONObject()
            obj.put("id", pack.id)
            obj.put("name", pack.name)
            obj.put("emoji", pack.emoji)
            val c = pack.accentColor
            val hex = String.format("#%02X%02X%02X", (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
            obj.put("accent", hex)
            obj.put("category", pack.category)
            obj.put("author", pack.author)
            obj.put("description", pack.description)
            obj.put("installs", 1)
            obj.put("likes", 1)

            val sitesArr = JSONArray()
            for (s in pack.sites) {
                val so = JSONObject()
                so.put("title", s.title)
                so.put("url", s.url)
                so.put("domain", s.domain)
                val sc = s.brandColor
                val shex = String.format("#%02X%02X%02X", (sc.red * 255).toInt(), (sc.green * 255).toInt(), (sc.blue * 255).toInt())
                so.put("color", shex)
                sitesArr.put(so)
            }
            obj.put("sites", sitesArr)

            conn.outputStream.use { os ->
                os.write(obj.toString().toByteArray(Charsets.UTF_8))
            }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        }
    }

    fun parsePacksJson(jsonStr: String, isCloud: Boolean): List<CommunityPack> =
        try {
            parsePacksJsonOrThrow(jsonStr, isCloud)
        } catch (_: Exception) {
            emptyList()
        }

    /**
     * Strict variant of [parsePacksJson]: a malformed payload throws instead of returning a
     * truncated list. Install/uninstall read-modify-writes need to tell the difference, because
     * persisting that truncated list silently deletes every other installed pack.
     */
    fun parsePacksJsonOrNull(jsonStr: String, isCloud: Boolean): List<CommunityPack>? =
        try {
            parsePacksJsonOrThrow(jsonStr, isCloud)
        } catch (_: Exception) {
            null
        }

    private fun parsePacksJsonOrThrow(jsonStr: String, isCloud: Boolean): List<CommunityPack> {
        val list = mutableListOf<CommunityPack>()
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val sitesList = mutableListOf<QuickAccessSite>()
                val sitesArr = obj.optJSONArray("sites")
                if (sitesArr != null) {
                    for (j in 0 until sitesArr.length()) {
                        val s = sitesArr.getJSONObject(j)
                        val siteUrl = s.optString("url", "")
                        // Moderation: never surface a link to a known unlicensed
                        // streaming/scanlation host, whoever uploaded the pack.
                        val siteHost = try { Uri.parse(siteUrl).host ?: "" } catch (_: Exception) { "" }
                        if (PackSafety.isBlockedHost(siteHost)) continue
                        val colorHex = s.optString("color", "#007AFF")
                        val bColor = try {
                            Color(android.graphics.Color.parseColor(colorHex))
                        } catch (_: Exception) {
                            Color(0xFF007AFF)
                        }
                        sitesList.add(
                            QuickAccessSite(
                                title = s.optString("title", "Site"),
                                url = siteUrl,
                                domain = s.optString("domain", ""),
                                brandColor = bColor
                            )
                        )
                    }
                }

                // A pack that is entirely made of blocked links is not shown at all.
                if (isCloud && sitesList.isEmpty()) continue

                val accentHex = obj.optString("accent", "#AF52DE")
                val aColor = try {
                    Color(android.graphics.Color.parseColor(accentHex))
                } catch (_: Exception) {
                    Color(0xFFAF52DE)
                }

                val author = obj.optString("author", if (isCloud) "@community" else "You")
                val authorEmoji = if (author.contains("sakura")) "🌸" else if (author.contains("stream")) "🎬" else if (author.contains("book")) "📖" else "👤"

                list.add(
                    CommunityPack(
                        id = obj.optString("id", "pack-${System.currentTimeMillis()}-$i"),
                        name = obj.optString("name", "Untitled Pack"),
                        emoji = obj.optString("emoji", "📦"),
                        accentColor = aColor,
                        category = obj.optString("category", "Other"),
                        author = author,
                        authorEmoji = obj.optString("authorEmoji", authorEmoji),
                        // No client-side identity exists for cloud uploads, so a
                        // "verified" tick could only be spoofed by picking a
                        // matching display name. Curated packs carry it instead.
                        verified = false,
                        description = obj.optString("description", ""),
                        installs = obj.optString("installs", if (isCloud) "1.2k" else "0"),
                        likes = obj.optString("likes", if (isCloud) "340" else "0"),
                        updated = obj.optString("updated", "Recently"),
                        tags = emptyList(),
                        sites = sitesList,
                        isUserCreated = !isCloud,
                        isCloud = isCloud
                    )
                )
            }
        return list
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommunityPacksSheet(
    groups: SnapshotStateList<SiteGroup>,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var currentTab by remember { mutableStateOf("discover") } // "discover" or "my_packs"
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCreateSheet by remember { mutableStateOf(false) }
    val toastState = rememberApexToastState()

    // Remote cloud packs from Supabase
    val cloudPacks = remember { mutableStateListOf<CommunityPack>() }

    // User packs state (reloads on create/delete)
    var userPacksVersion by remember { mutableIntStateOf(0) }
    val userPacks = remember(userPacksVersion) {
        UserPacksManager.loadUserPacks(context)
    }

    // Fetch live Supabase packs on open
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val fetched = SupabasePacksService.fetchPacks()
            if (fetched.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    cloudPacks.clear()
                    cloudPacks.addAll(fetched)
                }
            }
        }
    }

    val categories = listOf("All", "Entertainment", "Anime & Manga", "Reading", "Sports", "Study", "Dev", "Gaming", "Other")

    val allPacks = remember(userPacks, cloudPacks, currentTab) {
        if (currentTab == "my_packs") {
            userPacks
        } else {
            val combined = mutableListOf<CommunityPack>()
            combined.addAll(userPacks)
            combined.addAll(cloudPacks.filter { cp -> combined.none { it.id == cp.id } })
            combined.addAll(curatedCommunityPacks(context).filter { cp -> combined.none { it.id == cp.id } })
            combined
        }
    }

    val filteredPacks = remember(allPacks, searchQuery, selectedCategory) {
        allPacks.filter { pack ->
            val matchCat = selectedCategory == "All" ||
                    pack.category.contains(selectedCategory, ignoreCase = true) ||
                    (selectedCategory == "Entertainment" && (pack.category.contains("Movie", ignoreCase = true) || pack.category.contains("TV", ignoreCase = true)))
            val matchQuery = searchQuery.isEmpty() ||
                    pack.name.contains(searchQuery, ignoreCase = true) ||
                    pack.description.contains(searchQuery, ignoreCase = true) ||
                    pack.tags.any { it.contains(searchQuery, ignoreCase = true) } ||
                    pack.sites.any { it.title.contains(searchQuery, ignoreCase = true) || it.domain.contains(searchQuery, ignoreCase = true) }
            matchCat && matchQuery
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.ds_bg_app,
        tonalElevation = 0.dp,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = ApexTokens.Radius.sheet, topEnd = ApexTokens.Radius.sheet)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
            // Elegant Frosted-Style Grabber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.5.dp)
                        .clip(CircleShape)
                        .background(colors.ds_separator.copy(alpha = 0.6f))
                )
            }

            // Top Header: App-Store Style Large Title + Glass Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.packs_title),
                        style = ApexTokens.Typography.largeTitle.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = colors.ds_text_primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.packs_subtitle),
                        style = ApexTokens.Typography.subhead.copy(fontSize = 13.sp),
                        color = colors.ds_text_secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // + Create Pack Pill (Tactile Scale)
                    val createSource = remember { MutableInteractionSource() }
                    val isCreatePressed by createSource.collectIsPressedAsState()
                    val createScale by animateFloatAsState(if (isCreatePressed) 0.95f else 1f, spring(stiffness = Spring.StiffnessMediumLow))

                    Box(
                        modifier = Modifier
                            .scale(createScale)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(colors.ds_tint)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                showCreateSheet = true
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_create),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Done / Close Circle Button — 48dp of touch, 34dp of circle.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.ds_fill_control),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.a11y_close),
                                tint = colors.ds_text_secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Segmented Control: Discover vs My Packs (iOS Apple-tier pill)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.ds_bg_surface)
                        .border(0.5.dp, colors.ds_separator.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("discover" to stringResource(R.string.packs_tab_discover), "my_packs" to stringResource(R.string.packs_tab_my_packs, userPacks.size)).forEach { (tabId, label) ->
                        val isSelected = currentTab == tabId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSelected) colors.ds_fill_control else Color.Transparent)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    currentTab = tabId
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) colors.ds_text_primary else colors.ds_text_secondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar (Polished Input with subtle border & clear button)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.ds_bg_surface)
                    .border(0.5.dp, colors.ds_separator.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.a11y_search),
                        tint = colors.ds_text_secondary.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        cursorBrush = SolidColor(colors.ds_tint),
                        textStyle = ApexTokens.Typography.body.copy(
                            color = colors.ds_text_primary,
                            fontSize = 14.sp
                        ),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.packs_search_hint),
                                    style = ApexTokens.Typography.body.copy(fontSize = 14.sp),
                                    color = colors.ds_text_secondary.copy(alpha = 0.7f)
                                )
                            }
                            innerTextField()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        TouchTarget(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { searchQuery = "" }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(colors.ds_fill_control),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.a11y_clear),
                                    tint = colors.ds_text_secondary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Category Filter Pills (Only in Discover tab)
            if (currentTab == "discover") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { cat ->
                        val isSelected = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                .background(if (isSelected) colors.ds_tint else colors.ds_bg_surface)
                                .border(
                                    0.5.dp,
                                    if (isSelected) Color.Transparent else colors.ds_separator.copy(alpha = 0.6f),
                                    RoundedCornerShape(ApexTokens.Radius.pill)
                                )
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    selectedCategory = cat
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = communityCategoryLabel(cat),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else colors.ds_text_primary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Packs Feed / List
            if (filteredPacks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 30.dp, vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = if (currentTab == "my_packs") "📦" else "🔍", fontSize = 42.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (currentTab == "my_packs") stringResource(R.string.packs_empty_mine_title) else stringResource(R.string.packs_empty_search_title),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (currentTab == "my_packs") stringResource(R.string.packs_empty_mine_message) else stringResource(R.string.packs_empty_search_message),
                            fontSize = 13.sp,
                            color = colors.ds_text_secondary,
                            textAlign = TextAlign.Center
                        )
                        if (currentTab == "my_packs") {
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                    .background(colors.ds_tint)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        showCreateSheet = true
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text(text = stringResource(R.string.packs_create_first), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filteredPacks, key = { it.id }) { pack ->
                        val isInstalled = groups.any { it.id == "pack-${pack.id}" || it.name.equals(pack.name, ignoreCase = true) }

                        CommunityPackCard(
                            pack = pack,
                            isInstalled = isInstalled,
                            onToggleInstall = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                if (isInstalled) {
                                    groups.removeAll { it.id == "pack-${pack.id}" || it.name.equals(pack.name, ignoreCase = true) }
                                    toastState.show(context.getString(R.string.packs_toast_removed, pack.name), ToastUrgency.INFO)
                                } else {
                                    groups.add(
                                        SiteGroup(
                                            id = "pack-${pack.id}",
                                            name = pack.name,
                                            emoji = pack.emoji,
                                            color = pack.accentColor,
                                            sites = pack.sites.toMutableList()
                                        )
                                    )
                                    toastState.show(context.getString(R.string.packs_toast_added, pack.name), ToastUrgency.SUCCESS)
                                }
                            },
                            onDelete = if (pack.isUserCreated) {
                                {
                                    // Only claim success when the write actually landed.
                                    val saved = UserPacksManager.deleteUserPack(context, pack.id)
                                    if (saved) userPacksVersion++
                                    toastState.show(
                                        context.getString(
                                            if (saved) R.string.packs_toast_deleted
                                            else R.string.packs_toast_save_failed
                                        ),
                                        if (saved) ToastUrgency.INFO else ToastUrgency.ERROR
                                    )
                                }
                            } else null
                        )
                    }
                }
            }
        }

        ApexSheetToastOverlay(
            state = toastState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        )
    }
}

    if (showCreateSheet) {
        CreatePackSheet(
            onDismiss = { showCreateSheet = false },
            onPackCreated = { newPack ->
                val saved = UserPacksManager.saveUserPack(context, newPack)
                if (saved) {
                    userPacksVersion++
                    showCreateSheet = false
                    currentTab = "my_packs"
                    toastState.show(
                        context.getString(R.string.packs_toast_created, newPack.name),
                        ToastUrgency.SUCCESS
                    )
                } else {
                    // Keep the sheet open so the pack can be retried instead of vanishing.
                    toastState.show(
                        context.getString(R.string.packs_toast_save_failed),
                        ToastUrgency.ERROR
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityPackCard(
    pack: CommunityPack,
    isInstalled: Boolean,
    onToggleInstall: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = LocalApexColors.current
    val context = LocalContext.current
    val view = LocalView.current

    var isLiked by remember(pack.id) { mutableStateOf(UserPacksManager.isLiked(context, pack.id)) }
    val initialLikesInt = remember(pack.likes) {
        pack.likes.replace("k", "000").replace(".", "").toIntOrNull() ?: 100
    }
    var currentLikesCount by remember(pack.id) { mutableIntStateOf(initialLikesInt + if (isLiked) 1 else 0) }

    val cardShape = RoundedCornerShape(20.dp)
    val accentGlow = pack.accentColor.copy(alpha = 0.08f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.ds_bg_surface)
            .border(0.5.dp, colors.ds_separator.copy(alpha = 0.7f), cardShape)
            .padding(16.dp)
    ) {
        // Top Row: Emoji Icon (Squircle), Name & Author, Install Action Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Squircle Emoji Icon with concentric radius & soft border
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pack.accentColor.copy(alpha = 0.18f))
                    .border(0.5.dp, pack.accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = pack.emoji, fontSize = 24.sp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = pack.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ds_text_primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (pack.isCloud) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.ds_tint.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.packs_badge_cloud),
                                fontSize = 10.sp,
                                color = colors.ds_tint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${pack.authorEmoji} ${pack.author}",
                        fontSize = 12.sp,
                        color = colors.ds_text_secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (pack.verified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(colors.ds_tint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = " · " + communityCategoryLabel(pack.category),
                        fontSize = 12.sp,
                        color = colors.ds_text_secondary.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Install / Added Button with Animated Spring Press
            val installSource = remember { MutableInteractionSource() }
            val isInstallPressed by installSource.collectIsPressedAsState()
            val installScale by animateFloatAsState(if (isInstallPressed) 0.93f else 1f, spring(stiffness = Spring.StiffnessMediumLow))

            Box(
                modifier = Modifier
                    .scale(installScale)
                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                    .background(if (isInstalled) colors.ds_fill_control else colors.ds_tint)
                    .border(
                        0.5.dp,
                        if (isInstalled) colors.ds_separator.copy(alpha = 0.5f) else Color.Transparent,
                        RoundedCornerShape(ApexTokens.Radius.pill)
                    )
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onToggleInstall()
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isInstalled) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.ds_green,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.packs_added),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ds_text_primary
                        )
                    } else {
                        Text(
                            text = "+ Add",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Description
        if (pack.description.isNotEmpty()) {
            Text(
                text = pack.description,
                fontSize = 13.sp,
                color = colors.ds_text_secondary,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Sites Preview Badges: clean pill chips with favicon dots & host names
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            pack.sites.forEach { site ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.ds_bg_fill)
                        .border(0.5.dp, colors.ds_separator.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(site.brandColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = site.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ds_text_primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Footer Metadata: Site Count, Likes, Installs, Actions (Delete / Share)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sites Count Badge
                Text(
                    text = pluralStringResource(R.plurals.sites_count, pack.sites.size, pack.sites.size),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ds_tint
                )

                // Installs Counter
                Text(
                    text = stringResource(R.string.packs_installs, pack.installs),
                    fontSize = 11.sp,
                    color = colors.ds_text_secondary
                )

                // Like Button (Interactive Heart)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            val nowLiked = UserPacksManager.toggleLike(context, pack.id)
                            isLiked = nowLiked
                            currentLikesCount += if (nowLiked) 1 else -1
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(R.string.a11y_like),
                        tint = if (isLiked) Color(0xFFFF2D55) else colors.ds_text_secondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "$currentLikesCount",
                        fontSize = 11.sp,
                        color = if (isLiked) Color(0xFFFF2D55) else colors.ds_text_secondary,
                        fontWeight = if (isLiked) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }

            // Right-aligned Actions: Share / Delete
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Share Action
                TouchTarget(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                val sitesText = pack.sites.joinToString("\n") { "• ${it.title}: ${it.url}" }
                                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.packs_share_subject, pack.name))
                                putExtra(Intent.EXTRA_TEXT, context.getString(R.string.packs_share_body, pack.name, pack.emoji, pack.description, sitesText))
                            }
                            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.packs_share_chooser)))
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.ds_bg_fill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.a11y_share),
                            tint = colors.ds_text_secondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                if (onDelete != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    TouchTarget(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onDelete()
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF3B30).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.a11y_delete),
                                tint = Color(0xFFFF3B30),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatePackSheet(
    onDismiss: () -> Unit,
    onPackCreated: (CommunityPack) -> Unit
) {
    val colors = LocalApexColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var packName by remember { mutableStateOf("") }
    var authorHandle by remember { mutableStateOf("@") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Entertainment") }
    var selectedEmoji by remember { mutableStateOf("📦") }
    var selectedColor by remember { mutableStateOf(Color(0xFFAF52DE)) }

    // Minimum requirements agreement
    var confirmedRequirements by remember { mutableStateOf(false) }
    var showRequirementsHelp by remember { mutableStateOf(false) }

    // Creation source tab: "tabs", "bookmarks", "manual"
    var sourceTab by remember { mutableStateOf("tabs") }

    // Sites currently added to pack
    val sites = remember { mutableStateListOf<QuickAccessSite>() }

    // Manual Entry Fields
    var manualTitle by remember { mutableStateOf("") }
    var manualUrl by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }

    // Open Tabs state
    val activity = context as? WebBrowserActivity
    val openTabs = remember {
        activity?.tabsManager?.allTabs?.mapNotNull { tab ->
            val u = tab.url ?: return@mapNotNull null
            val t = tab.title.ifEmpty { u }
            if (u.startsWith("http://") || u.startsWith("https://")) {
                t to u
            } else null
        } ?: emptyList()
    }
    val selectedOpenTabs = remember { mutableStateListOf<Pair<String, String>>() }

    // Bookmarks state
    val bookmarks = remember { mutableStateListOf<Bookmark.Entry>() }
    val selectedBookmarks = remember { mutableStateListOf<Bookmark.Entry>() }
    LaunchedEffect(Unit) {
        activity?.bookmarkManager?.getAllBookmarksSorted()
            ?.subscribeOn(Schedulers.io())
            ?.observeOn(AndroidSchedulers.mainThread())
            ?.subscribe({ list ->
                bookmarks.clear()
                bookmarks.addAll(list)
            }, {})
    }

    val emojiChoices = listOf("📦", "🎬", "📺", "⛩️", "📚", "⚽", "💻", "🎮", "🎧", "☕", "🛍️", "⚡", "🎨", "🚀")
    val colorChoices = listOf(
        Color(0xFFAF52DE), Color(0xFF007AFF), Color(0xFF34C759),
        Color(0xFFFF9500), Color(0xFFFF2D55), Color(0xFF5856D6),
        Color(0xFFE50914), Color(0xFF06D6A0)
    )
    val categoryChoices = listOf("Entertainment", "Anime & Manga", "Reading", "Sports", "Study", "Dev", "Gaming", "Other")

    var isPublishingToCloud by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.ds_bg_app,
        tonalElevation = 0.dp,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = ApexTokens.Radius.sheet, topEnd = ApexTokens.Radius.sheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Sheet Grabber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.5.dp)
                        .clip(CircleShape)
                        .background(colors.ds_separator.copy(alpha = 0.6f))
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.packs_create_title),
                        style = ApexTokens.Typography.largeTitle.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = colors.ds_text_primary
                    )
                    Text(
                        text = stringResource(R.string.packs_create_subtitle),
                        style = ApexTokens.Typography.subhead.copy(fontSize = 13.sp),
                        color = colors.ds_text_secondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.ds_fill_control),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.a11y_close),
                            tint = colors.ds_text_secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quality & Safety Guidelines Banner
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.ds_bg_surface)
                            .border(0.5.dp, colors.ds_tint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "🛡️", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.packs_standards_title),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ds_text_primary
                                )
                            }
                            Text(
                                text = if (showRequirementsHelp) stringResource(R.string.packs_requirements_hide) else stringResource(R.string.packs_requirements_review),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.ds_tint,
                                modifier = Modifier.clickable { showRequirementsHelp = !showRequirementsHelp }
                            )
                        }

                        AnimatedVisibility(visible = showRequirementsHelp) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                listOf(
                                    stringResource(R.string.packs_rule_free),
                                    stringResource(R.string.packs_rule_geo),
                                    stringResource(R.string.packs_rule_mobile),
                                    stringResource(R.string.packs_rule_ads),
                                    stringResource(R.string.packs_rule_easy)
                                ).forEach { req ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(text = "•", color = colors.ds_tint, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = req, fontSize = 12.sp, color = colors.ds_text_secondary)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { confirmedRequirements = !confirmedRequirements }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = confirmedRequirements,
                                onCheckedChange = { confirmedRequirements = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.ds_tint,
                                    uncheckedColor = colors.ds_text_secondary
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.packs_standards_ack),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (confirmedRequirements) colors.ds_text_primary else colors.ds_text_secondary
                            )
                        }
                    }
                }

                // Pack Details (Name, Author, Description)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.ds_bg_surface)
                            .border(0.5.dp, colors.ds_separator.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text(text = stringResource(R.string.packs_section_info), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_primary)
                        Spacer(modifier = Modifier.height(12.dp))

                        // Pack Name
                        Text(text = stringResource(R.string.packs_field_name), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = packName,
                            onValueChange = { packName = it },
                            singleLine = true,
                            cursorBrush = SolidColor(colors.ds_tint),
                            textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary, fontSize = 14.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.ds_bg_fill)
                                .padding(10.dp),
                            decorationBox = { inner ->
                                if (packName.isEmpty()) Text(stringResource(R.string.packs_hint_name), color = colors.ds_text_secondary, fontSize = 14.sp)
                                inner()
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Author Handle
                        Text(text = stringResource(R.string.packs_field_handle), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = authorHandle,
                            onValueChange = { authorHandle = it },
                            singleLine = true,
                            cursorBrush = SolidColor(colors.ds_tint),
                            textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary, fontSize = 14.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.ds_bg_fill)
                                .padding(10.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Description
                        Text(text = stringResource(R.string.packs_field_description), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicTextField(
                            value = description,
                            onValueChange = { description = it },
                            cursorBrush = SolidColor(colors.ds_tint),
                            textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary, fontSize = 14.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.ds_bg_fill)
                                .padding(10.dp),
                            decorationBox = { inner ->
                                if (description.isEmpty()) Text(stringResource(R.string.packs_hint_description), color = colors.ds_text_secondary, fontSize = 13.sp)
                                inner()
                            }
                        )
                    }
                }

                // Emoji & Accent Color Selection
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.ds_bg_surface)
                            .border(0.5.dp, colors.ds_separator.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text(text = stringResource(R.string.packs_section_appearance), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_primary)
                        Spacer(modifier = Modifier.height(10.dp))

                        // Emoji Selector
                        Text(text = stringResource(R.string.packs_field_icon), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(emojiChoices) { emo ->
                                val isSel = emo == selectedEmoji
                                TouchTarget(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedEmoji = emo }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSel) selectedColor.copy(alpha = 0.25f) else colors.ds_bg_fill)
                                            .border(if (isSel) 1.5.dp else 0.dp, if (isSel) selectedColor else Color.Transparent, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = emo, fontSize = 20.sp)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Color Selector
                        Text(text = stringResource(R.string.packs_field_color), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(colorChoices) { col ->
                                val isSel = col == selectedColor
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { selectedColor = col },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(col)
                                            .border(if (isSel) 2.5.dp else 0.dp, if (isSel) Color.White else Color.Transparent, CircleShape)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Category Selector
                        Text(text = stringResource(R.string.packs_field_category), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categoryChoices) { cat ->
                                val isSel = cat == selectedCategory
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                        .background(if (isSel) colors.ds_tint else colors.ds_bg_fill)
                                        .clickable { selectedCategory = cat }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = communityCategoryLabel(cat),
                                        fontSize = 12.sp,
                                        color = if (isSel) Color.White else colors.ds_text_primary,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                // Add Sites to Pack (3 Sources: Open Tabs, Bookmarks, Manual)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.ds_bg_surface)
                            .border(0.5.dp, colors.ds_separator.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = stringResource(R.string.packs_sites_in_pack, sites.size), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_primary)
                            Text(text = stringResource(R.string.packs_min_sites), fontSize = 11.sp, color = colors.ds_text_secondary)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Source Tabs (Tabs, Bookmarks, Manual)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.ds_bg_fill)
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            listOf("tabs" to stringResource(R.string.packs_source_tabs), "bookmarks" to stringResource(R.string.packs_source_bookmarks), "manual" to stringResource(R.string.packs_source_manual)).forEach { (tabId, label) ->
                                val isSel = sourceTab == tabId
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) colors.ds_bg_surface else Color.Transparent)
                                        .clickable { sourceTab = tabId },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) colors.ds_text_primary else colors.ds_text_secondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        when (sourceTab) {
                            "tabs" -> {
                                if (openTabs.isEmpty()) {
                                    Text(stringResource(R.string.packs_no_tabs), fontSize = 12.sp, color = colors.ds_text_secondary)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        openTabs.forEach { (t, u) ->
                                            val alreadyAdded = sites.any { it.url == u }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (alreadyAdded) colors.ds_tint.copy(alpha = 0.12f) else colors.ds_bg_fill)
                                                    .clickable {
                                                        if (alreadyAdded) {
                                                            sites.removeAll { it.url == u }
                                                        } else {
                                                            val clean = PackSafety.cleanUrl(u)
                                                            val host = Uri.parse(clean).host ?: "site"
                                                            sites.add(QuickAccessSite(t.take(20), clean, host, selectedColor))
                                                        }
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(text = if (alreadyAdded) "✓" else "+", color = colors.ds_tint, fontWeight = FontWeight.Bold)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(text = t, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.ds_text_primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(text = u, fontSize = 11.sp, color = colors.ds_text_secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            "bookmarks" -> {
                                if (bookmarks.isEmpty()) {
                                    Text(stringResource(R.string.packs_no_bookmarks), fontSize = 12.sp, color = colors.ds_text_secondary)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        bookmarks.take(20).forEach { bm ->
                                            val alreadyAdded = sites.any { it.url == bm.url }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (alreadyAdded) colors.ds_tint.copy(alpha = 0.12f) else colors.ds_bg_fill)
                                                    .clickable {
                                                        if (alreadyAdded) {
                                                            sites.removeAll { it.url == bm.url }
                                                        } else {
                                                            val clean = PackSafety.cleanUrl(bm.url)
                                                            val host = Uri.parse(clean).host ?: "site"
                                                            sites.add(QuickAccessSite(bm.title.take(20), clean, host, selectedColor))
                                                        }
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(text = if (alreadyAdded) "✓" else "+", color = colors.ds_tint, fontWeight = FontWeight.Bold)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(text = bm.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.ds_text_primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(text = bm.url, fontSize = 11.sp, color = colors.ds_text_secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            "manual" -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BasicTextField(
                                        value = manualTitle,
                                        onValueChange = { manualTitle = it },
                                        singleLine = true,
                                        cursorBrush = SolidColor(colors.ds_tint),
                                        textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary, fontSize = 13.sp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.ds_bg_fill)
                                            .padding(10.dp),
                                        decorationBox = { inner ->
                                            if (manualTitle.isEmpty()) Text(stringResource(R.string.packs_hint_site_name), color = colors.ds_text_secondary, fontSize = 13.sp)
                                            inner()
                                        }
                                    )
                                    BasicTextField(
                                        value = manualUrl,
                                        onValueChange = {
                                            manualUrl = it
                                            manualError = null
                                        },
                                        singleLine = true,
                                        cursorBrush = SolidColor(colors.ds_tint),
                                        textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary, fontSize = 13.sp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.ds_bg_fill)
                                            .padding(10.dp),
                                        decorationBox = { inner ->
                                            if (manualUrl.isEmpty()) Text(stringResource(R.string.packs_hint_site_url), color = colors.ds_text_secondary, fontSize = 13.sp)
                                            inner()
                                        }
                                    )
                                    if (manualError != null) {
                                        Text(text = manualError ?: "", color = Color(0xFFFF3B30), fontSize = 11.sp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.ds_tint)
                                            .clickable {
                                                val clean = PackSafety.cleanUrl(manualUrl)
                                                val (valid, err) = PackSafety.validateUrl(context, clean)
                                                if (!valid) {
                                                    manualError = err
                                                } else {
                                                    val host = Uri.parse(clean).host ?: "site"
                                                    val name = if (manualTitle.isNotBlank()) manualTitle else host
                                                    sites.add(QuickAccessSite(name, clean, host, selectedColor))
                                                    manualTitle = ""
                                                    manualUrl = ""
                                                    manualError = null
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(text = stringResource(R.string.packs_add_link), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // Added Sites Chips
                        if (sites.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = stringResource(R.string.packs_sites_added), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.ds_text_secondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sites.forEach { st ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.ds_bg_fill)
                                            .padding(start = 8.dp, end = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = st.title, fontSize = 12.sp, color = colors.ds_text_primary)
                                            // the visual dot is 12 dp, the tap target is the full 48 dp square
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { sites.remove(st) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = stringResource(R.string.a11y_remove),
                                                    tint = colors.ds_text_secondary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Publish / Save Actions
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                val canSubmit = packName.isNotBlank() && sites.size >= 2 && confirmedRequirements

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Save Locally
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(if (canSubmit) colors.ds_fill_control else colors.ds_fill_control.copy(alpha = 0.4f))
                            .clickable(enabled = canSubmit) {
                                val newPack = CommunityPack(
                                    id = "pack-${System.currentTimeMillis()}",
                                    name = packName.trim(),
                                    emoji = selectedEmoji,
                                    accentColor = selectedColor,
                                    category = selectedCategory,
                                    author = if (authorHandle.length > 1) authorHandle else "@user",
                                    authorEmoji = "👤",
                                    verified = false,
                                    description = description.trim(),
                                    installs = "0",
                                    likes = "0",
                                    updated = "Just now",
                                    tags = listOf(selectedCategory.lowercase()),
                                    sites = sites.toList(),
                                    isUserCreated = true,
                                    isCloud = false
                                )
                                onPackCreated(newPack)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.packs_save_locally),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canSubmit) colors.ds_text_primary else colors.ds_text_secondary
                        )
                    }

                    // Publish to Cloud
                    Box(
                        modifier = Modifier
                            .weight(1.4f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(if (canSubmit && !isPublishingToCloud) colors.ds_tint else colors.ds_tint.copy(alpha = 0.4f))
                            .clickable(enabled = canSubmit && !isPublishingToCloud) {
                                isPublishingToCloud = true
                                val newPack = CommunityPack(
                                    id = "pack-${System.currentTimeMillis()}",
                                    name = packName.trim(),
                                    emoji = selectedEmoji,
                                    accentColor = selectedColor,
                                    category = selectedCategory,
                                    author = if (authorHandle.length > 1) authorHandle else "@creator",
                                    authorEmoji = "🌟",
                                    verified = false,
                                    description = description.trim(),
                                    installs = "1",
                                    likes = "1",
                                    updated = "Just now",
                                    tags = listOf(selectedCategory.lowercase()),
                                    sites = sites.toList(),
                                    isUserCreated = true,
                                    isCloud = true
                                )
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        SupabasePacksService.uploadPack(newPack)
                                    }
                                    isPublishingToCloud = false
                                    onPackCreated(newPack)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isPublishingToCloud) stringResource(R.string.packs_publishing) else stringResource(R.string.packs_publish_cloud),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

fun curatedCommunityPacks(context: Context): List<CommunityPack> = listOf(
    CommunityPack(
        id = "pack_apex_cinema",
        name = context.getString(R.string.packs_curated_cinema_title),
        emoji = "🎬",
        accentColor = Color(0xFFE50914),
        category = "Entertainment",
        author = "@apex",
        authorEmoji = "🐱",
        verified = true,
        description = context.getString(R.string.packs_curated_cinema_desc),
        installs = "14.2k",
        likes = "3.8k",
        updated = "Today",
        tags = listOf("movies", "cinema", "streaming"),
        sites = listOf(
            QuickAccessSite("Netflix", "https://netflix.com", "netflix.com", Color(0xFFE50914)),
            QuickAccessSite("Prime Video", "https://primevideo.com", "primevideo.com", Color(0xFF00A8E1)),
            QuickAccessSite("Disney+", "https://disneyplus.com", "disneyplus.com", Color(0xFF113CCF)),
            QuickAccessSite("Max", "https://max.com", "max.com", Color(0xFF002BE7)),
            QuickAccessSite("Apple TV", "https://tv.apple.com", "tv.apple.com", Color(0xFF101010)),
            QuickAccessSite("JustWatch", "https://justwatch.com", "justwatch.com", Color(0xFF2E7D32))
        )
    ),
    CommunityPack(
        id = "pack_apex_tv_shows",
        name = context.getString(R.string.packs_curated_tv_title),
        emoji = "📺",
        accentColor = Color(0xFF007AFF),
        category = "Entertainment",
        author = "@apex",
        authorEmoji = "🐱",
        verified = true,
        description = context.getString(R.string.packs_curated_tv_desc),
        installs = "11.8k",
        likes = "2.9k",
        updated = "Today",
        tags = listOf("tv", "series", "binge", "shows"),
        sites = listOf(
            QuickAccessSite("Trakt", "https://trakt.tv", "trakt.tv", Color(0xFFED1C24)),
            QuickAccessSite("IMDb", "https://imdb.com", "imdb.com", Color(0xFFF5C518)),
            QuickAccessSite("Rotten Tomatoes", "https://rottentomatoes.com", "rottentomatoes.com", Color(0xFFFA320A)),
            QuickAccessSite("JustWatch", "https://justwatch.com", "justwatch.com", Color(0xFF2E7D32)),
            QuickAccessSite("TV Guide", "https://tvguide.com", "tvguide.com", Color(0xFF0057B8)),
            QuickAccessSite("TheTVDB", "https://thetvdb.com", "thetvdb.com", Color(0xFF3C9CD2))
        )
    ),
    CommunityPack(
        id = "pack_apex_anime_manga",
        name = context.getString(R.string.packs_curated_anime_title),
        emoji = "⛩️",
        accentColor = Color(0xFFFF2D55),
        category = "Anime & Manga",
        author = "@apex",
        authorEmoji = "🐱",
        verified = true,
        description = context.getString(R.string.packs_curated_anime_desc),
        installs = "22.4k",
        likes = "5.6k",
        updated = "Today",
        tags = listOf("anime", "manga", "otaku"),
        sites = listOf(
            QuickAccessSite("Crunchyroll", "https://crunchyroll.com", "crunchyroll.com", Color(0xFFF47521)),
            QuickAccessSite("HIDIVE", "https://hidive.com", "hidive.com", Color(0xFF00A3E0)),
            QuickAccessSite("WEBTOON", "https://webtoons.com", "webtoons.com", Color(0xFF00D564)),
            QuickAccessSite("MyAnimeList", "https://myanimelist.net", "myanimelist.net", Color(0xFF2E51A2)),
            QuickAccessSite("AniList", "https://anilist.co", "anilist.co", Color(0xFF0B1622)),
            QuickAccessSite("Anime News Network", "https://animenewsnetwork.com", "animenewsnetwork.com", Color(0xFF1F2C46))
        )
    ),
    CommunityPack(
        id = "pack_apex_open_books",
        name = context.getString(R.string.packs_curated_books_title),
        emoji = "📚",
        accentColor = Color(0xFF5856D6),
        category = "Reading",
        author = "@apex",
        authorEmoji = "🐱",
        verified = true,
        description = context.getString(R.string.packs_curated_books_desc),
        installs = "9.5k",
        likes = "2.1k",
        updated = "Yesterday",
        tags = listOf("books", "reading", "ebooks", "library"),
        sites = listOf(
            QuickAccessSite("Open Library", "https://openlibrary.org", "openlibrary.org", Color(0xFF4A90E2)),
            QuickAccessSite("Project Gutenberg", "https://www.gutenberg.org", "gutenberg.org", Color(0xFF7B1FA2)),
            QuickAccessSite("Standard Ebooks", "https://standardebooks.org", "standardebooks.org", Color(0xFF388E3C)),
            QuickAccessSite("ManyBooks", "https://manybooks.net", "manybooks.net", Color(0xFFF57C00)),
            QuickAccessSite("LibriVox Audiobooks", "https://librivox.org", "librivox.org", Color(0xFFD32F2F))
        )
    ),
    CommunityPack(
        id = "pack_apex_sports",
        name = context.getString(R.string.packs_curated_sports_title),
        emoji = "⚽",
        accentColor = Color(0xFF34C759),
        category = "Sports",
        author = "@apex",
        authorEmoji = "🐱",
        verified = true,
        description = context.getString(R.string.packs_curated_sports_desc),
        installs = "8.7k",
        likes = "1.9k",
        updated = "Today",
        tags = listOf("sports", "football", "live", "matches"),
        sites = listOf(
            QuickAccessSite("ESPN", "https://espn.com", "espn.com", Color(0xFFCC0000)),
            QuickAccessSite("BBC Sport", "https://bbc.com/sport", "bbc.com", Color(0xFFBB1919)),
            QuickAccessSite("Sky Sports", "https://skysports.com", "skysports.com", Color(0xFF00A0DE)),
            QuickAccessSite("Flashscore", "https://flashscore.com", "flashscore.com", Color(0xFFD71920)),
            QuickAccessSite("OneFootball", "https://onefootball.com", "onefootball.com", Color(0xFF00C853)),
            QuickAccessSite("The Athletic", "https://nytimes.com/athletic", "nytimes.com", Color(0xFF1A1A1A))
        )
    )
)
