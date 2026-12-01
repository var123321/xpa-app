import os

code = '''package apex.browser.ui.ios.tabs

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.R
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import coil.compose.AsyncImage
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import kotlinx.coroutines.launch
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

@Composable
fun TabSwitcherScreen(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    tabs: List<TabUiItem>,
    isIncognito: Boolean = false,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onNewTab: () -> Unit,
    onToggleIncognito: () -> Unit,
    onCloseAllTabs: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    val gridState = rememberLazyGridState()
    val config = LocalConfiguration.current
    val columns = if (config.screenWidthDp >= 600) 3 else 2

    BackHandler {
        onDismiss()
    }

    val bgMod = if (hazeState != null) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = HazeMaterials.regular()
        )
    } else {
        Modifier.background(colors.ds_bg_app)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(bgMod)
            .background(if (dark || isIncognito) Color(0xFF101012) else Color(0xFFF2F2F7))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            // iOS Top Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tab Count Capsule
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                        .background(colors.ds_bg_surface)
                        .border(0.5.dp, colors.ds_separator, RoundedCornerShape(ApexTokens.Radius.pill))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${tabs.size} ${if (tabs.size == 1) "Tab" else "Tabs"}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ds_text_secondary
                    )
                }

                // Title (Clean vector icon instead of emoji)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isIncognito) {
                        Icon(
                            painter = painterResource(R.drawable.ic_privacy_shield),
                            contentDescription = null,
                            tint = colors.ds_purple,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Private Browsing",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_purple
                        )
                    } else {
                        Text(
                            text = "Tabs",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary
                        )
                    }
                }

                // Done Button
                Text(
                    text = "Done",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ds_tint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            // Safari-style 2-Column Tab Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(tabs, key = { it.id }) { tab ->
                    TabGridCard(
                        tab = tab,
                        isIncognito = isIncognito,
                        onSelect = { onSelectTab(tab.index) },
                        onClose = { onCloseTab(tab.index) }
                    )
                }
            }
        }

        // iOS Bottom Action Bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .shadow(elevation = 16.dp, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(colors.ds_bg_surface.copy(alpha = if (dark) 0.96f else 0.94f))
                    .border(0.5.dp, colors.ds_separator, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Private Mode Toggle Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(if (isIncognito) colors.ds_purple.copy(alpha = 0.16f) else colors.ds_fill_control)
                            .border(
                                0.5.dp,
                                if (isIncognito) colors.ds_purple.copy(alpha = 0.4f) else colors.ds_separator,
                                RoundedCornerShape(ApexTokens.Radius.pill)
                            )
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onToggleIncognito()
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (isIncognito) colors.ds_purple else colors.ds_text_secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Private",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isIncognito) colors.ds_purple else colors.ds_text_primary
                            )
                        }
                    }

                    // Plus (New Tab) Button
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colors.ds_tint)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onNewTab()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "New Tab",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Close All action
                    Text(
                        text = "Close All",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ds_red,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onCloseAllTabs()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabGridCard(
    tab: TabUiItem,
    isIncognito: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Swipe-to-dismiss offset
    val offsetX = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }

    // Press scale
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
    )

    val closeInteraction = remember { MutableInteractionSource() }
    val isClosePressed by closeInteraction.collectIsPressedAsState()
    val closeScale by animateFloatAsState(
        targetValue = if (isClosePressed) 0.8f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
    )

    val isActive = tab.isCurrent
    val borderColor = when {
        isActive -> colors.ds_tint
        isIncognito -> colors.ds_purple.copy(alpha = 0.45f)
        else -> colors.ds_separator
    }
    val borderWidth = if (isActive) 2.dp else 0.5.dp
    val dismissThresholdPx = with(density) { 90.dp.toPx() }

    AnimatedVisibility(
        visible = !isClosing,
        enter = scaleIn(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = scaleOut(targetScale = 0.7f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.78f)
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .scale(cardScale)
                .shadow(
                    elevation = if (isActive) 8.dp else 3.dp,
                    shape = RoundedCornerShape(16.dp),
                    spotColor = if (isActive) colors.ds_tint.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.12f)
                )
                .clip(RoundedCornerShape(16.dp))
                .border(borderWidth, borderColor, RoundedCornerShape(16.dp))
                .background(colors.ds_bg_surface)
                .pointerInput(tab.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (kotlin.math.abs(offsetX.value) > dismissThresholdPx) {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    val target = if (offsetX.value > 0) 1500f else -1500f
                                    offsetX.animateTo(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                                    isClosing = true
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
                            scope.launch {
                                offsetX.snapTo(offsetX.value + dragAmount)
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onSelect()
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Card Header (Favicon + Title + Close Button)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(colors.ds_bg_fill)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Favicon squircle
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.ds_fill_control),
                        contentAlignment = Alignment.Center
                    ) {
                        if (tab.favicon != null) {
                            Image(
                                bitmap = tab.favicon.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        } else if (tab.domain.isNotEmpty()) {
                            AsyncImage(
                                model = "https://www.google.com/s2/favicons?domain=${tab.domain}&sz=64",
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = null,
                                tint = colors.ds_text_secondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = tab.title.ifEmpty { "New Tab" },
                        fontSize = 12.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        color = colors.ds_text_primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // Close Button (X)
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .scale(closeScale)
                            .clip(CircleShape)
                            .background(colors.ds_fill_control)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = null
                            ) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                isClosing = true
                                onClose()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = colors.ds_text_secondary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                // Card Thumbnail / Body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(if (dark) Color(0xFF141416) else Color(0xFFF9F9FB))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (tab.domain.isNotEmpty()) {
                            Text(
                                text = tab.domain.replace(Regex("^www\\\\."), ""),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) colors.ds_tint else colors.ds_text_secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                    .background(colors.ds_tint.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Active",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ds_tint
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
'''

with open('app/src/main/java/apex/browser/ui/ios/tabs/TabSwitcherScreen.kt', 'w', encoding='utf-8') as f:
    f.write(code)

print('Wrote modern 2-column TabGrid and Deck TabSwitcherScreen.kt')
