package apex.browser.ui.ios.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import apex.browser.R
import apex.browser.ui.TouchTarget
import apex.browser.ui.ios.tokens.ApexTokens
import apex.browser.ui.ios.tokens.LocalApexColors
import com.slapps.cupertino.CupertinoSwitch
import kotlin.math.roundToInt

/**
 * stringResource(R.string.customise_home_title) — the presentation counterpart to [ManageLibrarySheet].
 *
 * Manage edits *what* is on the home screen (groups and sites); this edits *how* it
 * looks: cards per row, labels, tile shape, which blocks are visible, the order the
 * groups appear in, and a reset that only restores these display settings.
 *
 * Every control applies immediately — there is no Apply button, matching the rest of
 * the iOS-idiom sheets in this app. Done just dismisses.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomiseHomeSheet(
    settings: HomeSettings,
    groups: List<SiteGroup>,
    onChange: (HomeSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val displayOrder = groupIdOrder(groups, settings.groupOrder)
    val groupsById = groups.associateBy { it.id }
    val orderedGroups = displayOrder.mapNotNull { groupsById[it] }

    // Live drag state: the row being dragged and how far it has travelled from its slot.
    // Rows are a fixed height, so the offset can be converted into whole row steps and
    // committed as it crosses each midpoint — no separate drop animation to keep in sync.
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { GROUP_ROW_HEIGHT.toPx() }

    // A drag survives the reorder it causes: the gesture lambda reads the *current* order
    // and settings through these, and each row is keyed by its group id so re-ordering the
    // list moves the composable instead of destroying it (which would cancel the drag the
    // moment it committed its first step).
    val currentOrder by rememberUpdatedState(displayOrder)
    val currentSettings by rememberUpdatedState(settings)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.ds_bg_app,
        tonalElevation = 0.dp,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = ApexTokens.Radius.sheet, topEnd = ApexTokens.Radius.sheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Handle grabber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 5.dp)
                        .clip(RoundedCornerShape(2.5.dp))
                        .background(colors.ds_separator)
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.customise_home_title),
                        style = ApexTokens.Typography.largeTitle.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.02).sp
                        ),
                        color = colors.ds_text_primary
                    )
                    Text(
                        text = stringResource(R.string.customise_home_subtitle),
                        style = ApexTokens.Typography.subhead,
                        color = colors.ds_text_secondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.ds_fill_control)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ds_tint
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                // ── Cards ──
                SectionTitle(stringResource(R.string.customise_section_cards))
                InsetGroup {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            text = stringResource(R.string.customise_cards_per_row),
                            fontSize = 15.sp,
                            color = colors.ds_text_primary
                        )
                        Spacer(modifier = Modifier.height(9.dp))
                        SegmentedControl(
                            options = listOf("Auto", "3", "4", "5"),
                            selectedIndex = COLUMN_LABELS.indexOf(settings.cardsPerRow).coerceAtLeast(0),
                            onSelect = { index ->
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onChange(settings.copy(cardsPerRow = COLUMN_LABELS[index]))
                            }
                        )
                    }
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.customise_show_site_names),
                        subtitle = stringResource(R.string.customise_show_site_names_sub),
                        checked = settings.showLabels,
                        onCheckedChange = { onChange(settings.copy(showLabels = it)) }
                    )
                    RowDivider()
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            text = stringResource(R.string.customise_tile_shape),
                            fontSize = 15.sp,
                            color = colors.ds_text_primary
                        )
                        Spacer(modifier = Modifier.height(9.dp))
                        SegmentedControl(
                            options = listOf(stringResource(R.string.customise_tile_squircle), stringResource(R.string.customise_tile_circle)),
                            selectedIndex = if (settings.tileShape == TileShape.CIRCLE) 1 else 0,
                            onSelect = { index ->
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onChange(
                                    settings.copy(
                                        tileShape = if (index == 1) TileShape.CIRCLE else TileShape.SQUIRCLE
                                    )
                                )
                            }
                        )
                    }
                }

                // ── Sections ──
                SectionTitle(stringResource(R.string.customise_section_sections))
                InsetGroup {
                    SwitchRow(
                        title = stringResource(R.string.customise_greeting),
                        subtitle = stringResource(R.string.customise_greeting_sub),
                        checked = settings.showHeader,
                        onCheckedChange = { onChange(settings.copy(showHeader = it)) }
                    )
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.customise_protection),
                        subtitle = stringResource(R.string.customise_protection_sub),
                        checked = settings.showProtection,
                        onCheckedChange = { onChange(settings.copy(showProtection = it)) }
                    )
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.home_community_packs),
                        subtitle = stringResource(R.string.customise_community_sub),
                        checked = settings.showPacks,
                        onCheckedChange = { onChange(settings.copy(showPacks = it)) }
                    )
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.customise_favorites),
                        subtitle = stringResource(R.string.customise_favorites_sub),
                        checked = settings.showFavorites,
                        onCheckedChange = { onChange(settings.copy(showFavorites = it)) }
                    )
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.customise_quick_access),
                        subtitle = stringResource(R.string.customise_quick_access_sub),
                        checked = settings.showQuickAccessTitle,
                        onCheckedChange = { onChange(settings.copy(showQuickAccessTitle = it)) }
                    )
                }
                Note(stringResource(R.string.customise_note_buttons))

                // ── Group order ──
                SectionTitle(stringResource(R.string.customise_section_group_order))
                InsetGroup {
                    orderedGroups.forEachIndexed { index, group ->
                      val isDragging = group.id == draggingId
                      key(group.id) {
                        GroupOrderRow(
                            index = index,
                            group = group,
                            isFirst = index == 0,
                            isLast = index == orderedGroups.lastIndex,
                            modifier = Modifier
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer { translationY = if (isDragging) dragOffsetPx else 0f },
                            onMoveUp = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onChange(settings.moveGroup(group.id, index - 1, displayOrder))
                            },
                            onMoveDown = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onChange(settings.moveGroup(group.id, index + 1, displayOrder))
                            },
                            dragHandleModifier = Modifier.pointerInput(group.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingId = group.id
                                        dragOffsetPx = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetPx += dragAmount.y
                                        val steps = (dragOffsetPx / rowHeightPx).roundToInt()
                                        if (steps != 0) {
                                            val order = currentOrder
                                            val from = order.indexOf(group.id)
                                            val to = (from + steps).coerceIn(0, order.lastIndex)
                                            if (from >= 0 && to != from) {
                                                onChange(currentSettings.moveGroup(group.id, to, order))
                                                dragOffsetPx -= (to - from) * rowHeightPx
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingId = null
                                        dragOffsetPx = 0f
                                    },
                                    onDragCancel = {
                                        draggingId = null
                                        dragOffsetPx = 0f
                                    }
                                )
                            }
                        )
                        if (index < orderedGroups.lastIndex) RowDivider()
                      }
                    }
                    if (orderedGroups.isEmpty()) {
                        Text(
                            text = stringResource(R.string.customise_no_groups),
                            fontSize = 13.sp,
                            color = colors.ds_text_secondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                }
                Note(stringResource(R.string.customise_note_drag))

                // ── Reset ──
                Spacer(modifier = Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(ApexTokens.Radius.r14))
                        .background(colors.ds_bg_surface)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            // Favourites are content, not layout — reset must not silently
                            // unpin everything the user starred.
                            onChange(HomeSettings(favorites = settings.favorites))
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.customise_reset_layout),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ds_red
                    )
                }
                Note(stringResource(R.string.customise_note_reset))
            }
        }
    }
}

private val GROUP_ROW_HEIGHT = 56.dp
private val COLUMN_LABELS = listOf(HomeSettings.AUTO_COLUMNS, 3, 4, 5)

@Composable
private fun SectionTitle(text: String) {
    val colors = LocalApexColors.current
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = colors.ds_text_secondary,
        modifier = Modifier.padding(start = 32.dp, end = 20.dp, top = 18.dp, bottom = 7.dp)
    )
}

@Composable
private fun InsetGroup(content: @Composable () -> Unit) {
    val colors = LocalApexColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(ApexTokens.Radius.r14))
            .background(colors.ds_bg_surface)
    ) {
        content()
    }
}

@Composable
private fun RowDivider() {
    val colors = LocalApexColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp)
            .height(0.5.dp)
            .background(colors.ds_separator)
    )
}

@Composable
private fun Note(text: String) {
    val colors = LocalApexColors.current
    Text(
        text = text,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = colors.ds_text_secondary,
        modifier = Modifier.padding(start = 32.dp, end = 20.dp, top = 8.dp)
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalApexColors.current
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                color = colors.ds_text_primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                color = colors.ds_text_secondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        CupertinoSwitch(
            checked = checked,
            onCheckedChange = { next ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onCheckedChange(next)
            }
        )
    }
}

/** iOS segmented control — same pattern as the Manage Library tabs. */
@Composable
private fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = LocalApexColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.ds_fill_control)
            .padding(2.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) colors.ds_bg_surface else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = colors.ds_text_primary
                )
            }
        }
    }
}

