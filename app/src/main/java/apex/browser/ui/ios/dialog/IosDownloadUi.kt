package apex.browser.ui.ios.dialog

import android.app.Activity
import android.text.Html
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.R
import apex.browser.ui.ios.tokens.ApexTheme
import apex.browser.ui.ios.tokens.apexColors

/**
 * iOS-flavoured download UI: the floating "Save video" capsule and the download alerts.
 *
 * Everything here is built from [ApexTheme] / [apexColors] so it follows the app's iOS design
 * tokens (surface, separator, tint) instead of the Material components used elsewhere.
 */

/**
 * Capsule button floating over the page, shown when the page is playing media we can save.
 *
 * iOS conventions applied: fully rounded capsule, translucent surface, tinted glyph, semibold
 * label at 15sp, and a soft shadow rather than a Material elevation.
 */
@Composable
fun IosMediaDownloadPill(
    text: String,
    darkTheme: Boolean,
    onClick: () -> Unit
) {
    ApexTheme(darkTheme = darkTheme) {
        val colors = apexColors()
        val shape = RoundedCornerShape(percent = 50)
        Row(
            modifier = Modifier
                .shadow(elevation = 12.dp, shape = shape, clip = false)
                .clip(shape)
                .background(colors.ds_bg_surface)
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_file_download),
                contentDescription = null,
                tint = colors.ds_tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                color = colors.ds_text_primary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Download confirmation as an iOS alert.
 *
 * Two actions sit side by side, iOS style; three actions stack vertically with hairline dividers.
 */
fun showIosDownloadAlert(
    activity: Activity,
    darkTheme: Boolean,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    cancelLabel: String,
    onCancel: () -> Unit = {},
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    // The message carries <b> tags for the filename; Compose Text renders plain strings only.
    val plainMessage = Html.fromHtml(message, Html.FROM_HTML_MODE_LEGACY).toString()

    showIosOverlay(activity, darkTheme) { dismiss ->
        IosAlertCard(
            title = title,
            message = plainMessage,
            primaryLabel = primaryLabel,
            onPrimary = {
                dismiss()
                onPrimary()
            },
            cancelLabel = cancelLabel,
            onCancel = {
                dismiss()
                onCancel()
            },
            secondaryLabel = secondaryLabel,
            onSecondary = onSecondary?.let { action ->
                {
                    dismiss()
                    action()
                }
            }
        )
    }
}

/**
 * Single-button iOS alert, for notices with nothing to decide — "no SD card", and the like.
 *
 * Deliberately free of optional parameters: this one is called from Java, where Kotlin defaults
 * would force every argument to be passed.
 */
fun showIosNotice(
    activity: Activity,
    darkTheme: Boolean,
    title: String,
    message: String,
    okLabel: String
) {
    val plainMessage = Html.fromHtml(message, Html.FROM_HTML_MODE_LEGACY).toString()
    showIosOverlay(activity, darkTheme) { dismiss ->
        IosAlertCard(
            title = title,
            message = plainMessage,
            primaryLabel = okLabel,
            onPrimary = { dismiss() },
            cancelLabel = null,
            onCancel = { dismiss() },
            secondaryLabel = null,
            onSecondary = null
        )
    }
}

/**
 * Hosts an iOS alert over the activity.
 *
 * Rendered as an overlay inside the activity's own view tree rather than an
 * [android.app.Dialog]: a ComposeView inside a dialog window has no ViewTree lifecycle owners
 * and crashes on some devices, while the activity's content view already provides them.
 */
private fun showIosOverlay(
    activity: Activity,
    darkTheme: Boolean,
    content: @Composable (dismiss: () -> Unit) -> Unit
) {
    val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return

    // Assigned before the overlay can receive a click, so reading it from the lambdas is safe.
    var overlay: ComposeView? = null

    fun dismissOverlay() {
        overlay?.let { view ->
            if (view.parent != null) {
                root.removeView(view)
            }
        }
    }

    val composeView = ComposeView(activity).apply {
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setContent {
            ApexTheme(darkTheme = darkTheme) {
                IosAlertScrim(onDismiss = { dismissOverlay() }) {
                    content { dismissOverlay() }
                }
            }
        }
    }

    overlay = composeView
    root.addView(composeView)
}

/** Dimmed backdrop that swallows touches and closes the alert when tapped outside the card. */
@Composable
private fun IosAlertScrim(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        // Consume taps on the card itself so only the backdrop dismisses the alert.
        Box(
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onTap = { })
            }
        ) {
            content()
        }
    }
}

@Composable
private fun IosAlertCard(
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    cancelLabel: String?,
    onCancel: () -> Unit,
    secondaryLabel: String?,
    onSecondary: (() -> Unit)?
) {
    val colors = apexColors()
    Column(
        modifier = Modifier
            .width(272.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.ds_bg_surface),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            color = colors.ds_text_primary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            color = colors.ds_text_secondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(18.dp))
        Hairline(colors.ds_separator)

        when {
            // Three actions: iOS stacks them, each separated by a hairline.
            secondaryLabel != null && onSecondary != null -> {
                AlertButton(primaryLabel, colors.ds_tint, FontWeight.SemiBold, onPrimary)
                Hairline(colors.ds_separator)
                AlertButton(secondaryLabel, colors.ds_tint, FontWeight.Normal, onSecondary)
                Hairline(colors.ds_separator)
                AlertButton(cancelLabel.orEmpty(), colors.ds_tint, FontWeight.Normal, onCancel)
            }

            // Two actions: side by side, separated by a vertical hairline.
            cancelLabel != null -> {
                Row(modifier = Modifier.fillMaxWidth()) {
                    AlertButton(cancelLabel, colors.ds_tint, FontWeight.Normal, onCancel, Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(44.dp)
                            .background(colors.ds_separator)
                    )
                    AlertButton(primaryLabel, colors.ds_tint, FontWeight.SemiBold, onPrimary, Modifier.weight(1f))
                }
            }

            // One action: a notice, full width.
            else -> AlertButton(primaryLabel, colors.ds_tint, FontWeight.SemiBold, onPrimary)
        }
    }
}

@Composable
private fun Hairline(color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
private fun AlertButton(
    label: String,
    color: Color,
    weight: FontWeight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 17.sp,
            fontWeight = weight,
            maxLines = 1
        )
    }
}
