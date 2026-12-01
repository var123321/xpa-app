package apex.browser.ui.ios.sheets

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.database.Bookmark
import apex.browser.database.HistoryEntry
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.compose.ui.res.stringResource
import apex.browser.R

/** Which tab is initially shown in the sheet */
enum class SheetTab { BOOKMARKS, HISTORY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksHistorySheet(
    initialTab: SheetTab = SheetTab.BOOKMARKS,
    bookmarks: List<Bookmark.Entry> = emptyList(),
    history: List<HistoryEntry> = emptyList(),
    onNavigate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Selected segment: 0 = Bookmarks, 1 = History
    var selectedSegment by remember { mutableIntStateOf(if (initialTab == SheetTab.BOOKMARKS) 0 else 1) }

    // History search query
    var searchQuery by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7),
        dragHandle = {
            // iOS-style pill drag indicator
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                    .background(if (dark) Color(0xFF48484A) else Color(0xFFC7C7CC))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 34.dp) // nav bar breathing room
        ) {
            // ── Sheet title
            Text(
                text = if (selectedSegment == 0) stringResource(R.string.action_bookmarks) else stringResource(R.string.action_history),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ds_text_primary,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 14.dp)
            )

            // ── Segment Control (iOS-style pill)
            IosSegmentControl(
                segments = listOf("⭐  " + stringResource(R.string.action_bookmarks), "🕒  " + stringResource(R.string.action_history)),
                selectedIndex = selectedSegment,
                onSelect = {
                    selectedSegment = it
                    searchQuery = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // ── History search field
            if (selectedSegment == 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = colors.ds_text_secondary,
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
                                fontSize = 15.sp
                            ),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        stringResource(R.string.history_placeholder),
                                        fontSize = 15.sp,
                                        color = colors.ds_text_secondary
                                    )
                                }
                                inner()
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ── Content list
            if (selectedSegment == 0) {
                BookmarksList(
                    bookmarks = bookmarks,
                    onNavigate = { url ->
                        onNavigate(url)
                        onDismiss()
                    }
                )
            } else {
                HistoryList(
                    history = history,
                    filter = searchQuery,
                    onNavigate = { url ->
                        onNavigate(url)
                        onDismiss()
                    }
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────
// iOS Segment Control
// ────────────────────────────────────────────────────────

@Composable
private fun IosSegmentControl(
    segments: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
            .padding(3.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            segments.forEachIndexed { idx, label ->
                val isSelected = idx == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                val view = LocalView.current

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) {
                                if (dark) Color(0xFF3A3A3C) else Color.White
                            } else Color.Transparent
                        )
                        .clickable(interactionSource = interaction, indication = null) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onSelect(idx)
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) colors.ds_text_primary else colors.ds_text_secondary
                    )
                }
            }
        }
    }
}

// ────────────────────────────────────────────────────────
// Bookmarks List
// ────────────────────────────────────────────────────────

@Composable
private fun BookmarksList(
    bookmarks: List<Bookmark.Entry>,
    onNavigate: (String) -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current

    if (bookmarks.isEmpty()) {
        EmptyState(stringResource(R.string.bookmarks_empty_title), stringResource(R.string.bookmarks_empty_message))
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(if (dark) Color(0xFF2C2C2E) else Color.White)
            )
        }
        itemsIndexed(bookmarks) { idx, bookmark ->
            val isLast = idx == bookmarks.lastIndex
            val shape = when {
                bookmarks.size == 1 -> RoundedCornerShape(12.dp)
                idx == 0 -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                else -> RoundedCornerShape(0.dp)
            }
            Column {
                EntryRow(
                    title = bookmark.title,
                    subtitle = urlHostOf(bookmark.url),
                    faviconUrl = "https://www.google.com/s2/favicons?domain=${urlHostOf(bookmark.url)}&sz=128",
                    emoji = "⭐",
                    shape = shape,
                    onClick = { onNavigate(bookmark.url) }
                )
                if (!isLast) {
                    Divider(
                        color = if (dark) Color(0xFF38383A) else Color(0xFFE5E5EA),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 68.dp)
                    )
                }
            }
        }
    }
}

// ────────────────────────────────────────────────────────
// History List  (grouped by day: Today / Yesterday / Earlier)
// ────────────────────────────────────────────────────────

