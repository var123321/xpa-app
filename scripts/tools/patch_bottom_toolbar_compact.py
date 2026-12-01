with open('app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt', 'r', encoding='utf-8') as f:
    code = f.read()

# Add LocalConfiguration import if missing
if 'import androidx.compose.ui.platform.LocalConfiguration' not in code:
    code = code.replace(
        'import androidx.compose.ui.platform.LocalView',
        'import androidx.compose.ui.platform.LocalConfiguration\nimport androidx.compose.ui.platform.LocalView'
    )

# Replace the sizing & animation logic
old_anim_block = '''    // Slide down completely when scrolling down on web pages (removes big background)
    val isHidingOnScroll = isCompact && !isHomePage && !isSearchMode
    val animOffsetY by animateDpAsState(
        targetValue = if (isHidingOnScroll) 120.dp else 0.dp,
        animationSpec = tween(280, easing = FastOutSlowInEasing)
    )

    // Animations for compact vs expanded vs search mode
    val targetWidth = if (isSearchMode) 800.dp else 640.dp
    val targetHeight = if (isSearchMode) 52.dp else 54.dp
    val targetRadius = if (isSearchMode) 16.dp else 28.dp

    val animHeight by animateDpAsState(targetHeight, animationSpec = tween(260))
    val animRadius by animateDpAsState(targetRadius, animationSpec = tween(260))'''

new_anim_block = '''    // Sizing & animation: expands to full Safari toolbar, collapses to sleek compact URL pill on scroll down
    val config = LocalConfiguration.current
    val maxBarWidth = (config.screenWidthDp.dp - 20.dp).coerceAtLeast(300.dp)
    val targetWidth = when {
        isSearchMode -> maxBarWidth
        isCompact && !isHomePage -> 210.dp
        else -> minOf(maxBarWidth, 600.dp)
    }
    val targetHeight = when {
        isSearchMode -> 52.dp
        isCompact && !isHomePage -> 36.dp
        else -> 54.dp
    }
    val targetRadius = when {
        isSearchMode -> 16.dp
        isCompact && !isHomePage -> 18.dp
        else -> 28.dp
    }

    val animWidth by animateDpAsState(targetWidth, animationSpec = tween(260, easing = FastOutSlowInEasing))
    val animHeight by animateDpAsState(targetHeight, animationSpec = tween(260, easing = FastOutSlowInEasing))
    val animRadius by animateDpAsState(targetRadius, animationSpec = tween(260, easing = FastOutSlowInEasing))'''

code = code.replace(old_anim_block, new_anim_block)

# Replace outer box modifier
old_box = '''    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = animOffsetY)
            .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 4.dp),
        contentAlignment = Alignment.BottomCenter
    ) {'''

new_box = '''    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 4.dp),
        contentAlignment = Alignment.BottomCenter
    ) {'''

code = code.replace(old_box, new_box)

# Replace toolbar container box modifier
old_container = '''        // Toolbar Container
        Box(
            modifier = Modifier
                .widthIn(max = targetWidth)
                .fillMaxWidth(1f)
                .height(animHeight)'''

new_container = '''        // Toolbar Container
        Box(
            modifier = Modifier
                .width(animWidth)
                .height(animHeight)'''

code = code.replace(old_container, new_container)

# Add compact mini URL pill
old_else = '''                    )
                }
            } else {
                // Expanded Safari Toolbar'''

new_else = '''                    )
                }
            } else if (isCompact && !isHomePage) {
                // Compact Safari Mini URL Pill (shown when scrolling down)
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
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = colors.ds_text_secondary,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = displayDomain.ifEmpty { "Apex" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ds_text_primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                // Expanded Safari Toolbar'''

code = code.replace(old_else, new_else)

with open('app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt', 'w', encoding='utf-8') as f:
    f.write(code)

print("BottomToolbar.kt compact mode updated successfully!")
