bt_path = r'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
with open(bt_path, 'r', encoding='utf-8') as f:
    content = f.read()

# Replace from sizing down to inner searchMode
s_idx = content.find('    // Sizing & animation:')
e_idx = content.find('            if (isSearchMode) {')

new_top = """    // Full-Width Docked Safari Bottom Bar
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

    // Frosted Glass Full-Width Background
    val bgAlpha = if (dark) 0.92f else 0.88f
    val baseBgColor = colors.ds_bg_surface.copy(alpha = bgAlpha)

    val hazeMod = if (hazeState != null) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = HazeMaterials.thin()
        )
    } else {
        Modifier.background(baseBgColor)
    }

    // Full-Width Docked Container (touching screen edges, no floating margins)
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
                    .offset(y = (-56).dp)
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

        // Inner Content Row (full width with horizontal padding for controls)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = animPaddingVertical),
            contentAlignment = Alignment.Center
        ) {
"""

assert s_idx != -1 and e_idx != -1
content = content[:s_idx] + new_top + content[e_idx:]

# Ensure Search mode uses animCapsuleHeight
content = content.replace(
    '.height(42.dp)\n                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))\n                            .background(colors.ds_bg_field)',
    '.height(animCapsuleHeight)\n                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))\n                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))\n                            .background(colors.ds_bg_field)'
)

# In compact mode: full width compact capsule
c_start = content.find('} else if (isCompact && !isHomePage) {')
c_end = content.find('} else {\n                // Expanded Safari Toolbar')

new_compact = """} else if (isCompact && !isHomePage) {
                // Sleek full-width compact capsule: Left lock/assistant badge + Assistant, Right domain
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

assert c_start != -1 and c_end != -1
content = content[:c_start] + new_compact + content[c_end:]

# In expanded mode: address capsule height and radius
content = content.replace(
    '.height(44.dp)\n                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))\n                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.pill))',
    '.height(animCapsuleHeight)\n                            .clip(RoundedCornerShape(ApexTokens.Radius.r14))\n                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.r14))'
)
content = content.replace(
    '.height(44.dp)\n                                    .background(colors.ds_green.copy(alpha = 0.25f))',
    '.height(animCapsuleHeight)\n                                    .background(colors.ds_green.copy(alpha = 0.25f))'
)

with open(bt_path, 'w', encoding='utf-8') as f:
    f.write(content)

print("Full-width docked bar successfully applied to BottomToolbar.kt!")
