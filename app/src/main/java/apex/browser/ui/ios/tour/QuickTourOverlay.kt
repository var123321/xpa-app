package apex.browser.ui.ios.tour

import apex.browser.R
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The first-run coach-mark tour: dims the browser, cuts a hole over one control at a
 * time and says one short line about it.
 *
 * It replaces a "how it works" onboarding page on purpose — a page is read before the
 * user has ever seen the UI, while this points at the real thing. Shown once after setup
 * and replayable from Settings.
 *
 * Targets come from [TourAnchors] (window bounds reported by the Compose bottom bar), so
 * the highlights survive rotation, the bar collapsing on scroll, and phone vs TV. If the
 * bar has not laid out yet the card still shows, just without a hole.
 *
 * Styling follows the onboarding: warm paper, ink text, one black pill. A dark modal over
 * a light browser read as a different app.
 */
@Composable
fun QuickTourOverlay(onDone: () -> Unit) {

    data class Tip(val title: String, val body: String, val anchor: () -> Rect?)

    // Left to right along the bar, one line each — the bar is at the bottom here.
    val tips = listOf(
        Tip(stringResource(R.string.tour_tip_search_title), stringResource(R.string.tour_tip_search_body)) { TourAnchors.address },
        Tip(stringResource(R.string.tour_tip_menu_title), stringResource(R.string.tour_tip_menu_body)) { TourAnchors.menu },
        Tip(stringResource(R.string.tour_tip_tabs_title), stringResource(R.string.tour_tip_tabs_body)) { TourAnchors.tabs }
    )

    var step by remember { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(Size.Zero) }
    val focus = remember { FocusRequester() }
    var nextFocused by remember { mutableStateOf(false) }
    val appear = remember { Animatable(0f) }

    val tip = tips[step.coerceIn(0, tips.lastIndex)]
    val raw = tip.anchor()
    // Anchors are in window space; the overlay knows where its own window origin is.
    val target: Rect? = raw?.translate(-origin.x, -origin.y)

    BackHandler { onDone() }

    LaunchedEffect(step) {
        appear.snapTo(0f)
        appear.animateTo(1f, tween(durationMillis = 240))
    }

    LaunchedEffect(step) {
        // Give the remote/keyboard something to press straight away. The overlay's view is
        // made VISIBLE around this point, so retry once rather than assume the first ask
        // landed (a GONE ComposeView cannot take focus).
        runCatching { focus.requestFocus() }
        kotlinx.coroutines.delay(320)
        runCatching { focus.requestFocus() }
    }

    val scrim = Color.Black.copy(alpha = 0.42f)
    val ink = Color(0xFF191410)
    val paper = Color(0xFFFBF7F1)
    val muted = Color(0xFF6F6A63)

    val screenDp = with(LocalDensity.current) {
        if (boxSize.height > 0f) boxSize.height.toDp() else 0.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                origin = it.localToWindow(Offset.Zero)
                boxSize = Size(it.size.width.toFloat(), it.size.height.toFloat())
            }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(scrim)
                target?.let { r ->
                    val pad = 8.dp.toPx()
                    val topLeft = Offset(r.left - pad, r.top - pad)
                    val size = Size(r.width + pad * 2, r.height + pad * 2)
                    // The address field is a pill, the buttons are rounded squares.
                    val radius = if (r.width > r.height * 2.2f) r.height / 2f + pad / 2f else 14.dp.toPx()
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = topLeft,
                        size = size,
                        cornerRadius = CornerRadius(radius),
                        blendMode = BlendMode.Clear
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.9f),
                        topLeft = topLeft,
                        size = size,
                        cornerRadius = CornerRadius(radius),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
            // A tap anywhere outside the card moves the tour along rather than leaking to
            // the page underneath.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { if (step < tips.lastIndex) step++ else onDone() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(
                    bottom = if (target != null && boxSize.height > 0f) {
                        (screenDp - with(LocalDensity.current) { target.top.toDp() }) + 14.dp
                    } else {
                        120.dp
                    }
                )
                .graphicsLayer {
                    alpha = appear.value
                    translationY = (1f - appear.value) * 14.dp.toPx()
                }
                .shadow(16.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(paper)
                // swallow taps on the card so they do not advance the tour
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(start = 18.dp, end = 12.dp, top = 15.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = tip.title,
                color = ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = tip.body,
                color = muted,
                fontSize = 14.sp,
                lineHeight = 19.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // dots
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(tips.size) { i ->
                        Box(
                            modifier = Modifier
                                .size(if (i == step) 15.dp else 6.dp, 6.dp)
                                .clip(CircleShape)
                                .background(if (i == step) ink else ink.copy(alpha = 0.16f))
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.action_skip),
                    color = muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onDone() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Text(
                    text = if (step < tips.lastIndex) stringResource(R.string.action_next) else stringResource(R.string.action_got_it),
                    color = paper,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .focusRequester(focus)
                        .onFocusChanged { nextFocused = it.isFocused }
                        .clip(RoundedCornerShape(50))
                        .background(ink)
                        .border(
                            width = if (nextFocused) 2.dp else 0.dp,
                            color = Color(0xFFF3A87C),
                            shape = RoundedCornerShape(50)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (step < tips.lastIndex) step++ else onDone()
                        }
                        .focusable()
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                )
            }
        }
    }
}
