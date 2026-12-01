import re

with open('HomeScreen_prev.kt', 'r', encoding='utf-8') as f:
    text = f.read()

# 1. Update HomeScreen parameters to accept onOpenSearch
text = text.replace(
    '''@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onNavigate: (String) -> Unit,
    onToggleTheme: () -> Unit = {}
)''',
    '''@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onNavigate: (String) -> Unit,
    onOpenSearch: () -> Unit = {},
    onToggleTheme: () -> Unit = {}
)'''
)

# 2. Update column count on phone to 4 so 4 squircles fit per row matching reference image
text = text.replace(
    '''    val columns = when {
        screenWidth >= 900 -> 6
        screenWidth >= 600 -> 4
        else -> 3
    }''',
    '''    val columns = when {
        screenWidth >= 900 -> 6
        screenWidth >= 600 -> 5
        else -> 4
    }'''
)

# 3. Update grid vertical and horizontal spacing
text = text.replace(
    '''            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),''',
    '''            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),'''
)

# 4. Update brand colors in INITIAL_GROUPS for pixel-perfect match to reference
text = text.replace(
    '''QuickAccessSite("AniList", "https://anilist.co", "anilist.co", Color(0xFF02A9FF)),''',
    '''QuickAccessSite("AniList", "https://anilist.co", "anilist.co", Color(0xFF0B1622)),'''
)
text = text.replace(
    '''QuickAccessSite("GitHub", "https://github.com", "github.com", Color(0xFF24292E)),''',
    '''QuickAccessSite("GitHub", "https://github.com", "github.com", Color(0xFF181717)),'''
)
text = text.replace(
    '''QuickAccessSite("Wikipedia", "https://wikipedia.org", "wikipedia.org", Color(0xFFFFFFFF)),''',
    '''QuickAccessSite("Wikipedia", "https://wikipedia.org", "wikipedia.org", Color(0xFFFFFFFF)),'''
)

# 5. Replace SiteWidgetTile with the sleek squircle app card design
old_tile_marker = '@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)\n@Composable\nfun SiteWidgetTile('
tile_pos = text.find(old_tile_marker)
if tile_pos != -1:
    text_before_tile = text[:tile_pos]
else:
    raise Exception("Could not find SiteWidgetTile in HomeScreen_prev.kt")

