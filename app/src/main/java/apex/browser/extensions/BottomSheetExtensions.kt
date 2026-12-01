package apex.browser.extensions

import android.view.View
import com.google.android.material.bottomsheet.BottomSheetBehavior

/**
 * Drag-release physics shared by every bottom sheet in the app: the tab and bookmark
 * drawers, the settings panel, the long-press link menu and the browser chooser.
 *
 * Material exposes **no interpolator hook** for the settle animation — it is driven by a
 * private `ValueAnimator` field, so the curve itself cannot be replaced without
 * reflection into library internals. These are the physics knobs that *are* public,
 * applied in one place so the sheets stay consistent instead of each drifting to its own
 * defaults.
 *
 * `significantVelocityThreshold` is the velocity a swipe must reach to count as a fling
 * and carry the sheet to its target state (library default: 500 px/s). Raised here
 * because these drawers are opened deliberately and cover the whole page, so a slow
 * downward drag that merely brushes past should spring back instead of dismissing the
 * drawer and dropping the user back on the page. A deliberate flick still dismisses.
 *
 * `hideFriction` is deliberately left at its default. For the tab and bookmark drawers
 * `skipCollapsed` is true, and `shouldHide()` returns early on exactly that, so the
 * friction value never participates in the dismiss decision there — changing it would
 * have no effect on the sheets that matter most.
 */
fun <V : View> BottomSheetBehavior<V>.applyPremiumSheetPhysics(): BottomSheetBehavior<V> {
    significantVelocityThreshold = 700
    return this
}
