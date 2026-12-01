with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'r', encoding='utf-8') as f:
    c = f.read()

target = '''    fun openTabs() {
        dismissSearch()
        refreshTabsList()
        showTabSwitcherState.value = true
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.VISIBLE
    }

    fun dismissTabs() {
        showTabSwitcherState.value = false
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.GONE
    }'''

replacement = '''    fun openTabs() {
        dismissSearch()
        refreshTabsList()
        showTabSwitcherState.value = true
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.VISIBLE
        activity.findViewById<View>(R.id.toolbar_include)?.visibility = View.GONE
    }

    fun dismissTabs() {
        showTabSwitcherState.value = false
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.GONE
        activity.findViewById<View>(R.id.toolbar_include)?.visibility = View.VISIBLE
    }'''

if target in c:
    with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'w', encoding='utf-8') as f:
        f.write(c.replace(target, replacement, 1))
    print("ApexIosUiController.kt updated successfully!")
else:
    print("Target not found")
