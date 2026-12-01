package apex.browser.ui.ios.sheets

import apex.browser.R
import android.app.DownloadManager
import android.content.Context
import android.text.format.Formatter
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import apex.browser.ui.ios.tokens.LocalApexDark

// ────────────────────────────────────────────────────────
// Data model
// ────────────────────────────────────────────────────────

/**
 * Lightweight snapshot of one DownloadManager row, suitable for Compose state.
 */
data class DownloadItem(
    val id: Long,
    val title: String,
    val subtitle: String,
    val status: Int,
    val isFailed: Boolean,
    val isOrphaned: Boolean,
    val isInProgress: Boolean,
    val isPaused: Boolean,
    val isSuccessful: Boolean,
    val bytesDownloaded: Long,
    val totalSize: Long,
    val mimeType: String?,
    val localUri: String?,
    val originalUri: String?,
    val hasFile: Boolean,
)

/**
 * Reads all downloads from the system DownloadManager into a list of [DownloadItem].
 */
fun queryDownloads(context: Context): List<DownloadItem> {
    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return emptyList()
    val cursor = dm.query(DownloadManager.Query()) ?: return emptyList()
    val items = mutableListOf<DownloadItem>()
    cursor.use { c ->
        while (c.moveToNext()) {
            val id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
            val title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)) ?: "Unknown"
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val localUri = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            val originalUri = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
            val bytesDownloaded = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val totalSize = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val mimeType = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE))

            val isSuccessful = status == DownloadManager.STATUS_SUCCESSFUL
            val isFailed = status == DownloadManager.STATUS_FAILED
            val isInProgress = status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING
            val isPaused = status == DownloadManager.STATUS_PAUSED

            val hasFile = isSuccessful && localUri != null && run {
                try {
                    java.io.File(android.net.Uri.parse(localUri).path ?: "").exists()
                } catch (_: Exception) { false }
            }
            val isOrphaned = isSuccessful && localUri != null && !hasFile

            // Build subtitle: status text or size
            val subtitle = when {
                isInProgress -> {
                    val pct = if (totalSize > 0) (bytesDownloaded * 100 / totalSize).toInt() else -1
                    val dl = Formatter.formatShortFileSize(context, bytesDownloaded)
                    val tot = if (totalSize > 0) Formatter.formatShortFileSize(context, totalSize) else "?"
                    if (pct >= 0) context.getString(R.string.downloads_status_downloading, pct, dl, tot) else context.getString(R.string.downloads_status_downloading_short, dl)
                }
                isPaused -> context.getString(R.string.downloads_status_paused)
                isFailed -> context.getString(R.string.downloads_status_failed)
                isOrphaned -> context.getString(R.string.downloads_status_missing)
                isSuccessful && totalSize > 0 -> Formatter.formatShortFileSize(context, totalSize)
                else -> ""
            }

            // Get display title from local URI filename if available
            val displayTitle = if (localUri != null) {
                try {
                    val fn = java.io.File(android.net.Uri.parse(localUri).path ?: "").name
                    if (fn.isNotBlank()) fn else title
                } catch (_: Exception) { title }
            } else {
                // Try original URI
                if (originalUri != null) {
                    try {
                        var fn = android.net.Uri.parse(originalUri).path?.substringAfterLast('/')
                        if (fn != null) {
                            if (fn.contains('?')) fn = fn.substringBefore('?')
                            if (fn.contains('#')) fn = fn.substringBefore('#')
                            if (fn.isNotBlank()) fn else title
                        } else title
                    } catch (_: Exception) { title }
                } else title
            }

            items.add(DownloadItem(
                id = id,
                title = displayTitle,
                subtitle = subtitle,
                status = status,
                isFailed = isFailed,
                isOrphaned = isOrphaned,
                isInProgress = isInProgress,
                isPaused = isPaused,
                isSuccessful = isSuccessful,
                bytesDownloaded = bytesDownloaded,
                totalSize = totalSize,
                mimeType = mimeType,
                localUri = localUri,
                originalUri = originalUri,
                hasFile = hasFile,
            ))
        }
    }
    // Most recent first
    return items.asReversed()
}

// ────────────────────────────────────────────────────────
// Main sheet
// ────────────────────────────────────────────────────────

