import re

# 1. Patch HomeScreen.kt
with open('app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt', 'r', encoding='utf-8') as f:
    text = f.read()

# Replace HomeScreen signature
text = re.sub(
    r'fun HomeScreen\(\s*modifier: Modifier = Modifier,\s*hazeState: HazeState\? = null,\s*gridState: LazyGridState = rememberLazyGridState\(\),\s*onNavigate: \(String\) -> Unit,\s*onToggleTheme: \(\) -> Unit = \{\}\s*\)',
    '''fun HomeScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onNavigate: (String) -> Unit,
    onOpenSearch: () -> Unit = {},
    onToggleTheme: () -> Unit = {}
)''',
    text
)

# Insert HomeSearchBar below Header
header_end = '''                        color = colors.ds_text_primary
                    )
                }
            }'''

replacement_header = '''                        color = colors.ds_text_primary
                    )
                }
            }

            // 1.15 Refined Home Search Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeSearchBar(
                    onClick = {
                        lastInteraction = System.currentTimeMillis()
                        onOpenSearch()
                    }
                )
            }'''

if header_end in text:
    text = text.replace(header_end, replacement_header, 1)
    print("Inserted HomeSearchBar item")
else:
    print("WARNING: header_end not found")

# Replace Quick Access title row & Manage pill
old_quick_access = '''            // 1.3 Quick Access title row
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
                            text = "Quick Access",
                            style = ApexTokens.Typography.largeTitle.copy(
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.022).sp
                            ),
                            color = colors.ds_text_primary
                        )
                        val totalSites = groups.sumOf { it.sites.size }
                        Text(
                            text = "$totalSites sites · ${groups.size} groups",
                            fontSize = 13.sp,
                            color = colors.ds_text_secondary
                        )
                    }

                    // Manage Pill button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(colors.ds_tint)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                lastInteraction = System.currentTimeMillis()
                                showManageSheet = true
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Manage",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }'''

new_quick_access = '''            // 1.3 Quick Access title row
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
                            text = "Quick Access",
                            style = ApexTokens.Typography.largeTitle.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.02).sp
                            ),
                            color = colors.ds_text_primary
                        )
                        val totalSites = groups.sumOf { it.sites.size }
                        Text(
                            text = "$totalSites sites · ${groups.size} groups",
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
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                tint = colors.ds_text_secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Manage",
                                color = colors.ds_text_primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }'''

if old_quick_access in text:
    text = text.replace(old_quick_access, new_quick_access, 1)
    print("Replaced Quick Access title row")
else:
    print("WARNING: old_quick_access not found")

# Replace Community packs card
old_packs = '''            // 1.4 Community packs card
            item(span = { GridItemSpan(maxLineSpan) }) {
                val packInteraction = remember { MutableInteractionSource() }
                val packPressed by packInteraction.collectIsPressedAsState()
                val packScale by animateFloatAsState(
                    targetValue = if (packPressed) 0.97f else 1f,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scale(packScale)
                        .clip(RoundedCornerShape(ApexTokens.Radius.r18))
                        .background(colors.ds_bg_surface)
                        .clickable(
                            interactionSource = packInteraction,
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            lastInteraction = System.currentTimeMillis()
                            showPacksSheet = true
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                            .background(colors.ds_purple.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_file_download),
                            contentDescription = null,
                            tint = colors.ds_purple,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Community packs",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ds_text_primary
                        )
                        Text(
                            text = "Add a whole collection of sites in one tap",
                            fontSize = 12.sp,
                            color = colors.ds_text_secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (screenWidth >= 380) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(colors.ds_purple, colors.ds_orange, colors.ds_tint).forEach { dotColor ->
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }
            }'''

new_packs = '''            // 1.4 Curated packs card
            item(span = { GridItemSpan(maxLineSpan) }) {
                val packInteraction = remember { MutableInteractionSource() }
                val packPressed by packInteraction.collectIsPressedAsState()
                val packScale by animateFloatAsState(
                    targetValue = if (packPressed) 0.98f else 1f,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scale(packScale)
                        .clip(RoundedCornerShape(ApexTokens.Radius.r16))
                        .background(colors.ds_bg_surface)
                        .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r16))
                        .clickable(
                            interactionSource = packInteraction,
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            lastInteraction = System.currentTimeMillis()
                            showPacksSheet = true
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.ds_purple.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_file_download),
                            contentDescription = null,
                            tint = colors.ds_purple,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Curated collections",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ds_text_primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Import site shortcuts by topic",
                            fontSize = 12.sp,
                            color = colors.ds_text_secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.ds_text_secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }'''

if old_packs in text:
    text = text.replace(old_packs, new_packs, 1)
    print("Replaced Community packs card")
else:
    print("WARNING: old_packs not found")

# Replace Group Header
old_group_header = '''                // Group Header (Clean Monogram Badge)
                item(span = { GridItemSpan(maxLineSpan) }, key = "header_${group.id}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(ApexTokens.Radius.r8))
                                .background(group.color.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = group.name.take(1).uppercase(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = group.color
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = group.name,
                            style = ApexTokens.Typography.title2.copy(fontSize = 20.sp),
                            color = colors.ds_text_primary
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = "${group.sites.size}",
                            fontSize = 13.sp,
                            color = colors.ds_text_secondary
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        // Fold button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.ds_fill_control)
                                .clickable {
                                    lastInteraction = System.currentTimeMillis()
                                    if (isFolded) foldedGroups.remove(group.id) else foldedGroups.add(group.id)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val rotation by animateFloatAsState(
                                targetValue = if (isFolded) -90f else 0f,
                                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (isFolded) "Expand" else "Fold",
                                tint = colors.ds_text_secondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(rotation)
                            )
                        }
                    }
                }'''

