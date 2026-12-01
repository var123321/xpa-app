package apex.browser.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A tappable region of at least [minSize] (48 x 48 dp by Material and WCAG 2.2 AA)
 * around a control that is drawn smaller.
 *
 * Compose's own expansion hook is unavailable here: the Compose BOM in this
 * project is 2024.10.01 (Foundation 1.7), so `minimumTouchTargetSize()` does not
 * exist yet. Until the BOM moves to 1.8 this is the layout-level equivalent - the
 * caller passes its clickable modifier in [modifier] and its small visual pill as
 * [content], and only the invisible hit area grows.
 *
 * The minimum is applied with `sizeIn`, so it yields to the parent's constraints:
 * inside a 40 dp row the target becomes 40 dp rather than overflowing the row.
 */
@Composable
fun TouchTarget(
    modifier: Modifier = Modifier,
    minSize: Dp = 48.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.sizeIn(minWidth = minSize, minHeight = minSize),
        contentAlignment = contentAlignment,
        content = content
    )
}
