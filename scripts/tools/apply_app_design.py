import sys

def update_tokens():
    path = "app/src/main/java/apex/browser/ui/ios/tokens/ApexTokens.kt"
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()

    # 1. Update separator & bg colors for sleek contrast
    old_colors = """    val lightColors = Colors(
        ds_bg_app = Color(0xFFF2F2F7),
        ds_bg_surface = Color(0xFFFFFFFF),
        ds_bg_fill = Color(0xFFEBEBF0),
        ds_bg_field = Color(0xFFE9E9EE),
        ds_text_primary = Color(0xFF000000),
        ds_text_secondary = Color(0xFF8A8A8E),
        ds_separator = Color(0x4A3C3C43), // 29%
        ds_fill_control = Color(0x1F767680), // 12%
        ds_tint = Color(0xFF007AFF),
        ds_green = Color(0xFF34C759),
        ds_orange = Color(0xFFFF9500),
        ds_pink = Color(0xFFFF2D55),
        ds_purple = Color(0xFFAF52DE),
        ds_red = Color(0xFFFF3B30),
    )

    val darkColors = Colors(
        ds_bg_app = Color(0xFF000000),
        ds_bg_surface = Color(0xFF1C1C1E),
        ds_bg_fill = Color(0xFF2C2C2E),
        ds_bg_field = Color(0xFF2C2C2E),
        ds_text_primary = Color(0xFFFFFFFF),
        ds_text_secondary = Color(0xFF8D8D93),
        ds_separator = Color(0xA6545458), // 65%
        ds_fill_control = Color(0x3D767680), // 24%
        ds_tint = Color(0xFF0A84FF),
        ds_green = Color(0xFF30D158),
        ds_orange = Color(0xFFFF9F0A),
        ds_pink = Color(0xFFFF375F),
        ds_purple = Color(0xFFBF5AF2),
        ds_red = Color(0xFFFF453A),
    )"""

    new_colors = """    val lightColors = Colors(
        ds_bg_app = Color(0xFFF4F4F7),
        ds_bg_surface = Color(0xFFFFFFFF),
        ds_bg_fill = Color(0xFFEBEBF0),
        ds_bg_field = Color(0xFFE8E8ED),
        ds_text_primary = Color(0xFF000000),
        ds_text_secondary = Color(0xFF86868B),
        ds_separator = Color(0x243C3C43), // 14% subtle hairline
        ds_fill_control = Color(0x18767680), // 9%
        ds_tint = Color(0xFF007AFF),
        ds_green = Color(0xFF34C759),
        ds_orange = Color(0xFFFF9500),
        ds_pink = Color(0xFFFF2D55),
        ds_purple = Color(0xFFAF52DE),
        ds_red = Color(0xFFFF3B30),
    )

    val darkColors = Colors(
        ds_bg_app = Color(0xFF0E0E10),
        ds_bg_surface = Color(0xFF1C1C1E),
        ds_bg_fill = Color(0xFF28282B),
        ds_bg_field = Color(0xFF28282B),
        ds_text_primary = Color(0xFFFFFFFF),
        ds_text_secondary = Color(0xFF8E8E93),
        ds_separator = Color(0x2B545458), // 17% subtle hairline (was harsh 65%)
        ds_fill_control = Color(0x26767680), // 15%
        ds_tint = Color(0xFF0A84FF),
        ds_green = Color(0xFF30D158),
        ds_orange = Color(0xFFFF9F0A),
        ds_pink = Color(0xFFFF375F),
        ds_purple = Color(0xFFBF5AF2),
        ds_red = Color(0xFFFF453A),
    )"""

    if old_colors in text:
        text = text.replace(old_colors, new_colors, 1)
        print("[OK] ApexTokens colors updated")
    else:
        print("[WARN] old_colors not found in ApexTokens.kt")

    # 2. Update Typography with tabular numbers
    old_typo = """        val footnote = TextStyle(
            fontFamily = font,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.005).sp
        )

        val caption = TextStyle(
            fontFamily = font,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.03.sp
        )"""

    new_typo = """        val footnote = TextStyle(
            fontFamily = font,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.005).sp,
            fontFeatureSettings = "tnum"
        )

        val caption = TextStyle(
            fontFamily = font,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.03.sp,
            fontFeatureSettings = "tnum"
        )"""

    if old_typo in text:
        text = text.replace(old_typo, new_typo, 1)
        print("[OK] ApexTokens typography updated with tabular numbers")
    else:
        print("[WARN] old_typo not found in ApexTokens.kt")

    with open(path, "w", encoding="utf-8", newline="\r\n") as f:
        f.write(text)

