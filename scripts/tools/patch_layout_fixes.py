import re

# 1. Update activity_main.xml
with open('app/src/main/res/layout/activity_main.xml', 'r', encoding='utf-8') as f:
    main_xml = f.read()

# Swap toolbar_include and search_compose_view so search_compose_view is behind toolbar_include
search_view_pattern = r'(<include\s+android:id="@\+id/toolbar_include"[\s\S]*?android:layout_gravity="bottom"\s*/>)([\s\S]*?)(<androidx\.compose\.ui\.platform\.ComposeView\s+android:id="@\+id/search_compose_view"[\s\S]*?android:visibility="gone"\s*/>)'
def swap_views(m):
    toolbar_inc = m.group(1)
    middle = m.group(2)
    search_view = m.group(3)
    return search_view + "\n\n        " + toolbar_inc + middle

main_xml_new = re.sub(search_view_pattern, swap_views, main_xml)
if main_xml_new != main_xml:
    with open('app/src/main/res/layout/activity_main.xml', 'w', encoding='utf-8') as f:
        f.write(main_xml_new)
    print("activity_main.xml successfully reordered!")
else:
    print("activity_main.xml pattern not matched")

# 2. Update toolbar.xml: set legacy toolbar height="0dp" and visibility="gone"
with open('app/src/main/res/layout/toolbar.xml', 'r', encoding='utf-8') as f:
    tb_xml = f.read()

tb_pattern = r'(<apex\.browser\.view\.LinearLayout\s+android:id="@\+id/toolbar"\s+android:layout_width="match_parent"\s+)android:layout_height="wrap_content"'
tb_xml_new = re.sub(tb_pattern, r'\1android:layout_height="0dp"\n            android:visibility="gone"', tb_xml)
if tb_xml_new != tb_xml:
    with open('app/src/main/res/layout/toolbar.xml', 'w', encoding='utf-8') as f:
        f.write(tb_xml_new)
    print("toolbar.xml successfully patched!")
else:
    print("toolbar.xml pattern not matched")

# 3. Update WebBrowserActivity.kt:
# - PiP exit: keep toolbar.isVisible = false
# - updateToolbarContentInset: set container.setPadding(0, 0, 0, 0)
# - moving toolbar to bottom: set gravity = Gravity.BOTTOM
with open('app/src/main/java/apex/browser/activity/WebBrowserActivity.kt', 'r', encoding='utf-8') as f:
    wba = f.read()

# Fix PiP exit
wba = wba.replace('iBinding.toolbarInclude.toolbar.isVisible = true', 'iBinding.toolbarInclude.toolbar.isVisible = false')

# Fix updateToolbarContentInset
inset_target = '''        for (container in listOf(iTabViewContainerFront, iTabViewContainerBack)) {
            container.setPadding(
                container.paddingLeft,
                if (atBottom) container.paddingTop else toolbarHeight,
                container.paddingRight,
                if (atBottom) toolbarHeight else container.paddingBottom
            )
        }'''
inset_replacement = '''        for (container in listOf(iTabViewContainerFront, iTabViewContainerBack)) {
            container.setPadding(0, 0, 0, 0)
        }'''
wba = wba.replace(inset_target, inset_replacement)

# Fix moving toolbar to bottom layoutParams gravity
tb_move_target = 'root.removeFromParent()?.addView(root)'
tb_move_replacement = '''root.removeFromParent()?.addView(root)
                (root.layoutParams as? androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams)?.apply {
                    gravity = android.view.Gravity.BOTTOM
                }'''
wba = wba.replace(tb_move_target, tb_move_replacement)

with open('app/src/main/java/apex/browser/activity/WebBrowserActivity.kt', 'w', encoding='utf-8') as f:
    f.write(wba)
print("WebBrowserActivity.kt successfully patched!")