new_tile_and_graphics = '''@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SiteWidgetTile(
    site: QuickAccessSite,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var menuExpanded by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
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
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Squircle App Icon matching reference image
        Box(
            modifier = Modifier
                .size(60.dp)
                .shadow(
                    elevation = if (dark) 4.dp else 2.dp,
                    shape = RoundedCornerShape(18.dp),
                    clip = false
                )
                .clip(RoundedCornerShape(18.dp))
                .background(site.brandColor)
                .then(
                    if (site.brandColor == Color.White || site.brandColor == Color(0xFFFFFFFF)) {
                        Modifier.border(0.5.dp, if (dark) Color(0xFF333333) else Color(0xFFE5E7EB), RoundedCornerShape(18.dp))
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            SiteBrandGraphic(site = site, isDark = dark)
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Title label below the squircle icon
        Text(
            text = site.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ds_text_primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        )

        // Long press context menu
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
}

/**
 * Pixel-perfect vector/canvas brand graphics matching the reference image icons:
 * AniList, YouTube, GitHub, Reddit, Netflix, Wikipedia, X, Discord, and universal fallback.
 */
@Composable
fun SiteBrandGraphic(site: QuickAccessSite, isDark: Boolean) {
    val norm = site.title.lowercase().trim()
    val domain = site.domain.lowercase()

    when {
        norm == "anilist" || domain.contains("anilist") -> {
            // AniList navy background with iconic cyan & white stylized A
            androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
                val w = size.width
                val h = size.height
                val cyan = Color(0xFF02A9FF)
                // Left diagonal
                val cyanLeft = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.40f, h * 0.12f)
                    lineTo(w * 0.54f, h * 0.12f)
                    lineTo(w * 0.32f, h * 0.88f)
                    lineTo(w * 0.16f, h * 0.88f)
                    close()
                }
                drawPath(cyanLeft, color = cyan)
                // Crossbar
                val crossbar = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.26f, h * 0.58f)
                    lineTo(w * 0.82f, h * 0.58f)
                    lineTo(w * 0.78f, h * 0.70f)
                    lineTo(w * 0.22f, h * 0.70f)
                    close()
                }
                drawPath(crossbar, color = cyan)
                // Right white diagonal
                val whiteRight = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.54f, h * 0.12f)
                    lineTo(w * 0.68f, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.88f)
                    lineTo(w * 0.74f, h * 0.88f)
                    close()
                }
                drawPath(whiteRight, color = Color.White)
            }
        }
        norm == "youtube" || domain.contains("youtube") -> {
            // YouTube red background with solid white play triangle
            androidx.compose.foundation.Canvas(modifier = Modifier.size(26.dp)) {
                val w = size.width
                val h = size.height
                val playPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.36f, h * 0.24f)
                    lineTo(w * 0.74f, h * 0.50f)
                    lineTo(w * 0.36f, h * 0.76f)
                    close()
                }
                drawPath(playPath, color = Color.White)
            }
        }
        norm == "netflix" || domain.contains("netflix") -> {
            // Netflix black background with iconic bold red N
            Text(
                text = "N",
                color = Color(0xFFE50914),
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )
        }
        norm == "wikipedia" || domain.contains("wikipedia") -> {
            // Wikipedia white background with classic serif W
            Text(
                text = "W",
                color = Color(0xFF101010),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center
            )
        }
        norm == "x" || norm == "twitter" || domain.contains("x.com") || domain.contains("twitter") -> {
            // X black background with mathematical double-struck 𝕏
            Text(
                text = "\\uD835\\uDD4F",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        norm == "reddit" || domain.contains("reddit") -> {
            // Reddit orange background with white Snoo face
            androidx.compose.foundation.Canvas(modifier = Modifier.size(32.dp)) {
                val w = size.width
                val h = size.height
                val orange = Color(0xFFFF4500)
                // Left ear
                drawCircle(color = Color.White, radius = w * 0.10f, center = androidx.compose.ui.geometry.Offset(w * 0.16f, h * 0.44f))
                // Right ear
                drawCircle(color = Color.White, radius = w * 0.10f, center = androidx.compose.ui.geometry.Offset(w * 0.84f, h * 0.44f))
                // Head oval
                drawOval(
                    color = Color.White,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.26f),
                    size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.50f)
                )
                // Eyes
                drawCircle(color = orange, radius = w * 0.055f, center = androidx.compose.ui.geometry.Offset(w * 0.38f, h * 0.46f))
                drawCircle(color = orange, radius = w * 0.055f, center = androidx.compose.ui.geometry.Offset(w * 0.62f, h * 0.46f))
                // Smile
                drawArc(
                    color = orange,
                    startAngle = 10f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.36f, h * 0.52f),
                    size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.16f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.045f)
                )
            }
        }
        norm == "discord" || domain.contains("discord") -> {
            // Discord blurple background with white Clyde face
            androidx.compose.foundation.Canvas(modifier = Modifier.size(32.dp)) {
                val w = size.width
                val h = size.height
                val blurple = Color(0xFF5865F2)
                val bodyPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.24f, h * 0.30f)
                    cubicTo(w * 0.35f, h * 0.25f, w * 0.65f, h * 0.25f, w * 0.76f, h * 0.30f)
                    cubicTo(w * 0.90f, h * 0.40f, w * 0.88f, h * 0.70f, w * 0.75f, h * 0.75f)
                    lineTo(w * 0.68f, h * 0.68f)
                    cubicTo(w * 0.60f, h * 0.72f, w * 0.40f, h * 0.72f, w * 0.32f, h * 0.68f)
                    lineTo(w * 0.25f, h * 0.75f)
                    cubicTo(w * 0.12f, h * 0.70f, w * 0.10f, h * 0.40f, w * 0.24f, h * 0.30f)
                    close()
                }
                drawPath(bodyPath, color = Color.White)
                drawOval(
                    color = blurple,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.44f),
                    size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.14f)
                )
                drawOval(
                    color = blurple,
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.57f, h * 0.44f),
                    size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.14f)
                )
            }
        }
        norm == "github" || domain.contains("github") -> {
            // GitHub black background with white Octocat/G mark
            androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
                val w = size.width
                val h = size.height
                // Octocat head and ears silhouette
                val catPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.22f, h * 0.26f)
                    lineTo(w * 0.32f, h * 0.36f)
                    cubicTo(w * 0.42f, h * 0.32f, w * 0.58f, h * 0.32f, w * 0.68f, h * 0.36f)
                    lineTo(w * 0.78f, h * 0.26f)
                    lineTo(w * 0.76f, h * 0.48f)
                    cubicTo(w * 0.85f, h * 0.62f, w * 0.75f, h * 0.86f, w * 0.50f, h * 0.88f)
                    cubicTo(w * 0.25f, h * 0.86f, w * 0.15f, h * 0.62f, w * 0.24f, h * 0.48f)
                    close()
                }
                drawPath(catPath, color = Color.White)
            }
        }
        else -> {
            // General site: crisp favicon or high-contrast white monogram initial
            val favUrl = site.iconUrl ?: "https://www.google.com/s2/favicons?domain=${site.domain}&sz=128"
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = site.title.take(1).uppercase(),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (site.brandColor == Color.White) Color.Black else Color.White
                )
                coil.compose.AsyncImage(
                    model = favUrl,
                    contentDescription = site.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
'''

full_text = text_before_tile + new_tile_and_graphics

with open('app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt', 'w', encoding='utf-8') as out:
    out.write(full_text)

print('Successfully wrote HomeScreen.kt! Total length =', len(full_text))
