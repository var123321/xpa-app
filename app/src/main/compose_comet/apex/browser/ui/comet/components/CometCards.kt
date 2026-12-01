package apex.browser.ui.comet.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import apex.browser.ui.comet.animation.CometPhysics
import apex.browser.ui.comet.animation.cometPressScale
import apex.browser.ui.comet.model.AdblockShieldState
import apex.browser.ui.comet.model.HistorySuggestionItem
import apex.browser.ui.comet.model.QuickAccessCollection
import apex.browser.ui.comet.model.QuickAccessSite
import apex.browser.ui.comet.model.SearchEngineItem
import apex.browser.ui.comet.theme.CometTheme
import io.github.alexzhirkevich.cupertino.adaptive.AdaptiveSwitch
import io.github.alexzhirkevich.cupertino.adaptive.ExperimentalAdaptiveApi

/**
 * High-Performance Adblocker Protection Shield Card.
 *
 * Displays live privacy metrics (ads blocked, trackers intercepted, estimated bandwidth saved).
 * Integrates native [AdaptiveSwitch] for frictionless shield state toggling.
 *
 * Performance characteristics:
 * - Ultra-thin 1dp border at 5% alpha avoids costly render script drop-shadows.
 * - Flat translucent surface avoids GPU off-screen rasterization pass.
 */
@OptIn(ExperimentalAdaptiveApi::class)
@Composable
fun AdblockMetricsCard(
    state: AdblockShieldState,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = CometTheme.metrics
    val typography = CometTheme.typography

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.cardCornerRadius))
            .background(Color(0x12FFFFFF)) // Flat translucent card surface
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.05f),
                shape = RoundedCornerShape(metrics.cardCornerRadius)
            )
            .padding(metrics.layoutMargin)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(metrics.itemGap)
        ) {
            // Header Row: Shield status and Native Adaptive Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(metrics.cellPadding)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.isEnabled) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.25f)
                            )
                    )
                    Text(
                        text = if (state.isEnabled) "Shield Active" else "Shield Paused",
                        style = typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    )
                }

                // Native iOS / Cupertino Adaptive Switch Hook
                AdaptiveSwitch(
                    checked = state.isEnabled,
                    onCheckedChange = onToggle
                )
            }

            Text(
                text = "Autonomous tracker interception & content filtration",
                style = typography.bodySmall.copy(color = Color.White.copy(alpha = 0.55f))
            )

            Spacer(modifier = Modifier.height(metrics.cellPadding))

            // Metrics Grid: Ads Blocked, Trackers Blocked, Data Saved
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricColumn(
                    value = state.adsBlockedCount.toString(),
                    label = "Ads Blocked",
                    accent = Color(0xFF00E5FF)
                )
                MetricColumn(
                    value = state.trackersBlockedCount.toString(),
                    label = "Trackers",
                    accent = Color(0xFF99FFCC)
                )
                MetricColumn(
                    value = state.bytesSavedFormatted,
                    label = "Data Saved",
                    accent = Color(0xFFFF0080)
                )
            }
        }
    }
}

@Composable
private fun MetricColumn(
    value: String,
    label: String,
    accent: Color
) {
    val typography = CometTheme.typography
    Column {
        Text(
            text = value,
            style = typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.85f)
            )
        )
        Text(
            text = label,
            style = typography.labelSmall.copy(
                color = Color.White.copy(alpha = 0.55f)
            )
        )
    }
}

/**
 * Search Provider Picker:
 * Minimalist horizontal scroll strip with 8dp intervals and native iOS spring indicators.
 */
@Composable
fun SearchEngineSelector(
    engines: List<SearchEngineItem>,
    selectedEngineId: String,
    onSelectEngine: (SearchEngineItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = CometTheme.metrics
    val typography = CometTheme.typography

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(metrics.itemGap),
        contentPadding = PaddingValues(horizontal = metrics.layoutMargin)
    ) {
        items(engines, key = { it.id }) { engine ->
            val isSelected = engine.id == selectedEngineId

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(metrics.pillCornerRadius))
                    .background(
                        if (isSelected) Color(0x3300E5FF) else Color(0x0FFFFFFF)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected) Color(0x8000E5FF) else Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(metrics.pillCornerRadius)
                    )
                    .cometPressScale(
                        targetScale = CometPhysics.ButtonPressedScaleFactor,
                        onClick = { onSelectEngine(engine) }
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = engine.name,
                    style = typography.bodySmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.85f)
                    )
                )
            }
        }
    }
}

