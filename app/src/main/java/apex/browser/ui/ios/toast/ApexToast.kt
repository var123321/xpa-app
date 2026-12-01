package apex.browser.ui.ios.toast

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.R
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark
import kotlinx.coroutines.delay

/**
 * Urgency levels matching the UX Notifications & Toasts specification.
 * - SUCCESS: Auto-dismissing confirmation with green badge + checkmark
 * - INFO: Subtle system/action confirmation (e.g. copied, bookmarked)
 * - WARNING: Time-to-act or degraded state (offline, limit approached)
 * - ERROR: Failure requiring attention
 * - NEUTRAL: Plain informational toast
 */
enum class ToastUrgency {
    SUCCESS,
    INFO,
    WARNING,
    ERROR,
    NEUTRAL
}

/**
 * Parses message text to determine semantic urgency and icon matching Uxcel guidelines.
 */
fun inferToastUrgency(message: String): Pair<ToastUrgency, Int> {
    val lower = message.lowercase()
    return when {
        lower.contains("saved") || lower.contains("copied") || lower.contains("added") ||
        lower.contains("downloaded") || lower.contains("published") || lower.contains("success") || lower.contains("✓") ->
            Pair(ToastUrgency.SUCCESS, R.drawable.ic_check_rounded)

        lower.contains("deleted") || lower.contains("removed") || lower.contains("close") ->
            Pair(ToastUrgency.INFO, R.drawable.ic_delete_rounded)

        lower.contains("warning") || lower.contains("offline") || lower.contains("limit") || lower.contains("busy") ->
            Pair(ToastUrgency.WARNING, R.drawable.ic_warning_rounded)

        lower.contains("error") || lower.contains("fail") || lower.contains("corrupt") || lower.contains("blocked") ->
            Pair(ToastUrgency.ERROR, R.drawable.ic_close_rounded)

        lower.contains("tab") ->
            Pair(ToastUrgency.NEUTRAL, R.drawable.ic_tab_rounded)

        else ->
            Pair(ToastUrgency.NEUTRAL, R.drawable.ic_info_rounded)
    }
}

/**
 * Polished Craft-tier floating toast capsule following UX Notifications & Toasts rules:
 * - Color + Icon urgency coding (never color alone)
 * - Pill shape with frosted glass surface and subtle border
 * - Concise, scannable copy
 * - Tactile action button
 */
@Composable
fun ApexToast(
    message: String,
    urgency: ToastUrgency? = null,
    @DrawableRes customIconRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current

    val (inferredUrgency, defaultIconRes) = remember(message) { inferToastUrgency(message) }
    val effectiveUrgency = urgency ?: inferredUrgency
    val iconRes = customIconRes ?: defaultIconRes

    val (badgeBg, iconColor) = when (effectiveUrgency) {
        ToastUrgency.SUCCESS -> Pair(colors.ds_green.copy(alpha = 0.16f), colors.ds_green)
        ToastUrgency.INFO -> Pair(colors.ds_tint.copy(alpha = 0.16f), colors.ds_tint)
        ToastUrgency.WARNING -> Pair(colors.ds_orange.copy(alpha = 0.18f), colors.ds_orange)
        ToastUrgency.ERROR -> Pair(colors.ds_red.copy(alpha = 0.18f), colors.ds_red)
        ToastUrgency.NEUTRAL -> Pair(colors.ds_fill_control, colors.ds_text_secondary)
    }

    Box(
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(ApexTokens.Radius.pill),
                spotColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.15f)
            )
            .clip(RoundedCornerShape(ApexTokens.Radius.pill))
            .background(colors.ds_bg_surface.copy(alpha = if (dark) 0.94f else 0.96f))
            .border(0.5.dp, colors.ds_separator.copy(alpha = 0.8f), RoundedCornerShape(ApexTokens.Radius.pill))
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .widthIn(min = 160.dp, max = 380.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Semantic Icon with subtle circular badge
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(15.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Message text (concise and scannable)
            Text(
                text = message,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ds_text_primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )

            // Optional Action (e.g. "Undo")
            if (actionLabel != null && onAction != null) {
                val actionSource = remember { MutableInteractionSource() }
                val isPressed by actionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.92f else 1f,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .scale(scale)
                        .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                        .background(colors.ds_tint.copy(alpha = 0.15f))
                        .clickable(interactionSource = actionSource, indication = null) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onAction()
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ds_tint
                    )
                }
            }
        }
    }
}

/**
 * Adapter composable for Compose SnackbarHost rendering the craft-tier ApexToast.
 */
@Composable
fun ApexSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data: SnackbarData ->
        ApexToast(
            message = data.visuals.message,
            actionLabel = data.visuals.actionLabel,
            onAction = { data.performAction() }
        )
    }
}

/**
 * In-sheet HUD toast state controller for overlaying quick feedback over modal sheets.
 */
@Composable
fun rememberApexToastState(): ApexToastState {
    return remember { ApexToastState() }
}

class ApexToastState {
    var isVisible by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set
    var urgency by mutableStateOf(ToastUrgency.NEUTRAL)
        private set
    var iconRes by mutableStateOf<Int?>(null)
        private set

    fun show(msg: String, toastUrgency: ToastUrgency? = null, customIcon: Int? = null) {
        val (infUrgency, infIcon) = inferToastUrgency(msg)
        message = msg
        urgency = toastUrgency ?: infUrgency
        iconRes = customIcon ?: infIcon
        isVisible = true
    }

    fun dismiss() {
        isVisible = false
    }
}

/**
 * In-sheet animated HUD toast overlay for bottom sheets.
 */
@Composable
fun ApexSheetToastOverlay(
    state: ApexToastState,
    modifier: Modifier = Modifier,
    durationMs: Long = 3000L
) {
    val view = LocalView.current

    LaunchedEffect(state.isVisible, state.message) {
        if (state.isVisible) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            delay(durationMs)
            state.dismiss()
        }
    }

    AnimatedVisibility(
        visible = state.isVisible,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                slideInVertically(
                    initialOffsetY = { 60 },
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                ) +
                scaleIn(initialScale = 0.90f, animationSpec = spring(dampingRatio = 0.8f)),
        exit = fadeOut(tween(140)) +
               slideOutVertically(targetOffsetY = { 30 }, animationSpec = tween(140)) +
               scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
        modifier = modifier
    ) {
        ApexToast(
            message = state.message,
            urgency = state.urgency,
            customIconRes = state.iconRes
        )
    }
}
