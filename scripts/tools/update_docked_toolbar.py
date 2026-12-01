import os

bt_path = r'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
with open(bt_path, 'r', encoding='utf-8') as f:
    content = f.read()

# Part 1: Top section of BottomToolbar
start_idx = content.find('    // Sizing & animation: expands to full Safari toolbar')
end_idx = content.find('            if (isSearchMode) {')

if start_idx != -1 and end_idx != -1:
    old_top = content[start_idx:end_idx]
    new_top = """    // Sizing & animation: expands to full Safari toolbar, collapses to sleek compact URL capsule on scroll down
    val targetCapsuleHeight = when {
        isSearchMode -> 42.dp
        isCompact && !isHomePage -> 34.dp
        else -> 42.dp
    }
    val targetPaddingVertical = when {
        isCompact && !isHomePage -> 4.dp
        else -> 8.dp
    }

    val toolbarSpring = spring<Dp>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
    val animCapsuleHeight by animateDpAsState(targetCapsuleHeight, animationSpec = toolbarSpring)
    val animPaddingVertical by animateDpAsState(targetPaddingVertical, animationSpec = toolbarSpring)

    // Classic iOS Safari Docked Frosted Glass Background
    val bgAlpha = if (dark) 0.88f else 0.92f
    val baseBgColor = colors.ds_bg_surface.copy(alpha = bgAlpha)

    val hazeMod = if (hazeState != null) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = HazeMaterials.thin()
        )
    } else {
        Modifier.background(baseBgColor)
    }

    // Docked Full-Width Safari Bottom Bar Container
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(hazeMod)
            .background(baseBgColor),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Tab Indicator Dots (shown for 1.3s on swipe)
        if (showTabDots && !isSearchMode) {
            Row(
                modifier = Modifier
                    .offset(y = (-64).dp)
                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                    .background(colors.ds_bg_surface.copy(alpha = 0.92f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(minOf(tabCount, 5)) { idx ->
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (idx == 0) colors.ds_tint else colors.ds_text_secondary.copy(alpha = 0.4f))
                    )
                }
            }
        }

        // Top hairline separator line (0.5dp) across full screen width
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(if (isIncognito) colors.ds_purple else colors.ds_separator)
        )

        // Sleek Single-Tint Hairline Loading Progress Bar
        val animPageProgress by animateFloatAsState(
            targetValue = pageProgress,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )

        if (isPageLoading && animPageProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(animPageProgress.coerceIn(0f, 1f))
                    .height(2.5.dp)
                    .background(colors.ds_tint)
            )
        }

        // Inner Docked Content Row (safely inset above Android gesture navigation bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = animPaddingVertical),
            contentAlignment = Alignment.Center
        ) {
"""
    content = content[:start_idx] + new_top + content[end_idx:]
    print("Part 1 replaced successfully")
else:
    print(f"Part 1 markers not found: {start_idx}, {end_idx}")

# Part 2: Search mode capsule height
content = content.replace('.height(42.dp)\n                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))',
                          '.height(animCapsuleHeight)\n                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))\n                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))')

# Part 3: Compact section
c_start = content.find('} else if (isCompact && !isHomePage) {')
c_end = content.find('} else {\n                // Expanded Safari Toolbar')
if c_start != -1 and c_end != -1:
    old_compact = content[c_start:c_end]
    new_compact = """} else if (isCompact && !isHomePage) {
                // Sleek full-width compact capsule docked at the bottom: Left lock badge + Assistant, Right domain
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(animCapsuleHeight)
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_field)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onExpandToolbar()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: tinted circular badge + Assistant
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(colors.ds_tint.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = colors.ds_tint,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Assistant",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.ds_text_primary
                            )
                        }

                        // Right: Domain name (e.g. github.com, netflix.com)
                        Text(
                            text = displayDomain.ifEmpty { "Apex" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            color = colors.ds_text_secondary,
                            maxLines = 1
                        )
                    }
                }
            """
    content = content[:c_start] + new_compact + content[c_end:]
    print("Part 3 replaced successfully")
else:
    print(f"Part 3 markers not found: {c_start}, {c_end}")

# Part 4: Expanded center address capsule height and corner radius
old_expanded_capsule = """.height(44.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.pill))"""
new_expanded_capsule = """.height(animCapsuleHeight)
                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))"""
content = content.replace(old_expanded_capsule, new_expanded_capsule)

# Also update download progress fill height inside capsule
content = content.replace('.height(44.dp)\n                                    .background(colors.ds_green.copy(alpha = 0.25f))',
                          '.height(animCapsuleHeight)\n                                    .background(colors.ds_green.copy(alpha = 0.25f))')

with open(bt_path, 'w', encoding='utf-8') as f:
    f.write(content)
print("BottomToolbar.kt updated successfully!")

# Update ApexIosUiController.kt
ctrl_path = r'app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt'
with open(ctrl_path, 'r', encoding='utf-8') as f:
    ctrl_content = f.read()

old_anim = """        // When compact (scrolling down), slide the toolbar down out of the way so websites with bottom menus are never covered
        val slidePx = if (compact) (60f * density) else 0f
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(slidePx)"""
new_anim = """        // Keep docked toolbar firmly at bottom (translationY = 0); Compose BottomToolbar animates height smoothly
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)"""

if old_anim in ctrl_content:
    ctrl_content = ctrl_content.replace(old_anim, new_anim)
    with open(ctrl_path, 'w', encoding='utf-8') as f:
        f.write(ctrl_content)
    print("ApexIosUiController.kt updated successfully!")
else:
    print("Could not find old_anim in ApexIosUiController.kt")
