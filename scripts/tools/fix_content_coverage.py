import os

# 1. Update WebBrowserActivity.kt
wba_path = r'app/src/main/java/apex/browser/activity/WebBrowserActivity.kt'
with open(wba_path, 'r', encoding='utf-8') as f:
    wba = f.read()

old_inset = """    internal fun updateToolbarContentInset() {
        if (!::iTabViewContainerFront.isInitialized) return
        val toolbarHeight = if (isToolBarVisible()) iBinding.toolbarInclude.root.height else 0
        val atBottom = configPrefs.toolbarsBottom
        val top = if (atBottom) 0 else toolbarHeight
        // Floating/docked toolbar overlays web content, so bottom padding is 0.
        // Web content flows edge-to-edge behind the bottom bar and compact pill.
        val bottom = 0
        for (container in listOf(iTabViewContainerFront, iTabViewContainerBack)) {
            container.setPadding(0, top, 0, bottom)
        }
    }"""

new_inset = """    internal fun updateToolbarContentInset() {
        if (!::iTabViewContainerFront.isInitialized) return
        val composeHeight = iBinding.toolbarInclude.toolbarComposeView.height
        val toolbarHeight = if (isToolBarVisible()) {
            if (composeHeight > 0) composeHeight else iBinding.toolbarInclude.root.height
        } else 0
        val atBottom = configPrefs.toolbarsBottom
        val top = if (atBottom) 0 else toolbarHeight
        // Reserve space for the docked bottom toolbar so websites with bottom menus, navigation
        // or bottom content (YouTube, Google, etc.) are never covered or blocked.
        val bottom = if (atBottom && isToolBarVisible()) toolbarHeight else 0
        for (container in listOf(iTabViewContainerFront, iTabViewContainerBack)) {
            container.setPadding(0, top, 0, bottom)
        }
    }"""

assert old_inset in wba, "old_inset not found in WebBrowserActivity.kt"
wba = wba.replace(old_inset, new_inset)
with open(wba_path, 'w', encoding='utf-8') as f:
    f.write(wba)
print("Updated updateToolbarContentInset in WebBrowserActivity.kt")

# 2. Update ApexIosUiController.kt
ctrl_path = r'app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt'
with open(ctrl_path, 'r', encoding='utf-8') as f:
    ctrl = f.read()

old_setup = """        // Setup Bottom Toolbar
        toolbarComposeView.setContent {"""

new_setup = """        // Setup Bottom Toolbar
        toolbarComposeView.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                activity.updateToolbarContentInset()
            }
        }
        toolbarComposeView.setContent {"""

if old_setup in ctrl:
    ctrl = ctrl.replace(old_setup, new_setup)
    print("Added layout change listener in ApexIosUiController.kt")

old_compact_func = """    private fun updateToolbarForCompact(compact: Boolean) {
        // Keep docked toolbar firmly at bottom (translationY = 0); Compose BottomToolbar animates height smoothly
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()"""

new_compact_func = """    private fun updateToolbarForCompact(compact: Boolean) {
        // Keep docked toolbar firmly at bottom (translationY = 0); Compose BottomToolbar animates height smoothly
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
            ?.setDuration(220)
            ?.setInterpolator(android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f))
            ?.start()
        activity.updateToolbarContentInset()"""

if old_compact_func in ctrl:
    ctrl = ctrl.replace(old_compact_func, new_compact_func)
    print("Updated updateToolbarForCompact in ApexIosUiController.kt")

with open(ctrl_path, 'w', encoding='utf-8') as f:
    f.write(ctrl)
print("Finished updating ApexIosUiController.kt")
