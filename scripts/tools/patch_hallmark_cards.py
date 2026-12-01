import re

def main():
    path_hs = 'app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt'
    with open(path_hs, 'r', encoding='utf-8') as f:
        content = f.read()

    # 1. Redesign SiteWidgetTile: remove card-in-a-card, eliminate redundant domain, give clean proportional height
    old_tile_pattern = r'@OptIn\(androidx\.compose\.foundation\.ExperimentalFoundationApi::class\)\s*@Composable\s*fun SiteWidgetTile\([\s\S]*?^\}'

    new_tile = '''@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SiteWidgetTile(
    site: QuickAccessSite,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LocalApexColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var menuExpanded by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
    )

    val faviconUrl = site.iconUrl ?: "https://www.google.com/s2/favicons?domain=${site.domain}&sz=128"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.ds_bg_surface)
            .border(0.5.dp, colors.ds_separator, RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                },
                onLongClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    menuExpanded = true
                }
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AsyncImage(
            model = faviconUrl,
            contentDescription = site.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(36.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = site.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ds_text_primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        // Context Menu
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Open") },
                onClick = {
                    menuExpanded = false
                    onClick()
                }
            )
            DropdownMenuItem(
                text = { Text("Copy link") },
                onClick = {
                    menuExpanded = false
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", site.url))
                }
            )
            DropdownMenuItem(
                text = { Text("Remove", color = colors.ds_red) },
                onClick = {
                    menuExpanded = false
                    onRemove()
                }
            )
        }
    }
}'''

    content, n = re.subn(old_tile_pattern, new_tile, content, flags=re.MULTILINE)
    print(f"Replaced SiteWidgetTile: {n} match")

    # 2. Redesign Curated Collections banner to remove nested purple box (Hallmark rule: no card in card)
    old_curated = '''            // ── 1.4 Curated Collections Banner Card ──
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.ds_bg_surface)
                        .border(0.5.dp, colors.ds_separator, RoundedCornerShape(16.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            lastInteraction = System.currentTimeMillis()
                            showPacksSheet = true
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.ds_purple.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_file_download),
                            contentDescription = null,
                            tint = colors.ds_purple,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))'''

    new_curated = '''            // ── 1.4 Curated Collections Banner Card ──
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.ds_bg_surface)
                        .border(0.5.dp, colors.ds_separator, RoundedCornerShape(16.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            lastInteraction = System.currentTimeMillis()
                            showPacksSheet = true
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_file_download),
                        contentDescription = null,
                        tint = colors.ds_tint,
                        modifier = Modifier.size(22.dp)
                    )

                    Spacer(modifier = Modifier.width(14.dp))'''

    if old_curated in content:
        content = content.replace(old_curated, new_curated)
        print("Replaced Curated Collections banner")
    else:
        print("Curated Collections pattern not found")

    with open(path_hs, 'w', encoding='utf-8') as f:
        f.write(content)
    print("HomeScreen.kt saved successfully!")

if __name__ == '__main__':
    main()
