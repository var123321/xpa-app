import sys

def apply_fixes():
    # 1. Update toolbar.xml
    path_xml = "app/src/main/res/layout/toolbar.xml"
    with open(path_xml, "r", encoding="utf-8") as f:
        xml = f.read()

    target_xml = """        <apex.browser.view.PremiumProgressBar
            android:id="@+id/progress_view"
            android:layout_width="match_parent"
            android:layout_height="2dp"
            android:layout_marginStart="@dimen/settings_progress_inset"
            android:layout_marginEnd="@dimen/settings_progress_inset"
            android:background="@android:color/transparent"
            android:clipChildren="false"
            app:bidirectionalAnimate="false"
            app:progressColor="@color/tab_primary" />"""

    replacement_xml = """        <!-- Page-load progress: hidden in favor of Compose BottomToolbar single hairline loading bar -->
        <apex.browser.view.PremiumProgressBar
            android:id="@+id/progress_view"
            android:layout_width="match_parent"
            android:layout_height="2dp"
            android:layout_marginStart="@dimen/settings_progress_inset"
            android:layout_marginEnd="@dimen/settings_progress_inset"
            android:background="@android:color/transparent"
            android:clipChildren="false"
            android:visibility="gone"
            app:bidirectionalAnimate="false"
            app:progressColor="@color/tab_primary" />"""

    if target_xml in xml:
        xml = xml.replace(target_xml, replacement_xml, 1)
        with open(path_xml, "w", encoding="utf-8", newline="\r\n") as f:
            f.write(xml)
        print("[OK] toolbar.xml updated with single loading bar")
    else:
        print("[WARN] target_xml not found in toolbar.xml")

    # 2. Update ApexIosUiController.kt
    path_ctrl = "app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt"
    with open(path_ctrl, "r", encoding="utf-8") as f:
        ctrl = f.read()

    target_ctrl = """        val density = activity.resources.displayMetrics.density
        val slidePx = if (compact) (14f * density) else 0f
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(slidePx)
            ?.setDuration(240)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()

        // Ghost pill: strip every background layer when compact so nothing
        // shows behind the floating favicon+domain text.
        val composeView = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_compose_view)
        val toolbarLayout = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_layout)
        val progressView = activity.findViewById<android.view.View>(apex.browser.R.id.progress_view)
        val toolbarInclude = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)

        if (compact) {
            // Hide the progress bar - it doesn't belong on the ghost pill
            progressView?.visibility = android.view.View.INVISIBLE
            // Strip backgrounds at every view layer
            composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            // Shrink composeView to wrap its content only
            composeView?.let {
                val lp = it.layoutParams
                lp.width = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.CENTER_HORIZONTAL
                it.layoutParams = lp
            }
        } else {
            progressView?.visibility = android.view.View.VISIBLE
            composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            composeView?.let {
                val lp = it.layoutParams
                lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
                (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.NO_GRAVITY
                it.layoutParams = lp
            }
        }"""

    replacement_ctrl = """        val composeView = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_compose_view)
        val toolbarLayout = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_layout)
        val progressView = activity.findViewById<android.view.View>(apex.browser.R.id.progress_view)
        val toolbarInclude = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)

        // Single loading bar is in Compose BottomToolbar: keep progressView GONE
        progressView?.visibility = android.view.View.GONE
        composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        composeView?.let {
            val lp = it.layoutParams
            lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.NO_GRAVITY
            it.layoutParams = lp
        }"""

    if target_ctrl in ctrl:
        ctrl = ctrl.replace(target_ctrl, replacement_ctrl, 1)
        with open(path_ctrl, "w", encoding="utf-8", newline="\r\n") as f:
            f.write(ctrl)
        print("[OK] ApexIosUiController.kt updated")
    else:
        print("[WARN] target_ctrl not found in ApexIosUiController.kt")

    # 3. Update BottomToolbar.kt
    path_bt = "app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt"
    with open(path_bt, "r", encoding="utf-8") as f:
        bt = f.read()

    # Part A: targetWidth / targetHeight / targetRadius
    old_sizing = """    val maxBarWidth = (config.screenWidthDp.dp - 20.dp).coerceAtLeast(300.dp)
    val targetWidth = when {
        isSearchMode -> maxBarWidth
        isCompact && !isHomePage -> 240.dp
        else -> minOf(maxBarWidth, 600.dp)
    }
    val targetHeight = when {
        isSearchMode -> 50.dp
        isCompact && !isHomePage -> 36.dp
        else -> 50.dp
    }
    val targetRadius = when {
        isSearchMode -> 16.dp
        isCompact && !isHomePage -> 18.dp
        else -> 25.dp
    }"""

    new_sizing = """    val maxBarWidth = (config.screenWidthDp.dp - 20.dp).coerceAtLeast(300.dp)
    val targetWidth = when {
        isSearchMode -> maxBarWidth
        isCompact && !isHomePage -> maxBarWidth
        else -> minOf(maxBarWidth, 600.dp)
    }
    val targetHeight = when {
        isSearchMode -> 50.dp
        isCompact && !isHomePage -> 38.dp
        else -> 50.dp
    }
    val targetRadius = when {
        isSearchMode -> 16.dp
        isCompact && !isHomePage -> 19.dp
        else -> 25.dp
    }"""

    if old_sizing in bt:
        bt = bt.replace(old_sizing, new_sizing, 1)
        print("[OK] BottomToolbar sizing updated")
    else:
        print("[WARN] old_sizing not found in BottomToolbar.kt")

    # Part B: Box container with background & full width
    old_box = """        // Toolbar Container
        // Compact: pure transparent floating overlay, matching reference image
        Box(
            modifier = if (isCompact && !isHomePage) {
                Modifier
                    .fillMaxWidth()
                    .height(animHeight)
                    .padding(horizontal = 16.dp)
            } else {
                Modifier
                    .width(animWidth)
                    .height(animHeight)
                    .shadow(
                        elevation = if (dark) 0.dp else 10.dp,
                        shape = RoundedCornerShape(animRadius),
                        spotColor = Color.Black.copy(alpha = 0.18f)
                    )
                    .clip(RoundedCornerShape(animRadius))
                    .then(
                        if (isIncognito) {
                            Modifier.border(2.dp, colors.ds_purple, RoundedCornerShape(animRadius))
                        } else {
                            Modifier.border(0.5.dp, colors.ds_separator, RoundedCornerShape(animRadius))
                        }
                    )
                    .then(hazeMod)
                    .background(baseBgColor)
                    .padding(horizontal = 6.dp)
            },
            contentAlignment = Alignment.Center
        ) {"""

    new_box = """        // Toolbar Container: Frosted glass floating pill in both compact and expanded
        Box(
            modifier = Modifier
                .width(animWidth)
                .height(animHeight)
                .shadow(
                    elevation = if (dark) 2.dp else 8.dp,
                    shape = RoundedCornerShape(animRadius),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.35f else 0.15f)
                )
                .clip(RoundedCornerShape(animRadius))
                .then(
                    if (isIncognito) {
                        Modifier.border(2.dp, colors.ds_purple, RoundedCornerShape(animRadius))
                    } else {
                        Modifier.border(0.5.dp, colors.ds_separator, RoundedCornerShape(animRadius))
                    }
                )
                .then(hazeMod)
                .background(baseBgColor)
                .padding(horizontal = if (isCompact && !isHomePage) 12.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {"""

    if old_box in bt:
        bt = bt.replace(old_box, new_box, 1)
        print("[OK] BottomToolbar Box container updated")
    else:
        print("[WARN] old_box not found in BottomToolbar.kt")

    # Part C: Compact content inside Box
    old_compact = """            } else if (isCompact && !isHomePage) {
                // Pure floating overlay: Left icon + "Assistant", Right domain
                // Matches user reference image (no box, floating directly on content)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onExpandToolbar()
                        }
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shadowSpec = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.75f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f
                    )

                    // Left: circular white icon badge + "Assistant"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.90f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Assistant",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            style = androidx.compose.ui.text.TextStyle(shadow = shadowSpec)
                        )
                    }

                    // Right: Domain name (e.g. github.com, netflix.com)
                    Text(
                        text = displayDomain.ifEmpty { "apex" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.85f),
                        style = androidx.compose.ui.text.TextStyle(shadow = shadowSpec),
                        maxLines = 1
                    )
                }"""

    new_compact = """            } else if (isCompact && !isHomePage) {
                // Sleek full-width floating compact pill: Left lock/assistant badge + "Assistant", Right domain
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onExpandToolbar()
                        }
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: tinted circular badge + "Assistant"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.ds_tint.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = colors.ds_tint,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Assistant",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ds_text_primary
                        )
                    }

                    // Right: Domain name (e.g. github.com, netflix.com)
                    Text(
                        text = displayDomain.ifEmpty { "apex" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = colors.ds_text_secondary,
                        maxLines = 1
                    )
                }"""

    if old_compact in bt:
        bt = bt.replace(old_compact, new_compact, 1)
        print("[OK] BottomToolbar compact content updated")
    else:
        print("[WARN] old_compact not found in BottomToolbar.kt")

    with open(path_bt, "w", encoding="utf-8", newline="\r\n") as f:
        f.write(bt)
    print("[OK] BottomToolbar.kt saved")

if __name__ == "__main__":
    apply_fixes()
