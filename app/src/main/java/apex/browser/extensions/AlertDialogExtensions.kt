package apex.browser.extensions

import android.app.Dialog
import android.content.DialogInterface
import apex.browser.R
import apex.browser.animation.PremiumAnimations
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Show single choice items.
 *
 * @param items A list of items and their user readable string description.
 * @param checkedItem The item that will be checked when the dialog is displayed.
 * @param onClick Called when an item is clicked. The item clicked is provided.
 */
fun <T> MaterialAlertDialogBuilder.withSingleChoiceItems(
    items: List<Pair<T, String>>,
    checkedItem: T,
    onClick: (dialog: DialogInterface, T) -> Unit
) {
    val checkedIndex = items.map(Pair<T, String>::first).indexOf(checkedItem)
    val titles = items.map(Pair<T, String>::second).toTypedArray()
    setSingleChoiceItems(titles, checkedIndex) { dialog, which ->
        onClick(dialog, items[which].first)
    }
}

/**
 * Apply styles patch before launching our dialog
 */
fun MaterialAlertDialogBuilder.launch(): Dialog {
    // Create our dialog
    val dialog = create()
    // Create our views
    dialog.create()
    // Patch our gap issue, see: https://github.com/material-components/material-components-android/issues/4981
    val contentPanel = dialog.findViewById<android.widget.FrameLayout>(androidx.appcompat.R.id.contentPanel)
    contentPanel?.minimumHeight = 0
    // Premium spring-like window animation (scale-up with overshoot on open,
    // quick scale-down on close).
    //
    // Do NOT rely on the platform to honour the accessibility setting here. Measured
    // on device (PHK110, 2026-10-18): setting Settings.Global.WINDOW_ANIMATION_SCALE to
    // 20 left this 260ms entrance unchanged, so window animations do not follow that
    // knob on this platform. Gate explicitly on the animator duration scale instead.
    //
    // When animations are off we set 0 rather than simply skipping the assignment:
    // skipping would fall back to whatever animation the Material dialog theme
    // supplies, which is not the "instant" the user asked for.
    dialog.window?.let { window ->
        // Ensure keyboard automatically shifts dialog up so input fields and action buttons are never obscured
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val attrs = window.attributes
        attrs.windowAnimations = if (PremiumAnimations.animationsEnabled(dialog.context)) {
            R.style.AnimationDialogPremium
        } else {
            0
        }
        // Re-assign the params so the window actually picks up the change.
        window.attributes = attrs
    }
    // Show our dialog
    dialog.show()
    //
    return dialog
}

/**
 * Execute the given [action] when the dialog is shown.
 * This is a convenience extension that wraps setOnShowListener with a cleaner API.
 * The listener is automatically removed after being called once.
 */
inline fun Dialog.doOnShow(crossinline action: (DialogInterface) -> Unit) {
    setOnShowListener { dialog ->
        // Deregister the listener after first execution
        setOnShowListener(null)
        // Execute
        action(dialog)
    }
}

