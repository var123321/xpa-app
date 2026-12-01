package apex.browser.ui.ios.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import apex.browser.R
import apex.browser.database.HistoryEntry
import apex.browser.ui.BlurSupport
import apex.browser.ui.TouchTarget
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import apex.browser.ui.ios.toast.ApexSnackbarHost
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

data class PageInfo(
    val url: String,
    val title: String,
    val domain: String,
    val faviconUrl: String? = null
)

/** How many rows the recent-search card holds with an empty field / while typing. */
private const val RECENT_ROWS_IDLE = 6
private const val RECENT_ROWS_TYPING = 3

/**
 * The search screen presented above the address pill.
 *
 * One vertical scroller, sections stacked top-down:
 *
 *   - TOP HIT           — the "go to / search with <engine>" row for the typed text
 *   - RECENT SEARCHES   — always here (not only with an empty field): the queries that
 *                         match what is being typed first, then the newest ones
 *   - SUGGESTIONS       — live engine suggestions while typing
 *   - RECENTLY VISITED  — history shortcuts, when the field is still empty
 *
 * Insets: the activity consumes the window insets at its root (it lays the whole UI out
 * itself, moving `uiLayout`/the toolbar by margin), so Compose never receives them and
 * `statusBarsPadding()`/`imePadding()` are no-ops here — the screen used to start at y=0
 * and its first section sat under the status bar. The activity's own measurements are
 * passed in, with the raw root insets as a second source, and the larger one wins.
 */
