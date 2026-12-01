import re

def main():
    # 1. Update BottomToolbar.kt so on isHomePage, shield & reload do not take space inside the pill
    path_tb = 'app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt'
    with open(path_tb, 'r', encoding='utf-8') as f:
        tb = f.read()

    old_shield = '''                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Shield Icon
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
                            }

                            Spacer(modifier = Modifier.width(6.dp))'''

    new_shield = '''                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isHomePage) {
                                // Left Shield Icon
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
                                }

                                Spacer(modifier = Modifier.width(6.dp))
                            }'''

    old_reload = '''                            Spacer(modifier = Modifier.width(6.dp))

                            // Right: Reload button (download lives in its own affordance)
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
                            }'''

    new_reload = '''                            if (!isHomePage) {
                                Spacer(modifier = Modifier.width(6.dp))

                                // Right: Reload button (download lives in its own affordance)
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
                                }
                            }'''

    if old_shield in tb and old_reload in tb:
        tb = tb.replace(old_shield, new_shield)
        tb = tb.replace(old_reload, new_reload)
        with open(path_tb, 'w', encoding='utf-8') as f:
            f.write(tb)
        print("Updated BottomToolbar.kt")
    else:
        print("BottomToolbar targets not found")

    # 2. Update HomeScreen.kt subtitle
    path_hs = 'app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt'
    with open(path_hs, 'r', encoding='utf-8') as f:
        hs = f.read()

    old_sub = 'text = if (protectionEnabled) "Blocking ads & trackers on all sites" else "Ads & trackers allowed on all sites"'
    new_sub = 'text = if (protectionEnabled) "Blocking ads & trackers" else "Ads & trackers allowed"'
    if old_sub in hs:
        hs = hs.replace(old_sub, new_sub)
        with open(path_hs, 'w', encoding='utf-8') as f:
            f.write(hs)
        print("Updated HomeScreen.kt subtitle")
    else:
        print("HomeScreen subtitle not found")

if __name__ == '__main__':
    main()
