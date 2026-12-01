import re

def main():
    # 1. Update WebBrowserActivity.kt to set bottom padding to toolbarHeight
    path_wba = "app/src/main/java/apex/browser/activity/WebBrowserActivity.kt"
    with open(path_wba, "r", encoding="utf-8") as f:
        wba = f.read()

    old_inset = """        // Floating bottom bar overlay: ZERO bottom padding so web content renders edge-to-edge
        // without leaving any blank/white/colored bar behind the floating toolbar.
        val bottom = 0"""

    new_inset = """        // Reserve space for the floating bottom toolbar so websites with bottom menus/navigation
        // or bottom content are never covered or blocked.
        val bottom = if (atBottom && isToolBarVisible()) toolbarHeight else 0"""

    if old_inset in wba:
        wba = wba.replace(old_inset, new_inset, 1)
        with open(path_wba, "w", encoding="utf-8", newline="\r\n") as f:
            f.write(wba)
        print("[OK] WebBrowserActivity.kt updated with bottom inset")
    else:
        print("[WARN] old_inset not found in WebBrowserActivity.kt")

    # 2. Update ApexIosUiController.kt to slide toolbar down on scroll down
    path_ctrl = "app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt"
    with open(path_ctrl, "r", encoding="utf-8") as f:
        ctrl = f.read()

    old_slide = """    private fun updateToolbarForCompact(compact: Boolean) {
        val composeView = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_compose_view)
        val toolbarLayout = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_layout)
        val progressView = activity.findViewById<android.view.View>(apex.browser.R.id.progress_view)
        val toolbarInclude = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)

        // Single loading bar is in Compose BottomToolbar: keep progressView GONE
        progressView?.visibility = android.view.View.GONE
        composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        composeView?.let {
            val lp = it.layoutParams
            lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.NO_GRAVITY
            it.layoutParams = lp
        }
    }"""

    new_slide = """    private fun updateToolbarForCompact(compact: Boolean) {
        val density = activity.resources.displayMetrics.density
        // When compact (scrolling down), slide the toolbar down out of the way so websites with bottom menus are never covered
        val slidePx = if (compact) (60f * density) else 0f
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(slidePx)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()

        val composeView = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_compose_view)
        val toolbarLayout = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_layout)
        val progressView = activity.findViewById<android.view.View>(apex.browser.R.id.progress_view)
        val toolbarInclude = activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)

        // Single loading bar is in Compose BottomToolbar: keep progressView GONE
        progressView?.visibility = android.view.View.GONE
        composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        composeView?.let {
            val lp = it.layoutParams
            lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.NO_GRAVITY
            it.layoutParams = lp
        }
    }"""

    if old_slide in ctrl:
        ctrl = ctrl.replace(old_slide, new_slide, 1)
        with open(path_ctrl, "w", encoding="utf-8", newline="\r\n") as f:
            f.write(ctrl)
        print("[OK] ApexIosUiController.kt updated with scroll slide animation")
    else:
        print("[WARN] old_slide not found in ApexIosUiController.kt")

if __name__ == "__main__":
    main()
