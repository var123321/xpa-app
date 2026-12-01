# Patch ApexIosUiController.kt
with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'r', encoding='utf-8') as f:
    ctrl = f.read()

# Add import for TabSwitcherScreen and TabUiItem
if 'import apex.browser.ui.ios.tabs.TabSwitcherScreen' not in ctrl:
    ctrl = ctrl.replace(
        'import apex.browser.ui.ios.toolbar.BottomToolbar',
        'import apex.browser.ui.ios.tabs.TabSwitcherScreen\nimport apex.browser.ui.ios.tabs.TabUiItem\nimport androidx.compose.runtime.mutableStateListOf\nimport apex.browser.ui.ios.toolbar.BottomToolbar'
    )

# Add tabs state variables
old_state_vars = '''    // Search overlay & unified toolbar search state
    val showSearchOverlay = mutableStateOf(false)
    val currentPageInfoState = mutableStateOf<PageInfo?>(null)
    val isSearchModeState = mutableStateOf(false)
    val searchQueryState = mutableStateOf("")
    val selectedEngineState = mutableStateOf(DEFAULT_SEARCH_ENGINES[0])'''

new_state_vars = '''    // Search overlay & unified toolbar search state
    val showSearchOverlay = mutableStateOf(false)
    val currentPageInfoState = mutableStateOf<PageInfo?>(null)
    val isSearchModeState = mutableStateOf(false)
    val searchQueryState = mutableStateOf("")
    val selectedEngineState = mutableStateOf(DEFAULT_SEARCH_ENGINES[0])

    // Tabs switcher overlay state
    val showTabSwitcherState = mutableStateOf(false)
    val tabsListState = mutableStateListOf<TabUiItem>()'''

ctrl = ctrl.replace(old_state_vars, new_state_vars)

# Update setupViews signature
old_setup_sig = '''    fun setupViews(
        homeComposeView: ComposeView,
        toolbarComposeView: ComposeView,
        searchComposeView: ComposeView
    ) {'''

new_setup_sig = '''    fun setupViews(
        homeComposeView: ComposeView,
        toolbarComposeView: ComposeView,
        searchComposeView: ComposeView,
        tabsComposeView: ComposeView
    ) {'''

ctrl = ctrl.replace(old_setup_sig, new_setup_sig)

# Update onOpenTabs callback in setupViews
ctrl = ctrl.replace('onOpenTabs = { activity.onTabsButtonClicked() },', 'onOpenTabs = { openTabs() },')

# Add tabsComposeView.setContent at end of setupViews
old_search_block = '''                        onFillQuery = { newQuery -> searchQueryState.value = newQuery }
                    )
                }
            }
        }
    }'''

new_search_and_tabs_block = '''                        onFillQuery = { newQuery -> searchQueryState.value = newQuery }
                    )
                }
            }
        }

        // Setup iOS Tab Switcher Screen
        tabsComposeView.setContent {
            ApexTheme(darkTheme = isDarkThemeState.value) {
                if (showTabSwitcherState.value) {
                    TabSwitcherScreen(
                        hazeState = hazeState,
                        tabs = tabsListState,
                        isIncognito = activity.isIncognito(),
                        onSelectTab = { index ->
                            dismissTabs()
                            activity.tabsManager.tabChanged(index, false, false)
                        },
                        onCloseTab = { index ->
                            activity.tabsManager.deleteTab(index)
                            refreshTabsList()
                            if (activity.tabsManager.allTabs.isEmpty()) {
                                dismissTabs()
                                activity.newTabButtonClicked()
                            }
                        },
                        onNewTab = {
                            dismissTabs()
                            activity.newTabButtonClicked()
                        },
                        onToggleIncognito = {
                            dismissTabs()
                            activity.executeAction(R.id.action_incognito)
                        },
                        onCloseAllTabs = {
                            activity.tabsManager.closeAllTabs()
                            refreshTabsList()
                            dismissTabs()
                            activity.newTabButtonClicked()
                        },
                        onDismiss = {
                            dismissTabs()
                        }
                    )
                }
            }
        }
    }'''