@Composable
fun SearchScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    query: String = "",
    selectedEngine: SearchEngineItem = DEFAULT_SEARCH_ENGINES[0],
    currentPage: PageInfo? = null,
    isIncognito: Boolean = false,
    recentSearchesList: List<String> = emptyList(),
    visitedSitesList: List<HistoryEntry> = emptyList(),
    suggestionsList: List<String> = emptyList(),
    /** Status-bar height in dp, measured by the activity (Compose's insets are consumed). */
    statusBarTopPaddingDp: Float = 0f,
    /** Navigation-bar height in dp, measured by the activity. */
    navigationBarBottomPaddingDp: Float = 0f,
    onSelectEngine: (SearchEngineItem) -> Unit = {},
    onDeleteRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onDismiss: () -> Unit,
    onNavigate: (String) -> Unit,
    onFillQuery: (String) -> Unit = {}
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var linkCopied by remember { mutableStateOf(false) }

    // Back handler
    BackHandler {
        onDismiss()
    }

    val cleanQuery = query.trim()
    val isTyping = cleanQuery.isNotEmpty()

    // Status/navigation bar clearance. Two independent sources, biggest wins.
    val rootStatusBarTopDp = run {
        val insets = ViewCompat.getRootWindowInsets(view)
        val px = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top
            ?: insets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top
            ?: 0
        px / density.density
    }
    val rootNavigationBarDp = run {
        val insets = ViewCompat.getRootWindowInsets(view)
        val px = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())?.bottom
            ?: insets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom
            ?: 0
        px / density.density
    }
    val topInset = max(statusBarTopPaddingDp, rootStatusBarTopDp).dp
    val bottomInset = max(navigationBarBottomPaddingDp, rootNavigationBarDp).dp

    // Recent searches for this screen: matching ones first while typing (that is the most
    // likely intent), then the newest. The typed text itself is never repeated as a row.
    val recentRows = remember(recentSearchesList.toList(), cleanQuery) {
        if (!isTyping) {
            recentSearchesList
        } else {
            val matches = recentSearchesList.filter {
                it.contains(cleanQuery, ignoreCase = true) && !it.equals(cleanQuery, ignoreCase = true)
            }
            val rest = recentSearchesList.filter {
                matches.none { m -> m == it } && !it.equals(cleanQuery, ignoreCase = true)
            }
            matches + rest
        }
    }
    val recents = if (isIncognito) {
        emptyList()
    } else {
        recentRows.take(if (isTyping) RECENT_ROWS_TYPING else RECENT_ROWS_IDLE)
    }

    // Engine suggestions, minus anything already shown as the top hit or a recent search.
    val suggestions = suggestionsList
        .filter { !it.equals(cleanQuery, ignoreCase = true) }
        .filter { sug -> recents.none { it.equals(sug, ignoreCase = true) } }
        .distinctBy { it.lowercase() }
        .take(8)

    val bgMod = if (hazeState != null && BlurSupport.isAvailable(LocalContext.current)) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = HazeMaterials.regular()
        )
    } else {
        Modifier.background(colors.ds_bg_app.copy(alpha = 0.95f))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(bgMod)
            .background(colors.ds_bg_app.copy(alpha = if (dark) 0.92f else 0.88f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset, bottom = bottomInset)
                .padding(top = 10.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Stealth Banner if in incognito
            if (isIncognito) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                        .background(colors.ds_purple.copy(alpha = 0.15f))
                        .border(1.dp, colors.ds_purple.copy(alpha = 0.4f), RoundedCornerShape(ApexTokens.Radius.pill))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.search_overlay_stealth_banner),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ds_purple
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Branded Search Engine Chips Carousel
            SectionHeader(text = stringResource(R.string.search_overlay_section_engine))

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(DEFAULT_SEARCH_ENGINES) { eng ->
                    val isSelected = eng.id == selectedEngine.id
                    val brandColor = Color(eng.brandColorHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) brandColor.copy(alpha = 0.16f) else colors.ds_bg_surface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 0.5.dp,
                            color = if (isSelected) brandColor else colors.ds_separator
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onSelectEngine(eng)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Real brand mark (initial when it cannot be fetched) — the
                            // chip is transparent here so the logo sits on the chip face.
                            EngineMark(
                                engine = eng,
                                size = 20.dp,
                                tileColor = Color.Transparent,
                                markInset = 0f
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = eng.name,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) brandColor else colors.ds_text_primary
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = stringResource(R.string.search_overlay_active_engine),
                                    tint = brandColor,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main Content Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // 96dp clears the floating address pill, which overlaps this screen.
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 1. Current Webpage Card (field still empty, opened from a page)
                    if (!isTyping && currentPage != null && currentPage.url.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                    .background(colors.ds_bg_surface)
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(colors.ds_bg_fill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AsyncImage(
                                            model = currentPage.faviconUrl
                                                ?: "https://www.google.com/s2/favicons?domain=${currentPage.domain}&sz=128",
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentPage.title.ifEmpty { currentPage.domain },
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.ds_text_primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = currentPage.url.replace(Regex("^https?://"), ""),
                                            fontSize = 12.5.sp,
                                            color = colors.ds_text_secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Copy Link
                                    TouchTarget(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("URL", currentPage.url))
                                                linkCopied = true
                                                scope.launch {
                                                    delay(1500)
                                                    linkCopied = false
                                                }
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(colors.ds_fill_control),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (linkCopied) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = stringResource(R.string.search_overlay_copied),
                                                    tint = colors.ds_tint,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            } else {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_content_copy),
                                                    contentDescription = stringResource(R.string.search_overlay_copy_link),
                                                    tint = colors.ds_tint,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // Share
                                    TouchTarget(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                val sendIntent = android.content.Intent().apply {
                                                    action = android.content.Intent.ACTION_SEND
                                                    putExtra(android.content.Intent.EXTRA_TEXT, currentPage.url)
                                                    type = "text/plain"
                                                }
                                                context.startActivity(android.content.Intent.createChooser(sendIntent, context.getString(R.string.share_url_chooser)))
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(colors.ds_fill_control),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = stringResource(R.string.search_overlay_share),
                                                tint = colors.ds_tint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Top hit — what ENTER does with the typed text.
                    if (isTyping) {
                        item {
                            val isUrl = SearchLogic.isUrlInput(cleanQuery)
                            val brandColor = Color(selectedEngine.brandColorHex)
                            Column {
                                SectionHeader(text = stringResource(R.string.search_overlay_section_top_hit))
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                        .background(colors.ds_bg_surface)
                                        .clickable { onNavigate(cleanQuery) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isUrl) colors.ds_tint.copy(alpha = 0.15f)
                                                else brandColor.copy(alpha = 0.15f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isUrl) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_webpage),
                                                contentDescription = null,
                                                tint = colors.ds_tint,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            EngineMark(
                                                engine = selectedEngine,
                                                size = 26.dp,
                                                tileColor = Color.Transparent,
                                                markInset = 0f
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isUrl) stringResource(R.string.search_overlay_open_website_subtitle)
                                            else stringResource(R.string.search_overlay_search_with, selectedEngine.name),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isUrl) colors.ds_tint else brandColor
                                        )
                                        Text(
                                            text = cleanQuery,
                                            fontSize = 13.5.sp,
                                            color = colors.ds_text_primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Recent searches — always present (unless stealth), even while
                    //    typing, so the section cannot go missing on this screen.
                    if (recents.isNotEmpty()) {
                        item {
                            Column {
                                SectionHeader(
                                    text = stringResource(R.string.search_overlay_section_recent),
                                    trailing = {
                                        Text(
                                            text = stringResource(R.string.search_overlay_clear_all),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.ds_tint,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onClearRecentSearches() }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                SectionCard {
                                    recents.forEachIndexed { idx, q ->
                                        if (idx > 0) {
                                            Divider(
                                                color = colors.ds_separator,
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(start = 48.dp)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clickable { onNavigate(q) }
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_history),
                                                contentDescription = null,
                                                tint = colors.ds_text_secondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = q,
                                                fontSize = 15.5.sp,
                                                color = colors.ds_text_primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )

                                            // Arrow ↖ to fill field
                                            Box(
                                                modifier = Modifier
                                                    // 48dp: below this the row is a coin toss on a
                                                    // real thumb, and Material's minimum is 48.
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onFillQuery(q) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "↖",
                                                    fontSize = 17.sp,
                                                    color = colors.ds_text_secondary
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(4.dp))

                                            // Delete ✕ button
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onDeleteRecentSearch(q) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = stringResource(R.string.search_overlay_delete_search),
                                                    tint = colors.ds_text_secondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Live suggestions from the selected engine.
                    if (suggestions.isNotEmpty()) {
                        item {
                            Column {
                                SectionHeader(text = stringResource(R.string.search_overlay_section_suggestions))
                                Spacer(modifier = Modifier.height(6.dp))
                                SectionCard {
                                    suggestions.forEachIndexed { idx, sug ->
                                        if (idx > 0) {
                                            Divider(
                                                color = colors.ds_separator,
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(start = 48.dp)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .clickable { onNavigate(sug) }
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Search,
                                                contentDescription = null,
                                                tint = colors.ds_text_secondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))

                                            val matchIdx = sug.indexOf(cleanQuery, ignoreCase = true)
                                            val styled = buildAnnotatedString {
                                                if (matchIdx >= 0) {
                                                    append(sug.substring(0, matchIdx))
                                                    withStyle(SpanStyle(color = colors.ds_text_secondary, fontWeight = FontWeight.Normal)) {
                                                        append(sug.substring(matchIdx, matchIdx + cleanQuery.length))
                                                    }
                                                    withStyle(SpanStyle(color = colors.ds_text_primary, fontWeight = FontWeight.Bold)) {
                                                        append(sug.substring(matchIdx + cleanQuery.length))
                                                    }
                                                } else {
                                                    append(sug)
                                                }
                                            }

                                            Text(
                                                text = styled,
                                                fontSize = 15.5.sp,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            // Arrow ↖ to fill field
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onFillQuery(sug) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "↖",
                                                    fontSize = 17.sp,
                                                    color = colors.ds_text_secondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Recently visited sites (history), with an empty field.
                    if (!isTyping && visitedSitesList.isNotEmpty() && !isIncognito) {
                        item {
                            Column {
                                SectionHeader(text = stringResource(R.string.search_overlay_section_recently_visited))
                                Spacer(modifier = Modifier.height(6.dp))
                                SectionCard {
                                    visitedSitesList.take(6).forEachIndexed { idx, site ->
                                        if (idx > 0) {
                                            Divider(
                                                color = colors.ds_separator,
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(start = 52.dp)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .clickable { onNavigate(site.url) }
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val domain = SearchLogic.hostOf(site.url)
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(colors.ds_bg_fill),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AsyncImage(
                                                    model = "https://www.google.com/s2/favicons?domain=$domain&sz=128",
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = site.title.ifEmpty { domain },
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colors.ds_text_primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = domain,
                                                    fontSize = 12.sp,
                                                    color = colors.ds_text_secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
        }

        // Floating Craft Snackbar host
        ApexSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInset + 74.dp)
        )
    }
}

/**
 * A section caption — the small uppercase label above every card.
 *
 * The label and its card live in ONE list item so the 18dp section gap never lands
 * between a caption and its own rows (which read as a caption floating over the
 * previous card).
 */
@Composable
private fun SectionHeader(text: String, trailing: (@Composable () -> Unit)? = null) {
    val colors = LocalApexColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.ds_text_secondary,
            letterSpacing = 0.8.sp
        )
        trailing?.invoke()
    }
}

/** The shared rounded surface every list on this screen sits on. */
@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalApexColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ApexTokens.Radius.r14))
            .background(colors.ds_bg_surface),
        content = content
    )
}