new_group_header = '''                // Group Header (Refined section header)
                item(span = { GridItemSpan(maxLineSpan) }, key = "header_${group.id}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(group.color)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = group.name.uppercase(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = colors.ds_text_secondary
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                .background(colors.ds_bg_fill)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${group.sites.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.ds_text_secondary
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Fold button
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colors.ds_fill_control)
                                .clickable {
                                    lastInteraction = System.currentTimeMillis()
                                    if (isFolded) foldedGroups.remove(group.id) else foldedGroups.add(group.id)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val rotation by animateFloatAsState(
                                targetValue = if (isFolded) -90f else 0f,
                                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (isFolded) "Expand" else "Fold",
                                tint = colors.ds_text_secondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(rotation)
                            )
                        }
                    }
                }'''

if old_group_header in text:
    text = text.replace(old_group_header, new_group_header, 1)
    print("Replaced Group Header")
else:
    print("WARNING: old_group_header not found")

# Replace Folded summary row
old_folded = '''                if (isFolded) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "folded_${group.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                .background(colors.ds_bg_surface)
                            .clickable {
                                    lastInteraction = System.currentTimeMillis()
                                    foldedGroups.remove(group.id)
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Up to 5 overlapping site logos
                            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                                group.sites.take(5).forEach { site ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(site.brandColor)
                                            .border(1.5.dp, colors.ds_bg_surface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = site.title.take(1),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = group.sites.joinToString(", ") { it.title },
                                fontSize = 13.sp,
                                color = colors.ds_text_secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }'''

new_folded = '''                if (isFolded) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "folded_${group.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                                .background(colors.ds_bg_surface)
                                .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))
                                .clickable {
                                    lastInteraction = System.currentTimeMillis()
                                    foldedGroups.remove(group.id)
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Up to 5 overlapping site logos
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                group.sites.take(5).forEach { site ->
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(colors.ds_bg_fill)
                                            .border(1.dp, colors.ds_bg_surface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = site.title.take(1),
                                            color = colors.ds_text_primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = group.sites.joinToString(", ") { it.title },
                                fontSize = 13.sp,
                                color = colors.ds_text_secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }'''

if old_folded in text:
    text = text.replace(old_folded, new_folded, 1)
    print("Replaced Folded summary row")
else:
    print("WARNING: old_folded not found")

# Replace SiteWidgetTile with HomeSearchBar + SiteWidgetTile
old_widget_tile_start = "@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)\n@Composable\nfun SiteWidgetTile("
idx_tile = text.find(old_widget_tile_start)
if idx_tile != -1:
    new_tail = '''@Composable
fun HomeSearchBar(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(RoundedCornerShape(ApexTokens.Radius.r16))
            .background(colors.ds_bg_surface)
            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r16))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = "Search",
            tint = colors.ds_text_secondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Search or type URL",
            fontSize = 15.sp,
            color = colors.ds_text_secondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SiteWidgetTile(
    site: QuickAccessSite,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LocalApexColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var menuExpanded by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
    )

    val faviconUrl = site.iconUrl ?: "https://www.google.com/s2/favicons?domain=${site.domain}&sz=128"

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .scale(scale)
            .clip(RoundedCornerShape(ApexTokens.Radius.r18))
            .background(colors.ds_bg_surface)
            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r18))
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
            )
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // App icon squircle
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.ds_bg_fill)
                    .border(0.5.dp, colors.ds_separator, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = faviconUrl,
                    contentDescription = site.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Title and domain
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = site.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ds_text_primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = site.domain.replace(Regex("^www\\\\."), ""),
                    fontSize = 11.sp,
                    color = colors.ds_text_secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Context Menu
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Open") },
                onClick = {
                    menuExpanded = false
                    onClick()
                }
            )
            DropdownMenuItem(
                text = { Text("Copy link") },
                onClick = {
                    menuExpanded = false
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", site.url))
                }
            )
            DropdownMenuItem(
                text = { Text("Remove", color = colors.ds_red) },
                onClick = {
                    menuExpanded = false
                    onRemove()
                }
            )
        }
    }
}
'''
    text = text[:idx_tile] + new_tail
    print("Replaced SiteWidgetTile and added HomeSearchBar")
else:
    print("WARNING: SiteWidgetTile not found")

with open('app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt', 'w', encoding='utf-8') as f:
    f.write(text)

# 2. Patch ApexIosUiController.kt
with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'r', encoding='utf-8') as f:
    ctrl = f.read()

old_ctrl_home = '''                    HomeScreen(
                        hazeState = hazeState,
                        onNavigate = { url ->
                            activity.searchTheWeb(url)
                        },
                        onToggleTheme = {
                            toggleTheme()
                        }
                    )'''

new_ctrl_home = '''                    HomeScreen(
                        hazeState = hazeState,
                        onNavigate = { url ->
                            activity.searchTheWeb(url)
                        },
                        onOpenSearch = {
                            openSearch()
                        },
                        onToggleTheme = {
                            toggleTheme()
                        }
                    )'''

if old_ctrl_home in ctrl:
    ctrl = ctrl.replace(old_ctrl_home, new_ctrl_home, 1)
    with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'w', encoding='utf-8') as f:
        f.write(ctrl)
    print("Updated ApexIosUiController.kt with onOpenSearch")
else:
    print("WARNING: old_ctrl_home not found in ApexIosUiController.kt")

print("Done patching.")
