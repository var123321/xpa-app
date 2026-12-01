package apex.browser.ui.ios.home

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import apex.browser.R
import apex.browser.ui.ios.search.SearchLogic
import apex.browser.ui.TouchTarget
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import com.slapps.cupertino.CupertinoButton
import com.slapps.cupertino.CupertinoButtonDefaults

enum class ManageTab {
    GROUPS, WEBSITES, FAVORITES
}

val PRESET_GROUP_EMOJIS = listOf("⛩️", "🎬", "💻", "📚", "🎧", "🎮", "☕", "🛍️", "⚡", "🌟", "🎨", "🚀", "💡", "🌐")
val PRESET_GROUP_COLORS = listOf(
    Color(0xFF34C759), // Mint
    Color(0xFF007AFF), // Blue
    Color(0xFFFF9500), // Orange
    Color(0xFFFF2D55), // Pink
    Color(0xFFAF52DE), // Purple
    Color(0xFFFF3B30), // Red
    Color(0xFF30B0C7), // Teal
    Color(0xFF5856D6)  // Indigo
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageLibrarySheet(
    groups: SnapshotStateList<SiteGroup>,
    onDismiss: () -> Unit,
    onOpenCommunityPacks: () -> Unit,
    favorites: List<String> = emptyList(),
    onToggleFavorite: (String) -> Unit = {}
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var currentTab by remember { mutableStateOf(ManageTab.GROUPS) }
    var searchQuery by remember { mutableStateOf("") }

    // Dialog state for Add/Edit Group
    var showGroupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<SiteGroup?>(null) }
    var groupNameInput by remember { mutableStateOf("") }
    var groupEmojiInput by remember { mutableStateOf("⛩️") }
    var groupColorInput by remember { mutableStateOf(PRESET_GROUP_COLORS[0]) }

    // Dialog state for Add/Edit Site
    var showSiteDialog by remember { mutableStateOf(false) }
    var editingSite by remember { mutableStateOf<QuickAccessSite?>(null) }
    var editingSiteTargetGroupId by remember { mutableStateOf("") }
    var siteTitleInput by remember { mutableStateOf("") }
    var siteUrlInput by remember { mutableStateOf("") }
    var siteTargetGroupId by remember { mutableStateOf(groups.firstOrNull()?.id ?: "") }

    val totalWebsites = groups.sumOf { it.sites.size }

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
                .navigationBarsPadding()
        ) {
            // Handle Grabber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 5.dp)
                        .clip(RoundedCornerShape(2.5.dp))
                        .background(colors.ds_separator)
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The title block yields width to the Done chip: without the weight the
                // chip is pushed past the right edge and disappears from the screen (and
                // from the accessibility tree, leaving the sheet with no visible way out).
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = ApexTokens.Typography.largeTitle.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.02).sp
                        ),
                        color = colors.ds_text_primary
                    )
                    Text(
                        text = stringResource(R.string.library_subtitle),
                        style = ApexTokens.Typography.subhead,
                        color = colors.ds_text_secondary
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Done Button
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.ds_fill_control)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ds_tint
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // iOS Segmented Control (Groups vs Websites)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.ds_fill_control)
                    .padding(2.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Groups Tab
                    val isGroups = currentTab == ManageTab.GROUPS
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isGroups) colors.ds_bg_surface else Color.Transparent)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                currentTab = ManageTab.GROUPS
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.library_tab_groups, groups.size),
                            fontSize = 13.sp,
                            fontWeight = if (isGroups) FontWeight.SemiBold else FontWeight.Normal,
                            color = colors.ds_text_primary
                        )
                    }

                    // Websites Tab
                    val isWebsites = currentTab == ManageTab.WEBSITES
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isWebsites) colors.ds_bg_surface else Color.Transparent)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                currentTab = ManageTab.WEBSITES
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.library_tab_sites, totalWebsites),
                            fontSize = 13.sp,
                            fontWeight = if (isWebsites) FontWeight.SemiBold else FontWeight.Normal,
                            color = colors.ds_text_primary
                        )
                    }

                    // Favorites Tab — the discoverable / remote-friendly way to pin a site
                    val isFavorites = currentTab == ManageTab.FAVORITES
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isFavorites) colors.ds_bg_surface else Color.Transparent)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                currentTab = ManageTab.FAVORITES
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.library_tab_favorites, favorites.size),
                            fontSize = 12.5.sp,
                            fontWeight = if (isFavorites) FontWeight.SemiBold else FontWeight.Normal,
                            color = colors.ds_text_primary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (currentTab == ManageTab.GROUPS) {
                // GROUPS TAB CONTENT
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick Action Buttons
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // + New Group Button
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                    .background(colors.ds_tint)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        editingGroup = null
                                        groupNameInput = ""
                                        groupEmojiInput = "⛩️"
                                        groupColorInput = PRESET_GROUP_COLORS[0]
                                        showGroupDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.library_new_group),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }

                            // + Add Website Button
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                    .background(colors.ds_bg_surface)
                                    .border(1.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        editingSite = null
                                        siteTitleInput = ""
                                        siteUrlInput = ""
                                        siteTargetGroupId = groups.firstOrNull()?.id ?: ""
                                        showSiteDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = colors.ds_text_primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.library_add_site),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.ds_text_primary
                                    )
                                }
                            }
                        }
                    }

                    // Browse Community Packs Shortcut Card
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ApexTokens.Radius.r16))
                                .background(colors.ds_bg_surface)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onOpenCommunityPacks()
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.ds_purple),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "📦", fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.library_browse_packs),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.ds_text_primary
                                )
                                Text(
                                    text = stringResource(R.string.library_browse_packs_subtitle),
                                    fontSize = 12.sp,
                                    color = colors.ds_text_secondary
                                )
                            }
                            Text(
                                text = "›",
                                fontSize = 20.sp,
                                color = colors.ds_text_secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Section Header: YOUR GROUPS
                    item {
                        Text(
                            text = stringResource(R.string.library_groups_header, groups.size),
                            style = ApexTokens.Typography.caption,
                            color = colors.ds_text_secondary,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                        )
                    }

                    // List of Groups in Inset Grouped Card
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ApexTokens.Radius.r18))
                                .background(colors.ds_bg_surface)
                        ) {
                            groups.forEachIndexed { index, group ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(group.color),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = group.emoji, fontSize = 18.sp)
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.name,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.ds_text_primary
                                        )
                                        Text(
                                            text = pluralStringResource(R.plurals.websites_count, group.sites.size, group.sites.size),
                                            fontSize = 12.sp,
                                            color = colors.ds_text_secondary
                                        )
                                    }

                                    // Edit Group Button
                                    Box(
                                        modifier = Modifier
                                            // 48dp touch target; the 16dp glyph inside keeps the look.
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                editingGroup = group
                                                groupNameInput = group.name
                                                groupEmojiInput = group.emoji
                                                groupColorInput = group.color
                                                showGroupDialog = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = stringResource(R.string.a11y_edit_group),
                                            tint = colors.ds_text_secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    // Delete Group Button
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                groups.remove(group)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.a11y_delete_group),
                                            tint = colors.ds_red,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                if (index < groups.size - 1) {
                                    Divider(
                                        modifier = Modifier.padding(start = 62.dp),
                                        thickness = 0.5.dp,
                                        color = colors.ds_separator
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (currentTab == ManageTab.WEBSITES) {
                // WEBSITES TAB CONTENT
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    // Search Bar for Websites
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.ds_bg_surface),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.a11y_search),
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
                                            text = stringResource(R.string.library_search_site),
                                            style = ApexTokens.Typography.body.copy(fontSize = 15.sp),
                                            color = colors.ds_text_secondary
                                        )
                                    }
                                    inner()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // All Sites list
                    val allSitesWithGroup = remember(groups, searchQuery) {
                        groups.flatMap { g ->
                            g.sites.map { s -> Pair(s, g) }
                        }.filter { (s, _) ->
                            searchQuery.isEmpty() ||
                                    s.title.contains(searchQuery, ignoreCase = true) ||
                                    s.domain.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(ApexTokens.Radius.r18))
                                    .background(colors.ds_bg_surface)
                            ) {
                                allSitesWithGroup.forEachIndexed { idx, (site, group) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(site.brandColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = site.title.take(1).uppercase(),
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = site.title,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.ds_text_primary
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = site.domain,
                                                    fontSize = 12.sp,
                                                    color = colors.ds_text_secondary
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(group.color.copy(alpha = 0.15f))
                                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "${group.emoji} ${group.name}",
                                                        fontSize = 10.sp,
                                                        color = group.color,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }

                                        // Delete Site Button
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                    // Copy-on-write: replacing the group in the
                                                    // state list is what makes Compose recompose
                                                    // and the home screen's auto-save run.
                                                    val gIdx = groups.indexOfFirst { it.id == group.id }
                                                    if (gIdx >= 0) {
                                                        groups[gIdx] = group.copy(
                                                            sites = group.sites.filterNot { it == site }
                                                        )
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = stringResource(R.string.a11y_delete),
                                                tint = colors.ds_red,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    if (idx < allSitesWithGroup.size - 1) {
                                        Divider(
                                            modifier = Modifier.padding(start = 60.dp),
                                            thickness = 0.5.dp,
                                            color = colors.ds_separator
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // FAVORITES TAB CONTENT
                //
                // This is where the feature is *found*: one row per site with a tappable
                // star, reachable with a D-pad. Long-pressing a home tile does the same
                // thing, but only for someone who already knows the gesture.
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_star_hint),
                        style = ApexTokens.Typography.caption.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.ds_text_secondary,
                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
                    )

                    val favoriteSet = remember(favorites) { favorites.toHashSet() }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(ApexTokens.Radius.r18))
                                    .background(colors.ds_bg_surface)
                            ) {
                                val allSitesWithGroup = groups.flatMap { g ->
                                    g.sites.map { s -> Pair(s, g) }
                                }
                                allSitesWithGroup.forEachIndexed { idx, (site, group) ->
                                    val isFavorite = favoriteSet.contains(site.url)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(site.brandColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = site.title.take(1).uppercase(),
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(11.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = site.title,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ds_text_primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = group.name,
                                                fontSize = 11.sp,
                                                color = colors.ds_text_secondary
                                            )
                                        }

                                        // The star is its own focus target so a remote can
                                        // reach it; it sits in the row so the association
                                        // is obvious.
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                    onToggleFavorite(site.url)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                        Box(
                                            modifier = Modifier.size(36.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(
                                                    if (isFavorite) R.drawable.ic_star_full
                                                    else R.drawable.ic_favorite_outline
                                                ),
                                                contentDescription = if (isFavorite) {
                                                    stringResource(R.string.a11y_remove_from_favorites, site.title)
                                                } else {
                                                    stringResource(R.string.a11y_add_to_favorites, site.title)
                                                },
                                                tint = if (isFavorite) Color(0xFFFFB300) else colors.ds_text_secondary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        }
                                    }

                                    if (idx < allSitesWithGroup.size - 1) {
                                        Divider(
                                            modifier = Modifier.padding(start = 55.dp),
                                            thickness = 0.5.dp,
                                            color = colors.ds_separator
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

    // ADD / EDIT GROUP MODAL
    if (showGroupDialog) {
        ModalBottomSheet(
            onDismissRequest = { showGroupDialog = false },
            containerColor = colors.ds_bg_surface,
            tonalElevation = 0.dp,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = ApexTokens.Radius.sheet, topEnd = ApexTokens.Radius.sheet)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Text(
                    text = if (editingGroup == null) stringResource(R.string.library_new_group) else stringResource(R.string.a11y_edit_group),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ds_text_primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Group Name Input
                Text(
                    text = stringResource(R.string.library_field_group_name),
                    style = ApexTokens.Typography.caption,
                    color = colors.ds_text_secondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.ds_bg_fill)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = groupNameInput,
                        onValueChange = { groupNameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        cursorBrush = SolidColor(colors.ds_tint),
                        textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary),
                        decorationBox = { inner ->
                            if (groupNameInput.isEmpty()) {
                                Text(text = stringResource(R.string.library_hint_group_name), color = colors.ds_text_secondary, fontSize = 15.sp)
                            }
                            inner()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Emoji Picker
                Text(
                    text = stringResource(R.string.library_field_emoji),
                    style = ApexTokens.Typography.caption,
                    color = colors.ds_text_secondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PRESET_GROUP_EMOJIS) { emoji ->
                        val isSel = emoji == groupEmojiInput
                        TouchTarget(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { groupEmojiInput = emoji }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) colors.ds_tint else colors.ds_bg_fill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Color Swatches
                Text(
                    text = stringResource(R.string.library_field_color),
                    style = ApexTokens.Typography.caption,
                    color = colors.ds_text_secondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PRESET_GROUP_COLORS) { color ->
                        val isSel = color == groupColorInput
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { groupColorInput = color },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(if (isSel) Modifier.border(3.dp, Color.White, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Text(text = "✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Save Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(if (groupNameInput.isNotBlank()) colors.ds_tint else colors.ds_fill_control)
                        .clickable(enabled = groupNameInput.isNotBlank()) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            val target = editingGroup
                            if (target != null) {
                                val idx = groups.indexOf(target)
                                if (idx >= 0) {
                                    groups[idx] = target.copy(
                                        name = groupNameInput.trim(),
                                        emoji = groupEmojiInput,
                                        color = groupColorInput
                                    )
                                }
                            } else {
                                groups.add(
                                    SiteGroup(
                                        id = "custom-${System.currentTimeMillis()}",
                                        name = groupNameInput.trim(),
                                        emoji = groupEmojiInput,
                                        color = groupColorInput,
                                        sites = emptyList()
                                    )
                                )
                            }
                            showGroupDialog = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (editingGroup == null) stringResource(R.string.library_add_group) else stringResource(R.string.action_save_changes),
                        color = if (groupNameInput.isNotBlank()) Color.White else colors.ds_text_secondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    // ADD WEBSITE MODAL
    if (showSiteDialog) {
        ModalBottomSheet(
            onDismissRequest = { showSiteDialog = false },
            containerColor = colors.ds_bg_surface,
            tonalElevation = 0.dp,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = ApexTokens.Radius.sheet, topEnd = ApexTokens.Radius.sheet)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Text(
                    text = stringResource(R.string.library_add_site),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ds_text_primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Website Title
                Text(text = stringResource(R.string.library_field_title), style = ApexTokens.Typography.caption, color = colors.ds_text_secondary)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.ds_bg_fill)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = siteTitleInput,
                        onValueChange = { siteTitleInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        cursorBrush = SolidColor(colors.ds_tint),
                        textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary),
                        decorationBox = { inner ->
                            if (siteTitleInput.isEmpty()) {
                                Text(text = stringResource(R.string.library_hint_title), color = colors.ds_text_secondary, fontSize = 15.sp)
                            }
                            inner()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Website URL
                Text(text = stringResource(R.string.library_field_url), style = ApexTokens.Typography.caption, color = colors.ds_text_secondary)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.ds_bg_fill)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = siteUrlInput,
                        onValueChange = { siteUrlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        cursorBrush = SolidColor(colors.ds_tint),
                        textStyle = ApexTokens.Typography.body.copy(color = colors.ds_text_primary),
                        decorationBox = { inner ->
                            if (siteUrlInput.isEmpty()) {
                                Text(text = stringResource(R.string.library_hint_url), color = colors.ds_text_secondary, fontSize = 15.sp)
                            }
                            inner()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Target Group Picker
                Text(text = stringResource(R.string.library_field_group), style = ApexTokens.Typography.caption, color = colors.ds_text_secondary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups) { g ->
                        val isSel = g.id == siteTargetGroupId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                .background(if (isSel) g.color else colors.ds_bg_fill)
                                .clickable { siteTargetGroupId = g.id }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${g.emoji} ${g.name}",
                                fontSize = 13.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) Color.White else colors.ds_text_primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Add Website Confirm Button
                val canAdd = siteTitleInput.isNotBlank() && siteUrlInput.isNotBlank() && siteTargetGroupId.isNotBlank()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(if (canAdd) colors.ds_tint else colors.ds_fill_control)
                        .clickable(enabled = canAdd) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            val cleanUrl = if (!siteUrlInput.contains("://")) "https://${siteUrlInput.trim()}" else siteUrlInput.trim()
                            val domain = SearchLogic.hostOf(cleanUrl)
                            val targetGroup = groups.firstOrNull { it.id == siteTargetGroupId }
                            if (targetGroup != null) {
                                val added = QuickAccessSite(
                                    title = siteTitleInput.trim(),
                                    url = cleanUrl,
                                    domain = domain,
                                    brandColor = targetGroup.color
                                )
                                // Copy-on-write (see the delete path above).
                                val gIdx = groups.indexOfFirst { it.id == targetGroup.id }
                                if (gIdx >= 0) {
                                    groups[gIdx] = targetGroup.copy(sites = targetGroup.sites + added)
                                }
                            }
                            showSiteDialog = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.library_add_to_library),
                        color = if (canAdd) Color.White else colors.ds_text_secondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
