package apex.browser.ui.ios.tabs

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import apex.browser.R
import apex.browser.ui.TouchTarget
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

data class TabUiItem(
    val id: Int,
    val index: Int,
    val title: String,
    val url: String,
    val domain: String,
    val isCurrent: Boolean,
    val favicon: Bitmap? = null
)

/**
 * Full-screen tab list.
 *
 * The visual language follows the usual browser tab-switcher: a quiet header with a back
 * chevron, a title, search and an overflow menu; one tall row per tab with a thumbnail,
 * favicon, title, URL and a close button; the current tab marked by an accent outline; and
 * a floating pill at the bottom for the tab counter, a new incognito tab and a new tab.
 */
@Composable
fun TabSwitcherScreen(
    modifier: Modifier = Modifier,
    tabs: List<TabUiItem>,
    isIncognito: Boolean = false,
    statusBarTopPaddingDp: Float = 0f,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onHome: () -> Unit,
    onCloseAllTabs: () -> Unit,
    onSearch: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    val density = LocalDensity.current

    val rootStatusBarTopDp = run {
        val insets = ViewCompat.getRootWindowInsets(view)
        val px = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top
            ?: insets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top
            ?: 0
        px / density.density
    }
    val topPadding = max(statusBarTopPaddingDp, rootStatusBarTopDp)

    val background = when {
        isIncognito -> Color(0xFF0E0A14)
        dark -> Color(0xFF111113)
        else -> Color(0xFFF2F2F7)
    }
    val accent = if (isIncognito) colors.ds_purple else colors.ds_tint
    val cardSurface = if (isIncognito) Color(0xFF241A31) else if (dark) Color(0xFF37373A) else Color(0xFFFFFFFF)
    val cardSurfaceActive = if (isIncognito) Color(0xFF30233F) else if (dark) Color(0xFF454549) else Color(0xFFFFFFFF)
    val pillSurface = if (isIncognito) Color(0xFF2A2036) else if (dark) Color(0xFF3B3B3E) else Color(0xFFFFFFFF)
    val pillSelected = if (isIncognito) Color(0xFF3D2E4E) else if (dark) Color(0xFF4D4D50) else Color(0xFFE8E8ED)

    BackHandler {
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPadding.dp)
        ) {
            TabHeader(
                title = if (isIncognito) stringResource(R.string.tabs_private_label) else stringResource(R.string.tabs),
                isIncognito = isIncognito,
                accent = accent,
                onBack = onDismiss,
                onSearch = onSearch,
                onNewTab = onNewTab,
                onNewIncognitoTab = onNewIncognitoTab,
                onCloseAllTabs = onCloseAllTabs
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 118.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tabs, key = { it.id }) { tab ->
                    TabRowCard(
                        tab = tab,
                        isIncognito = isIncognito,
                        accent = accent,
                        cardSurface = cardSurface,
                        activeSurface = cardSurfaceActive,
                        onSelect = { onSelectTab(tab.index) },
                        onClose = { onCloseTab(tab.index) }
                    )
                }
            }
        }

        BottomActionBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            tabCount = tabs.size,
            pillSurface = pillSurface,
            pillSelected = pillSelected,
            onCloseAllTabs = onCloseAllTabs,
            onHome = onHome,
            onNewTab = onNewTab
        )
    }
}

