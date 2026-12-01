import sys

def main():
    # 1. Update toolbar.xml
    path_xml = "app/src/main/res/layout/toolbar.xml"
    with open(path_xml, "r", encoding="utf-8") as f:
        xml_content = f.read()

    old_xml = '<apex.browser.view.PremiumProgressBar\r\n            android:id="@+id/progress_view"'
    new_xml = '<apex.browser.view.PremiumProgressBar\r\n            android:id="@+id/progress_view"\r\n            android:visibility="gone"'
    if old_xml in xml_content:
        xml_content = xml_content.replace(old_xml, new_xml, 1)
        with open(path_xml, "w", encoding="utf-8") as f:
            f.write(xml_content)
        print("[OK] Hidden progress_view in toolbar.xml")
    else:
        print("[WARN] progress_view target not found in toolbar.xml")

    # 2. Update ApexIosUiController.kt
    path_ctrl = "app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt"
    with open(path_ctrl, "r", encoding="utf-8") as f:
        ctrl_content = f.read()

    # In updateToolbarForCompact:
    # Keep progressView GONE in both branches, don't shrink composeView width
    target_ctrl = '''        if (compact) {
            // Hide the progress bar - it doesn't belong on the ghost pill
            progressView?.visibility = android.view.View.INVISIBLE
            // Strip backgrounds at every view layer
            composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            // Shrink composeView to wrap its content only
            composeView?.let {
                val lp = it.layoutParams
                lp.width = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.CENTER_HORIZONTAL
                it.layoutParams = lp
            }
        } else {
            progressView?.visibility = android.view.View.VISIBLE
            composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            composeView?.let {
                val lp = it.layoutParams
                lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
                (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.NO_GRAVITY
                it.layoutParams = lp
            }
        }'''

    replacement_ctrl = '''        // Single loading bar is in Compose BottomToolbar: keep progressView GONE
        progressView?.visibility = android.view.View.GONE
        composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        toolbarInclude?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        composeView?.let {
            val lp = it.layoutParams
            lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            (lp as? android.widget.LinearLayout.LayoutParams)?.gravity = android.view.Gravity.NO_GRAVITY
            it.layoutParams = lp
        }'''

    # Normalize line endings for replacement
    target_crlf = target_ctrl.replace('\r\n', '\n').replace('\n', '\r\n')
    replacement_crlf = replacement_ctrl.replace('\r\n', '\n').replace('\n', '\r\n')

    if target_crlf in ctrl_content:
        ctrl_content = ctrl_content.replace(target_crlf, replacement_crlf, 1)
        with open(path_ctrl, "w", encoding="utf-8") as f:
            f.write(ctrl_content)
        print("[OK] Updated ApexIosUiController.kt")
    else:
        print("[WARN] target_crlf not found in ApexIosUiController.kt")

if __name__ == "__main__":
    main()
