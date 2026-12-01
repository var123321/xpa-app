import os

# 1. Update BottomToolbar.kt
bt_path = r'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
with open(bt_path, 'r', encoding='utf-8') as f:
    bt = f.read()

# Restore heights and paddings
old_heights = """    val targetCapsuleHeight = when {
        isSearchMode -> 42.dp
        isCompact && !isHomePage -> 30.dp
        else -> 42.dp
    }
    val targetPaddingVertical = when {
        isCompact && !isHomePage -> 2.dp
        else -> 6.dp
    }"""

new_heights = """    val targetCapsuleHeight = when {
        isSearchMode -> 42.dp
        isCompact && !isHomePage -> 34.dp
        else -> 42.dp
    }
    val targetPaddingVertical = when {
        isCompact && !isHomePage -> 4.dp
        else -> 8.dp
    }"""

if old_heights in bt:
    bt = bt.replace(old_heights, new_heights)
    print("Heights restored in BottomToolbar.kt")

# Restore navigationBarsPadding
old_row = """        // Inner Docked Content Row (sitting snugly flush above navigation bar margin)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = animPaddingVertical),
            contentAlignment = Alignment.Center
        ) {"""

new_row = """        // Inner Docked Content Row (safely inset above Android gesture navigation bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = animPaddingVertical),
            contentAlignment = Alignment.Center
        ) {"""

if old_row in bt:
    bt = bt.replace(old_row, new_row)
    print("Inner row padding restored in BottomToolbar.kt")

# Restore compact capsule with Assistant badge and domain
c_start = bt.find('} else if (isCompact && !isHomePage) {')
c_end = bt.find('} else {\n                // Expanded Safari Toolbar')

if c_start != -1 and c_end != -1:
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
    bt = bt[:c_start] + new_compact + bt[c_end:]
    print("Compact section restored in BottomToolbar.kt")

with open(bt_path, 'w', encoding='utf-8') as f:
    f.write(bt)

# 2. Revert ApexIosUiController.kt additions
ctrl_path = r'app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt'
with open(ctrl_path, 'r', encoding='utf-8') as f:
    ctrl = f.read()

old_listener = """        // Setup Bottom Toolbar
        toolbarComposeView.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                activity.updateToolbarContentInset()
            }
        }
        toolbarComposeView.setContent {"""

new_listener = """        // Setup Bottom Toolbar
        toolbarComposeView.setContent {"""

if old_listener in ctrl:
    ctrl = ctrl.replace(old_listener, new_listener)
    print("Removed addOnLayoutChangeListener in ApexIosUiController.kt")

old_compact_call = """        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()
        activity.updateToolbarContentInset()"""

new_compact_call = """        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()"""

if old_compact_call in ctrl:
    ctrl = ctrl.replace(old_compact_call, new_compact_call)
    print("Reverted updateToolbarForCompact in ApexIosUiController.kt")

with open(ctrl_path, 'w', encoding='utf-8') as f:
    f.write(ctrl)

print("Restoration complete!")