@Composable
private fun TabHeader(
    title: String,
    isIncognito: Boolean,
    accent: Color,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onCloseAllTabs: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(start = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderIconButton(
            iconRes = R.drawable.ic_arrow_back_ios,
            contentDescription = stringResource(R.string.a11y_back),
            tint = colors.ds_text_primary,
            onClick = onBack
        )

        Spacer(modifier = Modifier.width(4.dp))

        if (isIncognito) {
            Icon(
                painter = painterResource(R.drawable.ic_incognito_24),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Text(
            text = title,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
            color = colors.ds_text_primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.weight(1f))

        HeaderIconButton(
            iconRes = R.drawable.ic_search_rounded,
            contentDescription = stringResource(R.string.a11y_search_tabs),
            tint = colors.ds_text_primary,
            onClick = onSearch
        )

        Box {
            HeaderIconButton(
                iconRes = R.drawable.ic_more_vertical,
                contentDescription = stringResource(R.string.a11y_tab_options),
                tint = colors.ds_text_primary,
                onClick = { menuOpen = true }
            )

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = RoundedCornerShape(16.dp),
                containerColor = if (dark) Color(0xFF2C2C2E) else Color.White,
                tonalElevation = 0.dp,
                shadowElevation = 14.dp
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.a11y_new_tab), color = colors.ds_text_primary) },
                    onClick = {
                        menuOpen = false
                        onNewTab()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tabs_new_incognito), color = colors.ds_text_primary) },
                    onClick = {
                        menuOpen = false
                        onNewIncognitoTab()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.a11y_close_all_tabs), color = colors.ds_text_primary) },
                    onClick = {
                        menuOpen = false
                        onCloseAllTabs()
                    }
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun TabRowCard(
    tab: TabUiItem,
    isIncognito: Boolean,
    accent: Color,
    cardSurface: Color,
    activeSurface: Color,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val offsetX = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val dismissThresholdPx = with(density) { 96.dp.toPx() }

    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
    )

    val closeInteraction = remember { MutableInteractionSource() }
    val isClosePressed by closeInteraction.collectIsPressedAsState()
    val closeScale by animateFloatAsState(
        targetValue = if (isClosePressed) 0.82f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
    )

    val isActive = tab.isCurrent
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(98.dp)
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .scale(cardScale)
            .shadow(
                elevation = if (isActive) 10.dp else 2.dp,
                shape = shape,
                spotColor = if (isActive) accent.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.18f)
            )
            .clip(shape)
            .background(if (isActive) activeSurface else cardSurface)
            .then(
                if (isActive) Modifier.border(2.dp, accent, shape) else Modifier
            )
            .pointerInput(tab.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (kotlin.math.abs(offsetX.value) > dismissThresholdPx) {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                val target = if (offsetX.value > 0) 1400f else -1400f
                                offsetX.animateTo(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                                closing = true
                                onClose()
                            } else {
                                offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                    }
                )
            }
            .clickable(interactionSource = interaction, indication = null) {
                if (!closing) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onSelect()
                }
            }
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabThumbnail(
                tab = tab,
                isIncognito = isIncognito,
                modifier = Modifier.size(76.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TabFavicon(tab = tab, size = 18.dp)

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = tab.title.ifBlank { stringResource(R.string.action_new_tab) },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp,
                        color = colors.ds_text_primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    TouchTarget(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(interactionSource = closeInteraction, indication = null) {
                                if (!closing) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    closing = true
                                    onClose()
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .scale(closeScale)
                                .clip(CircleShape)
                                .background(colors.ds_fill_control),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close_rounded),
                                contentDescription = stringResource(R.string.a11y_close_tab),
                                tint = colors.ds_text_secondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = displayUrl(tab),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = colors.ds_text_secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 26.dp, end = 30.dp)
                )
            }
        }
    }
}

@Composable
private fun TabThumbnail(
    tab: TabUiItem,
    isIncognito: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (isIncognito) Color(0xFF7B5CA8) else siteTint(tab.domain)
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        tint.copy(alpha = 0.85f),
                        tint.copy(alpha = 0.45f),
                        Color(0xFF101014)
                    )
                )
            )
    ) {
        // Suggestion of a page's chrome so the tile reads as a tiny screenshot.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f))
                )
            }
        }

        TabFavicon(
            tab = tab,
            size = 30.dp,
            modifier = Modifier.align(Alignment.Center)
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .height(2.dp)
                        .width(if (it == 0) 18.dp else 10.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.30f))
                )
            }
        }
    }
}

