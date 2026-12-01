import re

# 1. Update BottomToolbar.kt
with open('app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt', 'r', encoding='utf-8') as f:
    bt_text = f.read()

# Make targetCapsuleHeight: 44.dp in expanded, 26.dp in compact
bt_text = re.sub(
    r'val targetCapsuleHeight = when \{[\s\S]*?else -> 35\.dp\s*\}',
    '''val targetCapsuleHeight = when {
        isSearchMode -> 40.dp
        isCompact -> 26.dp
        else -> 44.dp
    }''',
    bt_text
)

# Make targetToolbarHeight: 38.dp in compact, 64.dp in expanded
bt_text = re.sub(
    r'val targetToolbarHeight = when \{[\s\S]*?else -> 64\.dp\s*\}',
    '''val targetToolbarHeight = when {
        isCompact -> 38.dp
        isSearchMode -> 60.dp
        else -> 64.dp
    }''',
    bt_text
)

# Remove !isHomePage requirement for compact mode so scrolling down on home page also compacts the toolbar!
bt_text = bt_text.replace(
    '} else if (isCompact && !isHomePage) {',
    '} else if (isCompact) {'
)

with open('app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt', 'w', encoding='utf-8') as f:
    f.write(bt_text)
print("Updated BottomToolbar.kt")

# 2. Update HomeScreen.kt for Hidden/Reveal Protection & scroll reporting
with open('app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt', 'r', encoding='utf-8') as f:
    hs_text = f.read()

# Add onScrollCompact parameter to HomeScreen
hs_text = hs_text.replace(
    '''@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onNavigate: (String) -> Unit,
    onOpenSearch: () -> Unit = {},
    onToggleTheme: () -> Unit = {}
)''',
    '''@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onNavigate: (String) -> Unit,
    onOpenSearch: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onScrollCompact: (Boolean) -> Unit = {}
)'''
)

# Add LaunchedEffect(gridState) to detect scroll and compact the toolbar
scroll_detect_code = '''    // Detect scroll to shrink toolbar pill on scroll down
    LaunchedEffect(gridState) {
        androidx.compose.runtime.snapshotFlow {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 30
        }.collect { isScrolledDown ->
            onScrollCompact(isScrolledDown)
        }
    }
'''
if 'onScrollCompact(isScrolledDown)' not in hs_text:
    hs_text = hs_text.replace(
        '    val hazeMod = if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier',
        scroll_detect_code + '\n    val hazeMod = if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier'
    )

# Redesign ProtectionCard to have hidden and reveal
old_prot_start = '@Composable\nfun ProtectionCard(\n    protectionEnabled: Boolean,\n    onToggle: (Boolean) -> Unit\n) {'
new_prot_card = '''@Composable
fun ProtectionCard(
    protectionEnabled: Boolean,
    onToggle: (Boolean) -> Unit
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
                    contentDescription = "Shield",
                    tint = if (dark) Color(0xFF08150C) else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (protectionEnabled) "Protection on" else "Protection paused",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ds_text_primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (isRevealed) "Hide details" else "Reveal details",
                        tint = colors.ds_text_secondary,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (protectionEnabled) "1,284 blocked today" else "Blocking paused for all sites",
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
                Divider(
                    color = cardBorder.copy(alpha = 0.2f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                // Large Blocked Count
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (protectionEnabled) "1,284" else "0",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = colors.ds_text_primary,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "blocked today",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ds_text_secondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 24-hour hour-by-hour bar chart
                val hourlyBlocks = remember {
                    listOf(
                        12, 8, 4, 2, 1, 3, 18, 42, 65, 84, 92, 110,
                        128, 95, 88, 102, 115, 89, 74, 62, 54, 45, 32, 20
                    )
                }
                val maxVal = (hourlyBlocks.maxOrNull() ?: 1).toFloat()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    hourlyBlocks.forEachIndexed { idx, count ->
                        val barFraction = if (protectionEnabled) (count / maxVal).coerceIn(0.12f, 1f) else 0.08f
                        val isRecentHour = idx >= 18
                        val barColor = if (protectionEnabled) {
                            if (isRecentHour) activeColor else activeColor.copy(alpha = 0.45f)
                        } else {
                            activeColor.copy(alpha = 0.25f)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(barFraction)
                                .clip(RoundedCornerShape(3.dp))
                                .background(barColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Timeline labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("12 AM", fontSize = 10.sp, color = colors.ds_text_secondary)
                    Text("6 AM", fontSize = 10.sp, color = colors.ds_text_secondary)
                    Text("12 PM", fontSize = 10.sp, color = colors.ds_text_secondary)
                    Text("NOW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = activeColor)
                }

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
                            text = if (protectionEnabled) "972" else "0",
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
                            text = if (protectionEnabled) "312" else "0",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "Trackers",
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
                            text = if (protectionEnabled) "41 MB" else "0 MB",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "Data saved",
                            fontSize = 11.5.sp,
                            color = colors.ds_text_secondary
                        )
                    }
                }
            }
        }
    }
}'''

# Find ProtectionCard in hs_text and replace it
pos = hs_text.find(old_prot_start)
end_pos = hs_text.find('@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)\n@Composable\nfun SiteWidgetTile(', pos)
if pos != -1 and end_pos != -1:
    hs_text = hs_text[:pos] + new_prot_card + '\n\n' + hs_text[end_pos:]
    print("Replaced ProtectionCard with Hidden/Reveal implementation")
else:
    print("WARNING: ProtectionCard anchors not found:", pos, end_pos)

# Also ensure animateContentSize is imported in HomeScreen.kt
if 'animateContentSize' not in hs_text:
    hs_text = hs_text.replace(
        'import androidx.compose.animation.AnimatedVisibility',
        'import androidx.compose.animation.AnimatedVisibility\nimport androidx.compose.animation.animateContentSize'
    )

with open('app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt', 'w', encoding='utf-8') as f:
    f.write(hs_text)
print("Updated HomeScreen.kt")

# 3. Update ApexIosUiController.kt to wire onScrollCompact
with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'r', encoding='utf-8') as f:
    ctrl_text = f.read()

ctrl_text = ctrl_text.replace(
    '''                        onToggleTheme = {
                            toggleTheme()
                        }
                    )''',
    '''                        onToggleTheme = {
                            toggleTheme()
                        },
                        onScrollCompact = { compact ->
                            if (isCompactState.value != compact) {
                                isCompactState.value = compact
                                updateToolbarForCompact(compact)
                            }
                        }
                    )'''
)

with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'w', encoding='utf-8') as f:
    f.write(ctrl_text)
print("Updated ApexIosUiController.kt")
