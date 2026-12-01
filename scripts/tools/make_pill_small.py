bt_path = r'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
with open(bt_path, 'r', encoding='utf-8') as f:
    bt = f.read()

# 1. Update targetCapsuleHeight and targetPaddingVertical
old_heights = """    val targetCapsuleHeight = when {
        isSearchMode -> 42.dp
        isCompact && !isHomePage -> 34.dp
        else -> 42.dp
    }
    val targetPaddingVertical = when {
        isCompact && !isHomePage -> 4.dp
        else -> 8.dp
    }"""

new_heights = """    val targetCapsuleHeight = when {
        isSearchMode -> 38.dp
        isCompact && !isHomePage -> 30.dp
        else -> 36.dp
    }
    val targetPaddingVertical = when {
        isCompact && !isHomePage -> 3.dp
        else -> 5.dp
    }"""

if old_heights in bt:
    bt = bt.replace(old_heights, new_heights)
    print("Heights updated")

# 2. Update address capsule height in expanded mode
old_capsule = """                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(fieldBg)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {"""

new_capsule = """                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(animCapsuleHeight)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(fieldBg)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {"""

if old_capsule in bt:
    bt = bt.replace(old_capsule, new_capsule)
    print("Capsule updated")

# 3. Update shield icon size and reload icon size
old_shield = """                            // Left Shield Icon
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        showShieldSheet = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_privacy_shield),
                                    contentDescription = "Shield",
                                    tint = if (protectionEnabled) colors.ds_green else colors.ds_red,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (blockedCountOnPage > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(colors.ds_bg_fill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$blockedCountOnPage",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.ds_text_secondary
                                        )
                                    }
                                }
                            }"""

new_shield = """                            // Left Shield Icon
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        showShieldSheet = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_privacy_shield),
                                    contentDescription = "Shield",
                                    tint = if (protectionEnabled) colors.ds_green else colors.ds_red,
                                    modifier = Modifier.size(15.dp)
                                )
                                if (blockedCountOnPage > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(colors.ds_bg_fill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$blockedCountOnPage",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.ds_text_secondary
                                        )
                                    }
                                }
                            }"""

if old_shield in bt:
    bt = bt.replace(old_shield, new_shield)
    print("Shield updated")

old_reload = """                            // Right: Reload button (download lives in its own affordance)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onReload()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Reload",
                                    tint = colors.ds_tint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }"""

new_reload = """                            // Right: Reload button (download lives in its own affordance)
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onReload()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Reload",
                                    tint = colors.ds_tint,
                                    modifier = Modifier.size(15.dp)
                                )
                            }"""

if old_reload in bt:
    bt = bt.replace(old_reload, new_reload)
    print("Reload updated")

# 4. Update ToolbarIconButton size from 44.dp to 36.dp
old_btn = "        modifier = Modifier\n            .size(44.dp)\n            .scale(scale)"
new_btn = "        modifier = Modifier\n            .size(36.dp)\n            .scale(scale)"
if old_btn in bt:
    bt = bt.replace(old_btn, new_btn)
    print("Btn size updated")

# 5. Update domain text and lock size
old_domain = """                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = colors.ds_text_secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (downloadActive && downloadProgress > 0f) {
                                            "${(downloadProgress * 100).toInt()}% · $downloadFileName"
                                        } else {
                                            displayDomain.ifEmpty { "Apex" }
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.ds_text_primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )"""

new_domain = """                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = colors.ds_text_secondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (downloadActive && downloadProgress > 0f) {
                                            "${(downloadProgress * 100).toInt()}% · $downloadFileName"
                                        } else {
                                            displayDomain.ifEmpty { "Apex" }
                                        },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.ds_text_primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )"""

if old_domain in bt:
    bt = bt.replace(old_domain, new_domain)
    print("Domain text updated")

with open(bt_path, 'w', encoding='utf-8') as f:
    f.write(bt)

print("Finished updating BottomToolbar.kt!")
