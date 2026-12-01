package apex.browser.ui.ios.toolbar

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlActionsSheet(
    url: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onBookmark: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.ds_bg_surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // URL preview pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                    .background(colors.ds_bg_fill)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = url,
                    fontSize = 13.sp,
                    color = colors.ds_text_secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                    .background(colors.ds_bg_fill)
            ) {
                UrlActionRow("\uD83D\uDCCB", "Copy Link") {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onCopy()
                }
                HorizontalDivider(color = colors.ds_separator, thickness = 0.5.dp)
                UrlActionRow("\uD83D\uDCE4", "Share") {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onShare()
                }
                HorizontalDivider(color = colors.ds_separator, thickness = 0.5.dp)
                UrlActionRow("\uD83D\uDCD1", "Open in New Tab") {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onNewTab()
                }
                HorizontalDivider(color = colors.ds_separator, thickness = 0.5.dp)
                UrlActionRow("\u2B50", "Add Bookmark") {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onBookmark()
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun UrlActionRow(emoji: String, label: String, onClick: () -> Unit) {
    val colors = LocalApexColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = emoji, fontSize = 18.sp, modifier = Modifier.width(32.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            color = colors.ds_text_primary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "\u203A",
            fontSize = 20.sp,
            color = colors.ds_text_secondary.copy(alpha = 0.5f)
        )
    }
}