@Composable
private fun TabFavicon(
    tab: TabUiItem,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val colors = LocalApexColors.current
    val shape = RoundedCornerShape(size / 4)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.ds_fill_control),
        contentAlignment = Alignment.Center
    ) {
        if (tab.favicon != null) {
            Image(
                bitmap = tab.favicon.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.14f)
            )
        } else {
            val letter = tab.domain
                .removePrefix("www.")
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                ?: "•"
            Text(
                text = letter,
                fontSize = (size.value * 0.58f).sp,
                fontWeight = FontWeight.Bold,
                color = colors.ds_text_primary
            )
        }
    }
}

@Composable
private fun BottomActionBar(
    modifier: Modifier = Modifier,
    tabCount: Int,
    pillSurface: Color,
    pillSelected: Color,
    onCloseAllTabs: () -> Unit,
    onHome: () -> Unit,
    onNewTab: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(58.dp)
                .shadow(elevation = 18.dp, shape = RoundedCornerShape(29.dp), spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(RoundedCornerShape(29.dp))
                .background(pillSurface)
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillIconButton(
                iconRes = R.drawable.ic_delete_sweep,
                contentDescription = stringResource(R.string.a11y_close_all_tabs),
                tint = colors.ds_text_primary,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onCloseAllTabs()
                }
            )

            // Selected item: tab count with a small badge, mirroring a tab switcher's "current" pill.
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .height(58.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(pillSelected),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_tabs),
                        contentDescription = null,
                        tint = colors.ds_text_primary,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 1.dp, end = 4.dp)
                        .size(19.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tabCount.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF111113)
                    )
                }
            }

            PillIconButton(
                iconRes = R.drawable.ic_home_rounded,
                contentDescription = stringResource(R.string.a11y_home),
                tint = colors.ds_text_primary,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onHome()
                }
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .size(58.dp)
                .shadow(elevation = 18.dp, shape = CircleShape, spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(CircleShape)
                .background(pillSurface)
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onNewTab()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add_rounded),
                contentDescription = stringResource(R.string.a11y_new_tab),
                tint = colors.ds_text_primary,
                modifier = Modifier.size(27.dp)
            )
        }
    }
}

@Composable
private fun PillIconButton(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    val view = LocalView.current

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(23.dp)
        )
    }
}

/**
 * The address line under a tab title. Local start pages do not have a meaningful URL to
 * show (a `file:///data/user/0/...` path only makes the list noisier), so they get a
 * human label instead.
 */
@Composable
private fun displayUrl(tab: TabUiItem): String {
    val url = tab.url
    return when {
        url.isBlank() -> stringResource(R.string.action_new_tab)
        url.startsWith("file://") || url.startsWith("apex://") || url.startsWith("about:") ->
            stringResource(R.string.start_page)
        else -> {
            // Bidi-isolate the URL (U+2066 LRI … U+2069 PDI). In an RTL locale the
            // paragraph direction would otherwise push a trailing "/" or "?q=…" to the
            // left of the host, so the same URL reads differently per language.
            // Isolating the run is what desktop browsers do for URL labels.
            "\u2066" + url + "\u2069"
        }
    }
}

/** A stable, site-flavoured colour for the thumbnail tile. */
private fun siteTint(domain: String): Color {
    val host = domain.lowercase()
    return when {
        host.contains("x.com") || host == "twitter.com" -> Color(0xFF262626)
        host.contains("facebook") -> Color(0xFF1877F2)
        host.contains("google") -> Color(0xFF4285F4)
        host.contains("youtube") -> Color(0xFFCC0000)
        host.contains("instagram") -> Color(0xFFC13584)
        host.contains("reddit") -> Color(0xFFFF4500)
        host.contains("wikipedia") -> Color(0xFF3A3A3A)
        host.contains("github") -> Color(0xFF2D333B)
        host.isBlank() -> Color(0xFF3A3A3C)
        else -> {
            val palette = listOf(
                Color(0xFF1D4ED8),
                Color(0xFF0F766E),
                Color(0xFF7C3AED),
                Color(0xFFB91C1C),
                Color(0xFFB45309),
                Color(0xFF334155),
                Color(0xFFBE185D)
            )
            palette[(host.hashCode() and 0x7FFFFFFF) % palette.size]
        }
    }
}
