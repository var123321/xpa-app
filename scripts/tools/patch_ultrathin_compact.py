import os

# 1. Update BottomToolbar.kt
bt_path = r'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
with open(bt_path, 'r', encoding='utf-8') as f:
    bt = f.read()

# Target heights and paddings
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
        isSearchMode -> 42.dp
        isCompact && !isHomePage -> 30.dp
        else -> 42.dp
    }
    val targetPaddingVertical = when {
        isCompact && !isHomePage -> 2.dp
        else -> 6.dp
    }"""

if old_heights in bt:
    bt = bt.replace(old_heights, new_heights)
    print("Heights updated in BottomToolbar.kt")
else:
    print("Could not find old_heights in BottomToolbar.kt")

# Remove .navigationBarsPadding() to eliminate double nav margin
old_row = """        // Inner Docked Content Row (safely inset above Android gesture navigation bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = animPaddingVertical),
            contentAlignment = Alignment.Center
        ) {"""

new_row = """        // Inner Docked Content Row (sitting snugly flush above navigation bar margin)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = animPaddingVertical),
            contentAlignment = Alignment.Center
        ) {"""

if old_row in bt:
    bt = bt.replace(old_row, new_row)
    print("Inner row padding updated in BottomToolbar.kt")
else:
    print("Could not find old_row in BottomToolbar.kt")

# Compact capsule: ultra-thin, centered lock icon + domain name only
c_start = bt.find('} else if (isCompact && !isHomePage) {')
c_end = bt.find('} else {\n                // Expanded Safari Toolbar')

if c_start != -1 and c_end != -1:
    new_compact = """} else if (isCompact && !isHomePage) {
                // Ultra-thin compact capsule docked at the bottom: centered lock icon + domain name
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(animCapsuleHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .border(0.5.dp, colors.ds_separator, RoundedCornerShape(10.dp))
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
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = colors.ds_text_secondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = displayDomain.ifEmpty { "Apex" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ds_text_primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            """
    bt = bt[:c_start] + new_compact + bt[c_end:]
    print("Compact section updated in BottomToolbar.kt")
else:
    print("Could not find compact section markers in BottomToolbar.kt")

with open(bt_path, 'w', encoding='utf-8') as f:
    f.write(bt)

# 2. Update WebBrowserActivity.kt (make updateToolbarContentInset internal)
wba_path = r'app/src/main/java/apex/browser/activity/WebBrowserActivity.kt'
with open(wba_path, 'r', encoding='utf-8') as f:
    wba = f.read()

old_fn = "    private fun updateToolbarContentInset() {"
new_fn = "    internal fun updateToolbarContentInset() {"
if old_fn in wba:
    wba = wba.replace(old_fn, new_fn)
    with open(wba_path, 'w', encoding='utf-8') as f:
        f.write(wba)
    print("Made updateToolbarContentInset internal in WebBrowserActivity.kt")
else:
    print("updateToolbarContentInset already internal or not found")

# 3. Update ApexIosUiController.kt
ctrl_path = r'app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt'
with open(ctrl_path, 'r', encoding='utf-8') as f:
    ctrl = f.read()

# Add layout listener to toolbarComposeView and call updateToolbarContentInset on compact
old_ctrl_anim = """    private fun updateToolbarForCompact(compact: Boolean) {
        // Keep docked toolbar firmly at bottom (translationY = 0); Compose BottomToolbar animates height smoothly
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()"""

new_ctrl_anim = """    private fun updateToolbarForCompact(compact: Boolean) {
        // Keep docked toolbar firmly at bottom (translationY = 0); Compose BottomToolbar animates height smoothly
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()
        activity.updateToolbarContentInset()"""

if old_ctrl_anim in ctrl:
    ctrl = ctrl.replace(old_ctrl_anim, new_ctrl_anim)
    print("updateToolbarForCompact updated in ApexIosUiController.kt")

# Also add layout change listener in setupViews
old_setup = """        // Setup Bottom Toolbar
        toolbarComposeView.setContent {"""

new_setup = """        // Setup Bottom Toolbar
        toolbarComposeView.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                activity.updateToolbarContentInset()
            }
        }
        toolbarComposeView.setContent {"""

if old_setup in ctrl:
    ctrl = ctrl.replace(old_setup, new_setup)
    print("toolbarComposeView layout listener added in ApexIosUiController.kt")

with open(ctrl_path, 'w', encoding='utf-8') as f:
    f.write(ctrl)

print("All updates applied successfully!")