@Composable
private fun HistoryList(
    history: List<HistoryEntry>,
    filter: String,
    onNavigate: (String) -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current

    val filtered = remember(history, filter) {
        if (filter.isBlank()) history
        else history.filter {
            it.title.contains(filter, ignoreCase = true) ||
                    it.url.contains(filter, ignoreCase = true)
        }
    }

    if (filtered.isEmpty()) {
        EmptyState(
            if (filter.isBlank()) stringResource(R.string.history_empty_title) else stringResource(R.string.search_no_results),
            if (filter.isBlank()) stringResource(R.string.history_empty_message) else stringResource(R.string.search_try_different)
        )
        return
    }

    // Bucket into Today / Yesterday / Earlier
    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val yesterdayStart = todayStart - 86_400_000L

    data class Section(val label: String, val entries: List<HistoryEntry>)

    val todayLabel = stringResource(R.string.history_today)
    val yesterdayLabel = stringResource(R.string.history_yesterday)
    val earlierLabel = stringResource(R.string.history_earlier)
    val sections = buildList<Section> {
        val today = filtered.filter { it.lastTimeVisited >= todayStart }
        val yesterday = filtered.filter { it.lastTimeVisited in yesterdayStart until todayStart }
        val earlier = filtered.filter { it.lastTimeVisited < yesterdayStart }
        if (today.isNotEmpty()) add(Section(todayLabel, today))
        if (yesterday.isNotEmpty()) add(Section(yesterdayLabel, yesterday))
        if (earlier.isNotEmpty()) add(Section(earlierLabel, earlier))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        sections.forEach { section ->
            item {
                Text(
                    text = section.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ds_text_secondary,
                    modifier = Modifier.padding(
                        start = 4.dp, top = if (section == sections.first()) 0.dp else 18.dp, bottom = 6.dp
                    )
                )
            }
            val entries = section.entries
            itemsIndexed(entries) { idx, entry ->
                val isLast = idx == entries.lastIndex
                val shape = when {
                    entries.size == 1 -> RoundedCornerShape(12.dp)
                    idx == 0 -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                    else -> RoundedCornerShape(0.dp)
                }
                Column {
                    EntryRow(
                        title = entry.title.ifEmpty { urlHostOf(entry.url) },
                        subtitle = urlHostOf(entry.url),
                        faviconUrl = "https://www.google.com/s2/favicons?domain=${urlHostOf(entry.url)}&sz=128",
                        emoji = "🌐",
                        shape = shape,
                        onClick = { onNavigate(entry.url) }
                    )
                    if (!isLast) {
                        Divider(
                            color = if (dark) Color(0xFF38383A) else Color(0xFFE5E5EA),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 68.dp)
                        )
                    }
                }
            }
        }
    }
}

// ────────────────────────────────────────────────────────
// Shared row composable  (inset-grouped iOS style)
// ────────────────────────────────────────────────────────

@Composable
private fun EntryRow(
    title: String,
    subtitle: String,
    faviconUrl: String,
    emoji: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current

    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val bgAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                color = (if (dark) Color(0xFF2C2C2E) else Color.White).let { base ->
                    // Slight highlight on press
                    if (isPressed) {
                        if (dark) Color(0xFF3A3A3C) else Color(0xFFF2F2F7)
                    } else base
                }
            )
            .clickable(interactionSource = interaction, indication = null) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Favicon squircle
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (dark) Color(0xFF3A3A3C) else Color(0xFFF2F2F7)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = faviconUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp)),
                error = null,     // falls back to placeholder automatically
                placeholder = null
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ds_text_primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotEmpty() && subtitle != title) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = colors.ds_text_secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // iOS chevron
        Text(
            text = "›",
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            color = colors.ds_text_secondary.copy(alpha = 0.4f)
        )
    }
}

// ────────────────────────────────────────────────────────
// Empty state
// ────────────────────────────────────────────────────────

@Composable
private fun EmptyState(title: String, subtitle: String) {
    val colors = LocalApexColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "📭", fontSize = 44.sp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.ds_text_primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = colors.ds_text_secondary
        )
    }
}

// ────────────────────────────────────────────────────────
// Helpers
// ────────────────────────────────────────────────────────

private fun urlHostOf(url: String): String {
    return try {
        java.net.URI(url).host?.removePrefix("www.") ?: url
    } catch (_: Exception) {
        url
    }
}