/**
 * iOS-style Downloads bottom sheet.
 *
 * Replaces the old PreferenceFragmentCompat sheet with a Compose ModalBottomSheet
 * that matches BookmarksHistorySheet's design language: iOS grabber, large title,
 * inset-grouped cards with hairline dividers, proper empty state, and iOS
 * destructive-action colour semantics (red for delete/remove).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsSheet(
    onOpenFolder: () -> Unit,
    onCleanUp: () -> Unit,
    onRemoveAll: () -> Unit,
    onDeleteAll: () -> Unit,
    onDownloadClick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val context = LocalContext.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var downloads by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }

    // Query downloads on launch
    LaunchedEffect(Unit) {
        downloads = queryDownloads(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7),
        dragHandle = {
            // iOS-style pill grabber
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(ApexTokens.Radius.pill))
                    .background(if (dark) Color(0xFF48484A) else Color(0xFFC7C7CC))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 34.dp)
        ) {
            // ── Sheet title
            Text(
                text = stringResource(R.string.downloads_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ds_text_primary,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 14.dp)
            )

            // ── Actions card (inset grouped)
            SectionLabel(stringResource(R.string.downloads_actions))
            InsetGroupedCard(
                items = listOf(
                    IosRow(
                        icon = "📁",
                        title = stringResource(R.string.downloads_open_folder),
                        subtitle = null,
                        tint = colors.ds_tint,
                        onClick = onOpenFolder
                    ),
                    IosRow(
                        icon = "🧹",
                        title = stringResource(R.string.downloads_clean_up),
                        subtitle = stringResource(R.string.downloads_clean_up_sub),
                        tint = colors.ds_tint,
                        enabled = downloads.any { it.isFailed || it.isOrphaned },
                        onClick = onCleanUp
                    ),
                    IosRow(
                        icon = "🗑",
                        title = stringResource(R.string.downloads_remove_all),
                        subtitle = stringResource(R.string.downloads_remove_all_sub),
                        tint = colors.ds_red,
                        enabled = downloads.isNotEmpty(),
                        onClick = onRemoveAll
                    ),
                    IosRow(
                        icon = "⚠️",
                        title = stringResource(R.string.downloads_delete_all),
                        subtitle = stringResource(R.string.downloads_delete_all_sub),
                        tint = colors.ds_red,
                        enabled = downloads.isNotEmpty(),
                        onClick = onDeleteAll
                    ),
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ── Downloads list
            SectionLabel(stringResource(R.string.downloads_title))
            if (downloads.isEmpty()) {
                EmptyState(stringResource(R.string.downloads_empty_title), stringResource(R.string.downloads_empty_message))
            } else {
                InsetGroupedCard(
                    items = downloads.map { item ->
                        IosRow(
                            icon = downloadEmoji(item),
                            title = item.title,
                            subtitle = item.subtitle,
                            tint = colors.ds_text_primary,
                            onClick = { onDownloadClick(item.id) }
                        )
                    }
                )
            }
        }
    }
}

// ────────────────────────────────────────────────────────
// Inset-grouped card (iOS grouped table)
// ────────────────────────────────────────────────────────

private data class IosRow(
    val icon: String,
    val title: String,
    val subtitle: String?,
    val tint: Color,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
private fun InsetGroupedCard(items: List<IosRow>) {
    val colors = LocalApexColors.current
    val dark = LocalApexDark.current
    val view = LocalView.current

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        itemsIndexed(items) { idx, row ->
            val isLast = idx == items.lastIndex
            val shape = when {
                items.size == 1 -> RoundedCornerShape(12.dp)
                idx == 0 -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                else -> RoundedCornerShape(0.dp)
            }

            val interaction = remember { MutableInteractionSource() }
            val isPressed by interaction.collectIsPressedAsState()
            val bgColor = when {
                !row.enabled -> if (dark) Color(0xFF2C2C2E).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.5f)
                isPressed -> if (dark) Color(0xFF3A3A3C) else Color(0xFFF2F2F7)
                else -> if (dark) Color(0xFF2C2C2E) else Color.White
            }

            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(bgColor)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = row.enabled
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            row.onClick()
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Icon
                    Text(
                        text = row.icon,
                        fontSize = 20.sp,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (row.enabled) row.tint else colors.ds_text_secondary.copy(alpha = 0.4f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (row.subtitle != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = row.subtitle,
                                fontSize = 13.sp,
                                color = colors.ds_text_secondary.copy(alpha = if (row.enabled) 1f else 0.4f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // iOS chevron
                    Text(
                        text = "›",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light,
                        color = colors.ds_text_secondary.copy(alpha = 0.3f)
                    )
                }

                // Hairline divider between rows (not after last)
                if (!isLast) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 54.dp)
                            .height(0.5.dp)
                            .background(if (dark) Color(0xFF38383A) else Color(0xFFE5E5EA))
                    )
                }
            }
        }
    }
}

// ────────────────────────────────────────────────────────
// Section label (iOS small uppercase header)
// ────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalApexColors.current
    Text(
        text = text.uppercase(),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.ds_text_secondary,
        modifier = Modifier.padding(start = 36.dp, bottom = 8.dp, top = 4.dp)
    )
}

// ────────────────────────────────────────────────────────
// Empty state
// ────────────────────────────────────────────────────────

@Composable
private fun EmptyState(title: String, subtitle: String) {
    val colors = LocalApexColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 50.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "📥", fontSize = 44.sp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.ds_text_primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = colors.ds_text_secondary
        )
    }
}

// ────────────────────────────────────────────────────────
// Helpers
// ────────────────────────────────────────────────────────

private fun downloadEmoji(item: DownloadItem): String {
    val mime = item.mimeType ?: ""
    return when {
        item.isFailed -> "❌"
        item.isOrphaned -> "⚠️"
        item.isInProgress -> "⬇️"
        mime.startsWith("video/") -> "🎬"
        mime.startsWith("audio/") -> "🎵"
        mime.startsWith("image/") -> "🖼️"
        mime == "application/vnd.android.package-archive" -> "📦"
        mime.startsWith("text/") || mime == "application/pdf" -> "📄"
        item.isSuccessful -> "✅"
        else -> "📁"
    }
}