def update_home_screen():
    path = "app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt"
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()

    # Add statusBarsPadding to HomeScreen
    old_box = """    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.ds_bg_app)
            .then(hazeMod)
    ) {"""

    new_box = """    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.ds_bg_app)
            .then(hazeMod)
            .statusBarsPadding()
    ) {"""

    # Check if statusBarsPadding is imported
    if "import androidx.compose.foundation.layout.statusBarsPadding" not in text:
        text = text.replace("import androidx.compose.foundation.layout.size", "import androidx.compose.foundation.layout.size\nimport androidx.compose.foundation.layout.statusBarsPadding", 1)

    if old_box in text:
        text = text.replace(old_box, new_box, 1)
        print("[OK] HomeScreen statusBarsPadding added")
    else:
        print("[WARN] old_box not found in HomeScreen.kt")

    with open(path, "w", encoding="utf-8", newline="\r\n") as f:
        f.write(text)

def update_search_screen():
    path = "app/src/main/java/apex/browser/ui/ios/search/SearchScreen.kt"
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()

    # Add navigationBarsPadding import
    if "import androidx.compose.foundation.layout.navigationBarsPadding" not in text:
        text = text.replace("import androidx.compose.foundation.layout.statusBarsPadding", "import androidx.compose.foundation.layout.statusBarsPadding\nimport androidx.compose.foundation.layout.navigationBarsPadding", 1)

    old_col = """        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 16.dp)
                .padding(horizontal = 16.dp)
        ) {"""

    new_col = """        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 16.dp)
                .padding(horizontal = 16.dp)
        ) {"""

    if old_col in text:
        text = text.replace(old_col, new_col, 1)
        print("[OK] SearchScreen navigationBarsPadding added")
    else:
        print("[WARN] old_col not found in SearchScreen.kt")

    with open(path, "w", encoding="utf-8", newline="\r\n") as f:
        f.write(text)

def update_bottom_toolbar():
    path = "app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt"
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()

    # 1. Address field pill: add 0.5dp border
    old_pill = """                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(fieldBg)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {"""

    new_pill = """                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(fieldBg)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {"""

    if old_pill in text:
        text = text.replace(old_pill, new_pill, 1)
        print("[OK] BottomToolbar address field pill border added")
    else:
        print("[WARN] old_pill not found in BottomToolbar.kt")

    # 2. BottomSheet squircle shapes
    old_shield_sheet = """        ModalBottomSheet(
            onDismissRequest = { showShieldSheet = false },
            containerColor = colors.ds_bg_surface
        ) {"""

    new_shield_sheet = """        ModalBottomSheet(
            onDismissRequest = { showShieldSheet = false },
            containerColor = colors.ds_bg_surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {"""

    if old_shield_sheet in text:
        text = text.replace(old_shield_sheet, new_shield_sheet, 1)
        print("[OK] BottomToolbar shield sheet shape updated")
    else:
        print("[WARN] old_shield_sheet not found in BottomToolbar.kt")

    old_menu_sheet = """        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = colors.ds_bg_surface
        ) {"""

    new_menu_sheet = """        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = colors.ds_bg_surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {"""

    if old_menu_sheet in text:
        text = text.replace(old_menu_sheet, new_menu_sheet, 1)
        print("[OK] BottomToolbar menu sheet shape updated")
    else:
        print("[WARN] old_menu_sheet not found in BottomToolbar.kt")

    # 3. ToolbarIconButton 48dp touch target
    old_btn = """    Box(
        modifier = Modifier
            .size(44.dp)
            .scale(scale)"""

    new_btn = """    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(scale)"""

    if old_btn in text:
        text = text.replace(old_btn, new_btn, 1)
        print("[OK] ToolbarIconButton size updated to 48dp")
    else:
        print("[WARN] old_btn not found in BottomToolbar.kt")

    with open(path, "w", encoding="utf-8", newline="\r\n") as f:
        f.write(text)

if __name__ == "__main__":
    update_tokens()
    update_home_screen()
    update_search_screen()
    update_bottom_toolbar()