@Composable
private fun GroupOrderRow(
    index: Int,
    group: SiteGroup,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    dragHandleModifier: Modifier = Modifier
) {
    val colors = LocalApexColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(GROUP_ROW_HEIGHT)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(colors.ds_fill_control),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${index + 1}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ds_text_secondary
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(group.color.copy(alpha = 0.16f))
                .border(1.dp, group.color.copy(alpha = 0.34f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = group.emoji, fontSize = 14.sp)
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ds_text_primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(R.plurals.sites_count, group.sites.size, group.sites.size),
                fontSize = 11.sp,
                color = colors.ds_text_secondary
            )
        }

        // Arrows exist because a D-pad cannot drag — the handle is the touch affordance.
        ReorderButton(
            iconRes = R.drawable.ic_keyboard_arrow_down_rounded,
            description = stringResource(R.string.a11y_move_group_up, group.name),
            rotationDegrees = 180f,
            enabled = !isFirst,
            onClick = onMoveUp
        )
        ReorderButton(
            iconRes = R.drawable.ic_keyboard_arrow_down_rounded,
            description = stringResource(R.string.a11y_move_group_down, group.name),
            rotationDegrees = 0f,
            enabled = !isLast,
            onClick = onMoveDown
        )

        Box(
            modifier = dragHandleModifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_drag_indicator),
                contentDescription = stringResource(R.string.a11y_reorder_group, group.name),
                tint = colors.ds_text_secondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun ReorderButton(
    iconRes: Int,
    description: String,
    rotationDegrees: Float,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalApexColors.current
    TouchTarget(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            tint = if (enabled) colors.ds_text_secondary else colors.ds_separator,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = rotationDegrees }
        )
    }
}

