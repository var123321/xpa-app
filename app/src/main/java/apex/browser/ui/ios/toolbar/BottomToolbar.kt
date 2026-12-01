package apex.browser.ui.ios.toolbar

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.ui.BlurSupport
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tour.TourAnchors
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import com.slapps.cupertino.CupertinoButton
import com.slapps.cupertino.CupertinoButtonDefaults
import com.slapps.cupertino.CupertinoSwitch
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import apex.browser.R
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.toggleable
import apex.browser.ui.ios.search.DEFAULT_SEARCH_ENGINES
import apex.browser.ui.ios.search.EngineMark
import apex.browser.ui.ios.search.SearchEngineItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomToolbar(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    tabCount: Int = 1,
    currentUrl: String = "",
    displayDomain: String = "",
    isHomePage: Boolean = true,
    isIncognito: Boolean = false,
    siteBrandColor: Color? = null,
    blockedCountOnPage: Int = 0,
    protectionEnabled: Boolean = true,
    downloadActive: Boolean = false,
    downloadProgress: Float = 0f,
    downloadFileName: String = "",
    isCompact: Boolean = false,
    isSearchMode: Boolean = false,
    searchQuery: String = "",
    selectedEngine: SearchEngineItem = DEFAULT_SEARCH_ENGINES[0],
    onSelectEngine: (SearchEngineItem) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: (String) -> Unit = {},
    onCancelSearch: () -> Unit = {},
    onExpandToolbar: () -> Unit = {},
    onOpenTabs: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onReload: () -> Unit = {},
    onDownload: () -> Unit = {},
    onBack: () -> Unit = {},
    onForward: () -> Unit = {},
    onShare: () -> Unit = {},
    onHome: () -> Unit = {},
    onNewTab: () -> Unit = {},
    onBookmarks: () -> Unit = {},
    onHistory: () -> Unit = {},
    onDownloads: () -> Unit = {},
    onSettings: () -> Unit = {},
    onToggleDesktop: () -> Unit = {},
    onFindInPage: () -> Unit = {},
    onPreviousTab: () -> Unit = {},
    onNextTab: () -> Unit = {},
    pageProgress: Float = 0f,
    isPageLoading: Boolean = false,
    textZoom: Int = 100,
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onResetZoom: () -> Unit = {},
    onCopyLink: () -> Unit = {},
    isForceDark: Boolean = false,
    onForceDarkToggle: () -> Unit = {},
    onUrlLongPress: () -> Unit = {}
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // Resolved once, up here: `.semantics {}` lambdas are not @Composable, so the accessibility
    // strings have to be plain values by the time they are captured.
    val engineDescText = stringResource(R.string.toolbar_search_engine_desc, selectedEngine.name)
    val enginePickLabel = stringResource(R.string.a11y_select_engine)
    val addressFieldDesc = stringResource(R.string.toolbar_search_or_address)
    val clearQueryLabel = stringResource(R.string.toolbar_clear_query)
    val cancelSearchLabel = stringResource(R.string.toolbar_cancel_search)
    val homeDescText = stringResource(R.string.toolbar_home_desc)
    val expandAddressLabel = stringResource(R.string.a11y_expand_address)
    val privacyLabel = stringResource(R.string.a11y_privacy_protections)
    val downloadMediaLabel = stringResource(R.string.a11y_download_media)
    val reportBrokenLabel = stringResource(R.string.a11y_report_broken_site)
    val blockerSettingsLabel = stringResource(R.string.a11y_open_blocker_settings)

    var showMenuSheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var siteBlockedEnabled by remember { mutableStateOf(true) }
    var engineMenuExpanded by remember { mutableStateOf(false) }

    // Tab swipe dots feedback
    var showTabDots by remember { mutableStateOf(false) }
    var swipeAccumulator by remember { mutableFloatStateOf(0f) }

    androidx.compose.runtime.LaunchedEffect(showTabDots) {
        if (showTabDots) {
            kotlinx.coroutines.delay(1300)
            showTabDots = false
        }
    }

    // Dynamic scaling for font size enlargement and accessible touch targets
    val fontScale = LocalDensity.current.fontScale.coerceIn(1.0f, 2.0f)
    val fontScaleFactor = 1f + (fontScale - 1f) * 0.35f

    // Accessible color tokens for WCAG 2.2 AA (4.5:1 text contrast on light/dark surfaces)
    val textSecondaryAccessible = if (dark) colors.ds_text_secondary else Color(0xFF59595E)
    val tintAccessible = if (dark) colors.ds_tint else Color(0xFF0066CC)

    // --- Comet chrome -------------------------------------------------------
    // The bar wears the Comet (Perplexity) browser's visual language: a near-black
    // dock, an address pill that is *brighter* than the dock, ink that carries a
    // trace of the brand teal instead of neutral grey, and exactly one accent.
    // Scoped to this file on purpose — the rest of the app keeps the iOS palette.
    val cometInk = if (dark) Color(0xFFE9E7E2) else Color(0xFF17353B)
    val cometInkMuted = if (dark) Color(0xFF8C8C88) else Color(0xFF8A9698)
    val cometDock = if (dark) Color(0xFF0C0C0E) else Color(0xFFF0EFEC)
    val cometField = if (dark) Color(0xFF1F1F23) else Color(0xFFFFFFFF)
    val cometAccent = if (dark) Color(0xFF22B8C4) else Color(0xFF0E7C86)

    // Full-Width Docked Safari / Arc Style Bar: 64dp bar, sleek small glass capsule pill
    val targetCapsuleHeight = when {
        isSearchMode -> 40.dp
        isCompact -> 20.dp
        else -> 44.dp
    }
    val targetToolbarHeight = when {
        // Search always wins over the collapsed state — a 24dp strip is no place to type, and
        // the field can be opened while the page is still scrolled.
        isSearchMode -> 60.dp
        // Scrolling collapses the whole dock, not just the pill inside it: what the user
        // actually feels is the band the page gets back, so the bar drops to a thin strip.
        isCompact -> 24.dp
        else -> 64.dp
    }

    val toolbarSpring = spring<Dp>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
    val animCapsuleHeight by animateDpAsState(targetCapsuleHeight, animationSpec = toolbarSpring)
    val animToolbarHeight by animateDpAsState(targetToolbarHeight, animationSpec = toolbarSpring)

    // Frosted Glass Full-Width Background
    // The bar must read as a distinct surface above the page. A high-alpha fill over
    // `ds_bg_surface` collapses into the page's own dark grey, so the bar is lifted a
    // step (0xFF232326 in dark) and stays only just translucent.
    val bgAlpha = if (dark) 0.98f else 0.96f
    val barSurface = cometDock
    val baseBgColor = barSurface.copy(alpha = bgAlpha)

    val hazeMod = if (hazeState != null && BlurSupport.isAvailable(LocalContext.current)) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = HazeMaterials.thin()
        )
    } else {
        // No blur: the translucent `baseBgColor` applied below is the fallback.
        Modifier
    }

    // Full-Width Docked Container (touching screen edges, no floating margins)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(animToolbarHeight)
            .then(hazeMod)
            .background(baseBgColor),
        contentAlignment = Alignment.Center
    ) {
        // Tab Indicator Dots (shown for 1.3s on swipe)
        if (showTabDots && !isSearchMode) {
            Row(
                modifier = Modifier
                    .offset(y = (-56).dp)
                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                    .background(cometField)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(minOf(tabCount, 5)) { idx ->
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (idx == 0) cometAccent else cometInkMuted.copy(alpha = 0.5f))
                    )
                }
            }
        }

        // No neutral separator: in the Comet skin the dock separates from the page by
        // tone alone. Incognito keeps one hairline as its only remaining cue.
        if (isIncognito) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.ds_purple)
            )
        }

        // Sleek Single-Tint Hairline Loading Progress Bar
        val animPageProgress by animateFloatAsState(
            targetValue = pageProgress,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )

        if (isPageLoading && animPageProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(animPageProgress.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(cometAccent)
            )
        }

        // Inner Content Row (full width with horizontal padding for controls)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isSearchMode) {
                // Active Search Toolbar (docked bar with Call-to-Action)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(animCapsuleHeight)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(cometField)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Search engine dropdown trigger
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 34.dp, minHeight = 36.dp)
                                    .clickable(
                                        role = Role.DropdownList,
                                        onClickLabel = enginePickLabel
                                    ) { engineMenuExpanded = true }
                                    .semantics {
                                        contentDescription = engineDescText
                                        role = Role.DropdownList
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // The engine's real mark; the initial stands in offline.
                                    EngineMark(
                                        engine = selectedEngine,
                                        size = 18.dp,
                                        tileColor = Color.Transparent,
                                        markInset = 0f
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    val chevronRotation by animateFloatAsState(
                                        targetValue = if (engineMenuExpanded) 180f else 0f,
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_keyboard_arrow_down_rounded),
                                        contentDescription = null,
                                        tint = cometInkMuted,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .graphicsLayer { rotationZ = chevronRotation }
                                    )
                                }

                                DropdownMenu(
                                    expanded = engineMenuExpanded,
                                    onDismissRequest = { engineMenuExpanded = false }
                                ) {
                                    DEFAULT_SEARCH_ENGINES.forEach { eng ->
                                        val isCurrent = eng.id == selectedEngine.id
                                        val engColor = Color(eng.brandColorHex)
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        EngineMark(
                                                            engine = eng,
                                                            size = 20.dp,
                                                            tileColor = Color.Transparent,
                                                            markInset = 0f
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            text = eng.name,
                                                            fontSize = 15.sp,
                                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (isCurrent) engColor else colors.ds_text_primary
                                                        )
                                                    }
                                                    if (isCurrent) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_check_rounded),
                                                            contentDescription = null,
                                                            tint = engColor,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                onSelectEngine(eng)
                                                engineMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            val searchFocus = remember { FocusRequester() }
                            LaunchedEffect(Unit) {
                                searchFocus.requestFocus()
                            }

                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(searchFocus)
                                    .semantics {
                                        contentDescription = addressFieldDesc
                                    },
                                singleLine = true,
                                cursorBrush = SolidColor(cometAccent),
                                textStyle = ApexTokens.Typography.body.copy(
                                    color = cometInk,
                                    fontSize = 15.5.sp
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Go
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        val q = searchQuery.trim()
                                        if (q.isNotEmpty()) {
                                            onSearchSubmit(q)
                                        }
                                    }
                                ),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.toolbar_search_hint_engine, selectedEngine.name),
                                            style = ApexTokens.Typography.body.copy(fontSize = 14.5.sp),
                                            color = cometInkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            )

                            if (searchQuery.isNotEmpty()) {
                                val clearInteraction = remember { MutableInteractionSource() }
                                val clearPressed by clearInteraction.collectIsPressedAsState()
                                val clearScale by animateFloatAsState(
                                    targetValue = if (clearPressed) 0.82f else 1f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = clearInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClickLabel = clearQueryLabel
                                        ) { onSearchQueryChange("") }
                                        .semantics {
                                            contentDescription = clearQueryLabel
                                            role = Role.Button
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                scaleX = clearScale
                                                scaleY = clearScale
                                            }
                                            .clip(CircleShape)
                                            .background(cometInkMuted.copy(alpha = 0.20f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_close_rounded),
                                            contentDescription = null,
                                            tint = cometInk,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Call-to-action button: Search (if text entered) or Cancel
                    if (searchQuery.trim().isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(19.dp))
                                .background(cometAccent)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.toolbar_search_action)
                                ) { onSearchSubmit(searchQuery.trim()) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.toolbar_search_action),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dark) Color(0xFF06272B) else Color.White
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = cancelSearchLabel
                                ) { onCancelSearch() }
                                .semantics {
                                    contentDescription = cancelSearchLabel
                                    role = Role.Button
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.toolbar_cancel),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = cometInkMuted
                            )
                        }
                    }
                }
            } else if (isCompact) {
                // Scrolled state: the dock and the pill both lose height and nothing else — the
                // full width and the domain stay put, so the type never re-flows. Scrolling is
                // the only trigger; every other state keeps the tall field.
                val compactDescription = stringResource(R.string.a11y_address_collapsed, displayDomain.ifEmpty { "Apex" })
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        // A 20dp strip is a poor thumb target on its own, so the whole band is the
                        // target — it has nothing else to do when collapsed.
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = expandAddressLabel
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onExpandToolbar()
                        }
                        .semantics {
                            contentDescription = compactDescription
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(animCapsuleHeight)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(cometField)
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Same privacy-shield metaphor as the expanded bar: one symbol, one meaning.
                        if (!isHomePage) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shield_fill),
                                contentDescription = null,
                                tint = if (protectionEnabled) cometInk else colors.ds_red,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = displayDomain.ifEmpty { "Apex" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = cometInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                // Expanded Safari Toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Home (48x48dp accessible touch target)
                    ToolbarIconButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onHome()
                        },
                        contentDescription = homeDescText
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home_rounded),
                            contentDescription = null,
                            tint = cometInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Centre: Address Field Pill
                    // Comet puts everything the page needs inside one surface: the privacy shield
                    // (with its live blocked count) on the leading edge, the domain centred, and
                    // reload on the trailing edge. Equal 36dp slots on both sides keep the domain
                    // optically centred however wide the count gets.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(animCapsuleHeight)
                            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                            .background(cometField),
                        contentAlignment = Alignment.Center
                    ) {
                        // Download progress fill
                        if (downloadActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .fillMaxWidth(downloadProgress.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(cometAccent.copy(alpha = 0.22f))
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Leading slot: privacy shield + blocked count, now inside the pill
                            if (!isHomePage) {
                                val shieldDescription = buildString {
                                    append(stringResource(R.string.a11y_shield_label) + " ")
                                    append((if (protectionEnabled) stringResource(R.string.a11y_shield_active) else stringResource(R.string.a11y_shield_paused)) + " ")
                                    if (blockedCountOnPage > 0) {
                                        append(stringResource(R.string.a11y_shield_blocked_count, blockedCountOnPage) + " ")
                                    } else {
                                        append(stringResource(R.string.a11y_shield_none_blocked) + " ")
                                    }
                                    append(stringResource(R.string.a11y_shield_details))
                                }

                                val shieldInteraction = remember { MutableInteractionSource() }
                                val shieldPressed by shieldInteraction.collectIsPressedAsState()
                                val shieldScale by animateFloatAsState(
                                    targetValue = if (shieldPressed) 0.85f else 1f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                                )

                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .fillMaxHeight()
                                        .clickable(
                                            interactionSource = shieldInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClickLabel = privacyLabel
                                        ) {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                            showShieldSheet = true
                                        }
                                        .semantics {
                                            contentDescription = shieldDescription
                                            role = Role.Button
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = shieldScale
                                            scaleY = shieldScale
                                        },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_shield_fill),
                                            contentDescription = null,
                                            tint = when {
                                                !protectionEnabled -> colors.ds_red
                                                blockedCountOnPage > 0 -> cometAccent
                                                else -> cometInk
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (blockedCountOnPage > 0) {
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = if (blockedCountOnPage > 99) "99+" else "$blockedCountOnPage",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (protectionEnabled) cometAccent else colors.ds_red
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Home has no shield, so no leading slot either: the placeholder
                                // starts at the pill's own padding and fills the rest of the
                                // field. The old 36dp spacer kept it optically centred but left a
                                // dead gap on the right, and the text still truncated anyway.
                                Spacer(modifier = Modifier.width(10.dp))
                            }

                            // Centre Domain / Search Action Area (Accessible click, long press, TalkBack semantics)
                            val domainA11yDescription = if (isHomePage) {
                                stringResource(R.string.a11y_address_home_field)
                            } else {
                                stringResource(R.string.a11y_address_page_field, displayDomain.ifEmpty { "Apex" })
                            }

                            @OptIn(ExperimentalFoundationApi::class)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                                    // The first-run tour highlights the pill; it reads this rect.
                                    .onGloballyPositioned { TourAnchors.address = it.boundsInWindow() }
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                            onOpenSearch()
                                        },
                                        onLongClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            onUrlLongPress()
                                        }
                                    )
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures(
                                            onHorizontalDrag = { _, dragAmount ->
                                                swipeAccumulator += dragAmount
                                            },
                                            onDragEnd = {
                                                if (swipeAccumulator > 70f) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                    onPreviousTab()
                                                    showTabDots = true
                                                } else if (swipeAccumulator < -70f) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                    onNextTab()
                                                    showTabDots = true
                                                }
                                                swipeAccumulator = 0f
                                            },
                                            onDragCancel = {
                                                swipeAccumulator = 0f
                                            }
                                        )
                                    }
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = domainA11yDescription
                                    },
                                horizontalArrangement = if (isHomePage) Arrangement.Start else Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isHomePage) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_search_fill),
                                        contentDescription = null,
                                        tint = cometInkMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.toolbar_search_or_address),
                                        // Takes the rest of the field so the placeholder never
                                        // ends short of the trailing reload button.
                                        modifier = Modifier.weight(1f),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = cometInkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = if (downloadActive && downloadProgress > 0f) {
                                            "${(downloadProgress * 100).toInt()}% · $downloadFileName"
                                        } else {
                                            displayDomain.ifEmpty { "Apex" }
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = cometInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // Trailing slot: reload / stop loading
                            val reloadInteraction = remember { MutableInteractionSource() }
                            // Hoisted: semantics{} is not a composable scope, so stringResource
                            // cannot be called inside it.
                            val reloadLabel = if (isPageLoading) {
                                stringResource(R.string.a11y_stop_loading)
                            } else {
                                stringResource(R.string.a11y_reload_page)
                            }
                            val reloadPressed by reloadInteraction.collectIsPressedAsState()
                            val reloadScale by animateFloatAsState(
                                targetValue = if (reloadPressed) 0.82f else 1f,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                            )
                            val reloadTransition = rememberInfiniteTransition(label = "reloadRotation")
                            val reloadRotation by reloadTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 850, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "reloadRotation"
                            )

                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .fillMaxHeight()
                                    .clickable(
                                        interactionSource = reloadInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = reloadLabel
                                    ) {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        onReload()
                                    }
                                    .semantics {
                                        contentDescription = reloadLabel
                                        role = Role.Button
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_refresh_rounded),
                                    contentDescription = null,
                                    tint = if (isPageLoading) cometAccent else cometInk,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .graphicsLayer {
                                            scaleX = reloadScale
                                            scaleY = reloadScale
                                            rotationZ = if (isPageLoading) reloadRotation else 0f
                                        }
                                )
                            }
                        }
                    }

                    // Dedicated "save media" button (48x48dp accessible touch target)
                    AnimatedVisibility(
                        visible = downloadActive,
                        enter = fadeIn(animationSpec = tween(180)) +
                                scaleIn(initialScale = 0.5f, animationSpec = tween(240, easing = FastOutSlowInEasing)),
                        exit = fadeOut(animationSpec = tween(120)) +
                                scaleOut(targetScale = 0.5f, animationSpec = tween(120))
                    ) {
                        val downloading = downloadProgress > 0f && downloadProgress < 1f
                        val downloadDescription = if (downloading) {
                            stringResource(R.string.a11y_media_downloading, (downloadProgress * 100).toInt())
                        } else {
                            stringResource(R.string.a11y_media_detected)
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = downloadMediaLabel
                                ) {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onDownload()
                                }
                                .semantics {
                                    contentDescription = downloadDescription
                                    role = Role.Button
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (downloading) {
                                    Canvas(modifier = Modifier.size(34.dp)) {
                                        val stroke = 2.dp.toPx()
                                        val radius = (size.minDimension - stroke) / 2f
                                        drawArc(
                                            color = cometAccent,
                                            startAngle = -90f,
                                            sweepAngle = 360f * downloadProgress,
                                            useCenter = false,
                                            topLeft = Offset((size.width - radius * 2) / 2f, (size.height - radius * 2) / 2f),
                                            size = Size(radius * 2, radius * 2),
                                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                                        )
                                    }
                                }
                                Icon(
                                    painter = painterResource(R.drawable.ic_download_fill),
                                    contentDescription = null,
                                    tint = cometAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Right: Lightning Menu Button (48x48dp accessible touch target)
                    ToolbarIconButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            showMenuSheet = true
                        },
                        contentDescription = stringResource(R.string.toolbar_menu_desc),
                        anchor = { TourAnchors.menu = it }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_bolt_fill),
                            contentDescription = null,
                            tint = cometInk,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Rightmost: Tabs (48x48dp accessible touch target)
                    val tabBadgeScale = remember { Animatable(1f) }
                    var prevTabCount by remember { mutableIntStateOf(tabCount) }
                    LaunchedEffect(tabCount) {
                        if (tabCount != prevTabCount) {
                            prevTabCount = tabCount
                            tabBadgeScale.animateTo(1.28f, animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                            tabBadgeScale.animateTo(1.0f, animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                        }
                    }
                    ToolbarIconButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onOpenTabs()
                        },
                        contentDescription = pluralStringResource(R.plurals.toolbar_tabs_desc, tabCount, tabCount),
                        anchor = { TourAnchors.tabs = it }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tabs_fluent_filled),
                            contentDescription = null,
                            tint = cometInk,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = tabBadgeScale.value
                                    scaleY = tabBadgeScale.value
                                }
                        )
                    }
                }
            }
        }
    }

    // Shield Bottom Sheet
    if (showShieldSheet) {
        ModalBottomSheet(
            onDismissRequest = { showShieldSheet = false },
            containerColor = colors.ds_bg_surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.ds_green),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_privacy_shield),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                blockedCountOnPage <= 0 -> stringResource(R.string.privacy_none_blocked)
                                blockedCountOnPage == 1 -> stringResource(R.string.privacy_one_blocked)
                                else -> stringResource(R.string.privacy_items_blocked, blockedCountOnPage)
                            },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ds_text_primary
                        )
                        Text(
                            text = displayDomain.ifEmpty { stringResource(R.string.toolbar_current_page) },
                            fontSize = 13.sp,
                            color = colors.ds_text_secondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_fill)
                        .toggleable(
                            value = siteBlockedEnabled,
                            role = Role.Switch,
                            onValueChange = { siteBlockedEnabled = it }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.toolbar_block_site),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ds_text_primary
                    )
                    CupertinoSwitch(
                        checked = siteBlockedEnabled,
                        onCheckedChange = { /* handled by row toggleable */ }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_fill)
                        .padding(14.dp)
                ) {
                    BreakdownRow(stringResource(R.string.privacy_breakdown_ads), "8")
                    Divider(color = colors.ds_separator, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 6.dp))
                    BreakdownRow(stringResource(R.string.privacy_breakdown_trackers), "4")
                    Divider(color = colors.ds_separator, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 6.dp))
                    BreakdownRow(stringResource(R.string.privacy_breakdown_cookies), stringResource(R.string.privacy_value_cleaned))
                    Divider(color = colors.ds_separator, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 6.dp))
                    BreakdownRow(stringResource(R.string.privacy_breakdown_popups), "0")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Force Dark Mode toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_fill)
                        .toggleable(
                            value = isForceDark,
                            role = Role.Switch,
                            onValueChange = { onForceDarkToggle() }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.toolbar_force_dark), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.ds_text_primary)
                        Text(text = stringResource(R.string.toolbar_override_colors), fontSize = 12.sp, color = textSecondaryAccessible)
                    }
                    CupertinoSwitch(
                        checked = isForceDark,
                        onCheckedChange = { /* handled by row toggleable */ }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.ds_fill_control)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = reportBrokenLabel
                            ) { showShieldSheet = false }
                            .semantics { role = Role.Button }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = stringResource(R.string.toolbar_site_broken), color = tintAccessible, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.ds_fill_control)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = blockerSettingsLabel
                            ) { showShieldSheet = false; onSettings() }
                            .semantics { role = Role.Button }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = stringResource(R.string.toolbar_blocker_settings), color = tintAccessible, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Main Lightning Menu Bottom Sheet (Clean Vector Icons)
    if (showMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = colors.ds_bg_surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Top Action Bar: Back · Forward · Reload · Share · Home
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_fill)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SheetQuickAction(R.drawable.ic_arrow_back_rounded, "Back") { showMenuSheet = false; onBack() }
                    SheetQuickAction(R.drawable.ic_arrow_forward_rounded, stringResource(R.string.action_forward)) { showMenuSheet = false; onForward() }
                    SheetQuickAction(R.drawable.ic_refresh_rounded, stringResource(R.string.action_reload)) { showMenuSheet = false; onReload() }
                    SheetQuickAction(R.drawable.ic_share_rounded, stringResource(R.string.action_share)) { showMenuSheet = false; onShare() }
                    SheetQuickAction(R.drawable.ic_home_rounded, "Home") { showMenuSheet = false; onHome() }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Inset Grouped Menu Rows with Vector Icons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_fill)
                ) {
                    MenuRowItem(stringResource(R.string.action_new_tab), { Icon(painterResource(R.drawable.ic_add_rounded), null, tint = colors.ds_tint, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onNewTab() }
                    Divider(color = colors.ds_separator, thickness = 0.5.dp)
                    MenuRowItem(stringResource(R.string.action_bookmarks), { Icon(painterResource(R.drawable.ic_bookmark_rounded), null, tint = colors.ds_orange, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onBookmarks() }
                    Divider(color = colors.ds_separator, thickness = 0.5.dp)
                    MenuRowItem(stringResource(R.string.action_history), { Icon(painterResource(R.drawable.ic_history_rounded), null, tint = colors.ds_tint, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onHistory() }
                    Divider(color = colors.ds_separator, thickness = 0.5.dp)
                    MenuRowItem(stringResource(R.string.action_downloads), { Icon(painterResource(R.drawable.ic_download_rounded), null, tint = colors.ds_green, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onDownloads() }
                    Divider(color = colors.ds_separator, thickness = 0.5.dp)
                    MenuRowItem(stringResource(R.string.menu_desktop_site), { Icon(painterResource(R.drawable.ic_desktop_windows_rounded), null, tint = colors.ds_text_secondary, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onToggleDesktop() }
                    Divider(color = colors.ds_separator, thickness = 0.5.dp)
                    MenuRowItem(stringResource(R.string.action_find), { Icon(painterResource(R.drawable.ic_find_in_page_rounded), null, tint = colors.ds_tint, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onFindInPage() }
                    Divider(color = colors.ds_separator, thickness = 0.5.dp)
                    MenuRowItem(stringResource(R.string.settings), { Icon(painterResource(R.drawable.ic_settings_rounded), null, tint = colors.ds_text_secondary, modifier = Modifier.size(19.dp)) }) { showMenuSheet = false; onSettings() }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

@Composable
fun BreakdownRow(label: String, value: String) {
    val colors = LocalApexColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 14.sp, color = colors.ds_text_secondary)
        Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.ds_text_primary)
    }
}

@Composable
fun SheetQuickAction(
    @androidx.annotation.DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    )
    val iconTilt by animateFloatAsState(
        targetValue = if (isPressed) -6f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = colors.ds_tint,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { rotationZ = iconTilt }
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.ds_text_secondary
        )
    }
}

@Composable
fun MenuRowItem(
    title: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val rowBg = if (isPressed) colors.ds_fill_control else Color.Transparent
    val iconScale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
                .clip(RoundedCornerShape(8.dp))
                .background(colors.ds_fill_control),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            color = colors.ds_text_primary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "›",
            fontSize = 20.sp,
            fontWeight = FontWeight.Light,
            color = colors.ds_text_secondary.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun ToolbarIconButton(
    onClick: () -> Unit,
    contentDescription: String? = null,
    /** Reports this button's window bounds to the first-run tour, when one is running. */
    anchor: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.45f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    )

    val semanticsMod = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Button
        }
    } else Modifier

    Box(
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (anchor != null) Modifier.onGloballyPositioned { anchor(it.boundsInWindow()) } else Modifier)
            .then(semanticsMod)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.alpha(alpha)) {
            content()
        }
    }
}