/**
 * Unified Collection Grids (Quick Access Redesign):
 *
 * Merges legacy disjointed top icon wrappers and dark lower text tags into unified,
 * single-layered rounded cards with 14dp corners and strict 8dp spacing discipline.
 * Removes costly drop-shadows entirely, utilizing 1dp hairline borders for clean depth.
 */
@Composable
fun UnifiedQuickAccessSection(
    collections: List<QuickAccessCollection>,
    activeCollectionId: String,
    onSelectCollection: (String) -> Unit,
    onSiteClick: (QuickAccessSite) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = CometTheme.metrics
    val typography = CometTheme.typography
    val activeCollection = collections.find { it.id == activeCollectionId } ?: collections.firstOrNull()

    Column(modifier = modifier.fillMaxWidth()) {
        // Collection Category Tabs (Movies, Anime, Books, TV Shows)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(metrics.itemGap),
            contentPadding = PaddingValues(horizontal = metrics.layoutMargin)
        ) {
            items(collections, key = { it.id }) { col ->
                val isSelected = col.id == activeCollectionId

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(metrics.buttonCornerRadius))
                        .background(
                            if (isSelected) Color(0x26FFFFFF) else Color(0x0DFFFFFF)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(metrics.buttonCornerRadius)
                        )
                        .cometPressScale(onClick = { onSelectCollection(col.id) })
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(text = col.iconEmoji, fontSize = 14.sp)
                    Text(
                        text = col.name,
                        style = typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = Color.White.copy(alpha = if (isSelected) 0.85f else 0.55f)
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(metrics.layoutMargin))

        // Unified Single-Layered Shortcut Cards Grid
        if (activeCollection != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.layoutMargin),
                verticalArrangement = Arrangement.spacedBy(metrics.itemGap)
            ) {
                // Chunk into pairs of 2 for strict 8dp dual-column layout
                activeCollection.sites.chunked(2).forEach { rowSites ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(metrics.itemGap)
                    ) {
                        rowSites.forEach { site ->
                            UnifiedSiteCard(
                                site = site,
                                onClick = { onSiteClick(site) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Balance odd number row
                        if (rowSites.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Unified Single-Layered Shortcut Card.
 * Adheres strictly to the 8dp grid, 14dp radius, and 1dp crisp hairline border.
 */
@Composable
fun UnifiedSiteCard(
    site: QuickAccessSite,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = CometTheme.metrics
    val typography = CometTheme.typography

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(metrics.cardCornerRadius))
            .background(Color(0x14FFFFFF)) // Single coherent background layer
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.05f),
                shape = RoundedCornerShape(metrics.cardCornerRadius)
            )
            .cometPressScale(
                targetScale = CometPhysics.PressedScaleFactor,
                onClick = onClick
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Clean monospaced site badge
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x26FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = site.badgeLetter,
                style = typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = site.title,
                style = typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.85f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = site.url.removePrefix("https://").removePrefix("www.").substringBefore('/'),
                style = typography.labelSmall.copy(color = Color.White.copy(alpha = 0.55f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Historical Indexing & Search Suggestion Row.
 */
@Composable
fun HistorySuggestionRow(
    item: HistorySuggestionItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = CometTheme.metrics
    val typography = CometTheme.typography

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .cometPressScale(onClick = onClick)
            .padding(horizontal = metrics.layoutMargin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (item.isBookmark) "★" else "⏱",
                fontSize = 14.sp,
                color = if (item.isBookmark) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.35f)
            )
            Column {
                Text(
                    text = item.title,
                    style = typography.bodyMedium.copy(
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.85f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.url,
                    style = typography.bodySmall.copy(
                        color = Color.White.copy(alpha = 0.55f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.timestampFormatted.isNotEmpty()) {
            Text(
                text = item.timestampFormatted,
                style = typography.labelSmall.copy(color = Color.White.copy(alpha = 0.35f))
            )
        }
    }
}