ctrl = ctrl.replace(old_search_block, new_search_and_tabs_block)

# Add refreshTabsList, openTabs, dismissTabs
old_open_search = '    fun openSearch() {'
new_tabs_helpers = '''    fun refreshTabsList() {
        tabsListState.clear()
        val current = activity.tabsManager.currentTab
        activity.tabsManager.allTabs.forEachIndexed { index, tab ->
            val url = tab.url ?: ""
            val domain = if (url.isNotEmpty() && !url.isSpecialUrl()) SearchLogic.hostOf(url) else ""
            val title = tab.title.ifEmpty { if (domain.isNotEmpty()) domain else "Start Page" }
            tabsListState.add(
                TabUiItem(
                    id = tab.id,
                    index = index,
                    title = title,
                    url = url,
                    domain = domain,
                    isCurrent = tab == current,
                    favicon = tab.favicon
                )
            )
        }
        tabCountState.intValue = tabsListState.size
    }

    fun openTabs() {
        dismissSearch()
        refreshTabsList()
        showTabSwitcherState.value = true
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.VISIBLE
    }

    fun dismissTabs() {
        showTabSwitcherState.value = false
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.GONE
    }

    fun openSearch() {'''

ctrl = ctrl.replace(old_open_search, new_tabs_helpers)

# Update handleBackPressed
old_back = '''    fun handleBackPressed(): Boolean {
        if (isSearchModeState.value || showSearchOverlay.value) {
            dismissSearch()
            return true
        }
        return false
    }'''

new_back = '''    fun handleBackPressed(): Boolean {
        if (showTabSwitcherState.value) {
            dismissTabs()
            return true
        }
        if (isSearchModeState.value || showSearchOverlay.value) {
            dismissSearch()
            return true
        }
        return false
    }'''

ctrl = ctrl.replace(old_back, new_back)

# Update onTabChanged to also refreshTabsList
old_on_tab_changed = '''        dismissSearch()
    }'''
new_on_tab_changed = '''        dismissSearch()
        refreshTabsList()
    }'''
ctrl = ctrl.replace(old_on_tab_changed, new_on_tab_changed)

with open('app/src/main/java/apex/browser/ui/ios/ApexIosUiController.kt', 'w', encoding='utf-8') as f:
    f.write(ctrl)

print("ApexIosUiController.kt updated successfully!")

# Patch WebBrowserActivity.kt
with open('app/src/main/java/apex/browser/activity/WebBrowserActivity.kt', 'r', encoding='utf-8') as f:
    wba = f.read()

# Update controller.setupViews call
old_setup_call = '''        controller.setupViews(
            iBinding.homeComposeView,
            iBinding.toolbarInclude.toolbarComposeView,
            iBinding.searchComposeView
        )'''

new_setup_call = '''        controller.setupViews(
            iBinding.homeComposeView,
            iBinding.toolbarInclude.toolbarComposeView,
            iBinding.searchComposeView,
            iBinding.tabsComposeView
        )'''

wba = wba.replace(old_setup_call, new_setup_call)

# Update onTabsButtonClicked
old_tabs_button = '''    fun onTabsButtonClicked() {
        if (configPrefs.tabBarInDrawer) openTabs() else { showMenuWebPage() }
    }'''

new_tabs_button = '''    fun onTabsButtonClicked() {
        if (apexIosUiController != null) {
            apexIosUiController?.openTabs()
            return
        }
        if (configPrefs.tabBarInDrawer) openTabs() else { showMenuWebPage() }
    }'''

wba = wba.replace(old_tabs_button, new_tabs_button)

with open('app/src/main/java/apex/browser/activity/WebBrowserActivity.kt', 'w', encoding='utf-8') as f:
    f.write(wba)

print("WebBrowserActivity.kt updated successfully!")
