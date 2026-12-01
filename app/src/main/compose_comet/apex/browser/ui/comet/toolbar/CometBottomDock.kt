package apex.browser.ui.comet.toolbar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.ui.comet.animation.CometPhysics
import apex.browser.ui.comet.animation.cometPressScale
import apex.browser.ui.comet.components.BorderBeamContainer
import apex.browser.ui.comet.components.BorderBeamVariant
import apex.browser.ui.comet.theme.CometTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.materials.HazeMaterials
import io.github.alexzhirkevich.cupertino.adaptive.AdaptiveCircularProgressIndicator
import io.github.alexzhirkevich.cupertino.adaptive.ExperimentalAdaptiveApi

/**
 * Decoupled Frosted-Glass Bottom Dock Toolbar (The Comet Interface).
 *
 * Hardware-accelerated presentation shell anchored strictly to the bottom of the viewport.
 * Dynamically wrapped with Haze 2.0.1 [hazeChild] using [HazeMaterials.thin()] combined
 * with a calculated deep dark overlay tint (`Color.Black.copy(alpha = 0.4f)`).
 * Enables locked 120fps fluid scrolling of underlying web and dashboard elements.
 *
 * Supports two spring-interpolated states:
 * 1. Resting state: High-density control bar showing domain label, reload, tab counter chip, and action menu.
 * 2. Active search state: iOS-compliant URL editor with glowing [BorderBeamContainer], clear action,
 *    [AdaptiveCircularProgressIndicator], and Cupertino "Cancel" action.
 */
@OptIn(ExperimentalAdaptiveApi::class)
@Composable
fun CometBottomDock(
    hazeState: HazeState,
    currentUrl: String,
    searchQuery: String,
    isSearchActive: Boolean,
    isLoading: Boolean,
    tabCount: Int,
    isShieldActive: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onActivateSearch: () -> Unit,
    onCancelSearch: () -> Unit,
    onClearQuery: () -> Unit,
    onReload: () -> Unit,
    onTabCounterClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = CometTheme.metrics
    val typography = CometTheme.typography
    val focusManager = LocalFocusManager.current

    // Fixed decoupled floating dock container
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = metrics.layoutMargin, vertical = metrics.dockBottomPadding)
            // Fluid 24dp edge clipping for floating panel aesthetics
            .clip(RoundedCornerShape(metrics.dockCornerRadius))
            // Hyper-performance hardware-accelerated translucent background masking
            .hazeChild(
                state = hazeState,
                shape = RoundedCornerShape(metrics.dockCornerRadius),
                style = HazeMaterials.thin()
            )
            // Calculated deep dark overlay tint for high-contrast legibility
            .background(Color.Black.copy(alpha = 0.40f))
            // 1dp crisp hairline border
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(metrics.dockCornerRadius)
            )
            // Native iOS spring layout adjustments
            .animateContentSize(
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioLowBouncy
                )
            )
            .padding(metrics.cellPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(metrics.cellPadding)
        ) {
            // ==========================================
            // RESTING STATE CONTROLS (Left side)
            // ==========================================
            if (!isSearchActive) {
                // Privacy Shield Indicator (Fulguris Adblock anchor)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isShieldActive) Color(0x2600E5FF) else Color(0x0FFFFFFF)
                        )
                        .cometPressScale(
                            targetScale = CometPhysics.ButtonPressedScaleFactor,
                            onClick = onActivateSearch
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isShieldActive) "🛡️" else "🛡",
                        fontSize = 15.sp
                    )
                }
            }

            // ==========================================
            // CENTER: INLINE URL / SEARCH PILL
            // ==========================================
            BorderBeamContainer(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(metrics.pillCornerRadius))
                    .background(Color(0x1AFFFFFF))
                    .border(
                        width = 1.dp,
                        color = if (isSearchActive) Color(0x4D00E5FF) else Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(metrics.pillCornerRadius)
                    ),
                active = isSearchActive, // Pauses beam animation when not searching to save GPU cycles
                variant = BorderBeamVariant.Ocean,
                cornerRadius = metrics.pillCornerRadius,
                borderWidth = 1.5.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isSearchActive) {
                        // Active search field with Cupertino text ergonomics
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onQueryChange,
                            modifier = Modifier.weight(1f),
                            textStyle = typography.urlField.copy(
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(Color(0xFF00E5FF)),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    focusManager.clearFocus()
                                    onSubmitUrl(searchQuery)
                                }
                            ),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search or type URL…",
                                        style = typography.urlField.copy(
                                            color = Color.White.copy(alpha = 0.35f)
                                        )
                                    )
                                }
                                innerTextField()
                            }
                        )

                        // Progress indicator or Clear Button
                        if (isLoading) {
                            AdaptiveCircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color(0xFF00E5FF)
                            )
                        } else if (searchQuery.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x33FFFFFF))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onClearQuery() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✕",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.70f)
                                )
                            }
                        }
                    } else {
                        // Resting state URL / domain representation
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .cometPressScale(onClick = onActivateSearch),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (currentUrl.isEmpty()) "Search or type web address" else currentUrl,
                                style = typography.urlField.copy(
                                    color = if (currentUrl.isEmpty()) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Subtle reload glyph
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .cometPressScale(
                                    targetScale = CometPhysics.ButtonPressedScaleFactor,
                                    onClick = onReload
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                AdaptiveCircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = Color(0xFF00E5FF)
                                )
                            } else {
                                Text(
                                    text = "↻",
                                    fontSize = 15.sp,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TRAILING ACTIONS (Cancel or Tabs/Menu)
            // ==========================================
            if (isSearchActive) {
                // Native Cupertino "Cancel" action with spring dismiss
                Text(
                    text = "Cancel",
                    style = typography.bodyMedium.copy(
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier
                        .cometPressScale(
                            targetScale = CometPhysics.ButtonPressedScaleFactor,
                            onClick = {
                                focusManager.clearFocus()
                                onCancelSearch()
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                )
            } else {
                // Tab Count Chip (Fulguris TabsManager anchor)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x1AFFFFFF))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .cometPressScale(
                            targetScale = CometPhysics.ButtonPressedScaleFactor,
                            onClick = onTabCounterClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tabCount.toString(),
                        style = typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    )
                }

                // Action Menu Bolt (Fulguris overflow menu anchor)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .cometPressScale(
                            targetScale = CometPhysics.ButtonPressedScaleFactor,
                            onClick = onMenuClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⚡",
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}
