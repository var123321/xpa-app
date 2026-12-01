package apex.browser.ui.ios

import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.ComposeView
import apex.browser.AppTheme
import apex.browser.R
import apex.browser.activity.IncognitoActivity
import apex.browser.activity.WebBrowserActivity
import apex.browser.ui.ios.gesture.EdgeSwipeOverlay
import apex.browser.ui.ios.home.HomeScreen
import apex.browser.ui.ios.search.DEFAULT_SEARCH_ENGINES
import apex.browser.ui.ios.search.PageInfo
import apex.browser.ui.ios.search.SearchEngineItem
import apex.browser.ui.ios.search.SearchLogic
import apex.browser.ui.ios.search.SearchScreen
import apex.browser.ui.ios.sheets.BookmarksHistorySheet
import apex.browser.ui.ios.sheets.DownloadsSheet
import apex.browser.ui.ios.sheets.SheetTab
import apex.browser.ui.ios.tokens.ApexTheme
import apex.browser.ui.ios.tabs.TabSwitcherScreen
import apex.browser.ui.ios.tabs.TabUiItem
import androidx.compose.runtime.mutableStateListOf
import apex.browser.database.Bookmark
import apex.browser.database.HistoryEntry
import apex.browser.ui.ios.toolbar.BottomToolbar
import apex.browser.ui.ios.toolbar.UrlActionsSheet
import apex.browser.utils.isSpecialUrl
import apex.browser.search.engine.BaseSearchEngine
import apex.browser.search.engine.BraveSearch
import apex.browser.search.engine.DuckSearch
import apex.browser.search.engine.GoogleSearch
import apex.browser.search.engine.BingSearch
import apex.browser.search.engine.PerplexitySearch
import apex.browser.search.engine.EcosiaSearch
import dev.chrisbanes.haze.HazeState
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.schedulers.Schedulers
import kotlin.math.abs

/** How far one uninterrupted scroll must travel to collapse or re-expand the pill. */
private const val COMPACT_SCROLL_DP = 7f

/** A single larger delta is a restored/programmatic jump, not a finger: re-anchor, don't react. */
private const val PROGRAMMATIC_JUMP_DP = 280f

/** Within this distance of the top there is no page left to hand the space back to. */
private const val TOP_OF_PAGE_DP = 6f

class ApexIosUiController(private val activity: WebBrowserActivity) {

    private val hazeState = HazeState()

    // Reactive State
    val tabCountState = mutableIntStateOf(1)
    val currentUrlState = mutableStateOf("")
    val displayDomainState = mutableStateOf("")
    val isHomePageState = mutableStateOf(true)
    val isCompactState = mutableStateOf(false)
    val isDarkThemeState = mutableStateOf(false)

    // Search overlay & unified toolbar search state
    val showSearchOverlay = mutableStateOf(false)
    val currentPageInfoState = mutableStateOf<PageInfo?>(null)
    val isSearchModeState = mutableStateOf(false)
    val searchQueryState = mutableStateOf("")
    val selectedEngineState = mutableStateOf(DEFAULT_SEARCH_ENGINES[0])
    val recentSearchesListState = mutableStateListOf<String>()
    val visitedSitesListState = mutableStateListOf<HistoryEntry>()
    val searchSuggestionsListState = mutableStateListOf<String>()
    /** D-pad selection over [searchSuggestionsListState]; -1 means "the typed text". */
    val searchSelectionIndexState = mutableStateOf(-1)
    private var suggestionsDisposable: io.reactivex.disposables.Disposable? = null

    // Tabs switcher overlay state
    val showTabSwitcherState = mutableStateOf(false)
    val tabsListState = mutableStateListOf<TabUiItem>()

    // Bookmarks / History sheet state
    val showBookmarksSheetState = mutableStateOf(false)
    val bookmarksSheetInitialTab = mutableStateOf(SheetTab.BOOKMARKS)
    val bookmarksListState = mutableStateListOf<Bookmark.Entry>()
    val historyListState = mutableStateListOf<HistoryEntry>()

    // Downloads sheet state
    val showDownloadsSheetState = mutableStateOf(false)

    // Page loading progress
    val pageProgressState = mutableFloatStateOf(0f)
    val isPageLoadingState = mutableStateOf(false)

    // Text zoom level (percentage)
    val textZoomState = mutableIntStateOf(100)

    // Force dark mode for current page
    val isForceDarkState = mutableStateOf(false)

    // Long-press URL pill quick-action sheet
    val showUrlActionsSheetState = mutableStateOf(false)

    // Media "save" affordance state (drives the toolbar download button)
    val downloadActiveState = mutableStateOf(false)
    val downloadProgressState = mutableStateOf(0f)
    val downloadFileNameState = mutableStateOf("")

    // Requests blocked on the current page — feeds the shield badge. Read from the tab's
    // WebPageClient after the page settles; defaults to 0 so the badge stays hidden until
    // there is something real to report.
    val blockedCountState = mutableIntStateOf(0)

    // First-run coach-mark tour. The view is GONE until the tour runs so a full-screen
    // ComposeView never sits over the page swallowing touches.
    val showQuickTourState = mutableStateOf(false)
    private var quickTourView: ComposeView? = null
    /** Called when the tour ends, however it ends — the activity records that it is done. */
    var onQuickTourFinished: (() -> Unit)? = null

    // System bar insets (dp) propagated from the activity's manual inset handling.
    // Root insets are consumed there, so Compose's WindowInsets APIs may not receive them.
    val statusBarTopPaddingDp = mutableFloatStateOf(0f)
    val navigationBarBottomPaddingDp = mutableFloatStateOf(0f)

    private fun isAppInDarkMode(): Boolean {
        val theme = activity.userPreferences.useTheme
        return when (theme) {
            AppTheme.DARK, AppTheme.BLACK -> true
            AppTheme.LIGHT, AppTheme.WHITE -> false
            AppTheme.DEFAULT -> {
                val nightMask = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (nightMask != Configuration.UI_MODE_NIGHT_UNDEFINED) {
                    nightMask == Configuration.UI_MODE_NIGHT_YES
                } else {
                    AppTheme.fromZineTheme(activity.userPreferences.homepageZineTheme) == AppTheme.DARK
                }
            }
        }
    }

    fun setupViews(
        homeComposeView: ComposeView,
        toolbarComposeView: ComposeView,
        searchComposeView: ComposeView,
        tabsComposeView: ComposeView,
        quickTourComposeView: ComposeView
    ) {
        isDarkThemeState.value = isAppInDarkMode()

        quickTourView = quickTourComposeView
        quickTourComposeView.setContent {
            ApexTheme(darkTheme = isDarkThemeState.value) {
                if (showQuickTourState.value) {
                    apex.browser.ui.ios.tour.QuickTourOverlay { endQuickTour() }
                }
            }
        }

        // Setup Bottom Toolbar
        toolbarComposeView.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                activity.updateToolbarContentInset()
            }
        }
        toolbarComposeView.setContent {
            ApexTheme(darkTheme = isDarkThemeState.value) {
                if (!showTabSwitcherState.value) {
                    BottomToolbar(
                    hazeState = hazeState,
                    tabCount = tabCountState.intValue,
                    currentUrl = currentUrlState.value,
                    displayDomain = displayDomainState.value,
                    isHomePage = isHomePageState.value,
                    isIncognito = activity.isIncognito(),
                    isCompact = isCompactState.value,
                    blockedCountOnPage = blockedCountState.intValue,
                    protectionEnabled = activity.userPreferences.adBlockEnabled,
                    pageProgress = pageProgressState.floatValue,
                    isPageLoading = isPageLoadingState.value,
                    textZoom = textZoomState.intValue,
                    onZoomIn = { zoomIn() },
                    onZoomOut = { zoomOut() },
                    onResetZoom = { resetZoom() },
                    onCopyLink = { copyCurrentUrl() },
                    isForceDark = isForceDarkState.value,
                    onForceDarkToggle = { forceDarkMode() },
                    onUrlLongPress = { showUrlActionsSheetState.value = true },
                    isSearchMode = isSearchModeState.value,
                    searchQuery = searchQueryState.value,
                    selectedEngine = selectedEngineState.value,
                    onSelectEngine = { selectEngine(it) },
                    onSearchQueryChange = { onSearchQueryChange(it) },
                    onSearchSubmit = { submitSearch(it) },
                    onCancelSearch = { dismissSearch() },
                    onExpandToolbar = { setCompact(false) },
                    onOpenTabs = { openTabs() },
                    onOpenSearch = { openSearch() },
                    onReload = { activity.executeAction(R.id.action_reload) },
                    onDownload = { activity.startDetectedMediaDownload() },
                    downloadActive = downloadActiveState.value,
                    downloadProgress = downloadProgressState.value,
                    downloadFileName = downloadFileNameState.value,
                    onBack = { activity.executeAction(R.id.action_back) },
                    onForward = { activity.executeAction(R.id.action_forward) },
                    onHome = { activity.executeAction(R.id.action_show_homepage) },
                    onShare = { activity.executeAction(R.id.action_share) },
                    onNewTab = { activity.executeAction(R.id.action_new_tab) },
                    onBookmarks = { openBookmarksSheet(SheetTab.BOOKMARKS) },
                    onHistory = { openBookmarksSheet(SheetTab.HISTORY) },
                    onDownloads = { activity.executeAction(R.id.action_downloads) },
                    onSettings = { activity.executeAction(R.id.action_settings) },
                    onToggleDesktop = { activity.executeAction(R.id.action_toggle_desktop_mode) },
                    onFindInPage = { activity.executeAction(R.id.action_find) },
                    onPreviousTab = {
                        activity.easyTabSwitcherStart()
                        activity.easyTabSwitcherBack()
                    },
                    onNextTab = {
                        activity.easyTabSwitcherStart()
                        activity.easyTabSwitcherForward()
                    }
                )
                }

                // iOS Bookmarks & History Sheet
                if (showBookmarksSheetState.value) {
                    BookmarksHistorySheet(
                        initialTab = bookmarksSheetInitialTab.value,
                        bookmarks = bookmarksListState,
                        history = historyListState,
                        onNavigate = { url -> activity.searchTheWeb(url) },
                        onDismiss = { showBookmarksSheetState.value = false }
                    )
                }

                // URL long-press quick actions sheet
                if (showUrlActionsSheetState.value) {
                    UrlActionsSheet(
                        url = currentUrlState.value,
                        onCopy = { copyCurrentUrl(); showUrlActionsSheetState.value = false },
                        onShare = { activity.executeAction(apex.browser.R.id.action_share); showUrlActionsSheetState.value = false },
                        onNewTab = { activity.executeAction(apex.browser.R.id.action_new_tab); activity.searchTheWeb(currentUrlState.value); showUrlActionsSheetState.value = false },
                        onBookmark = { activity.executeAction(apex.browser.R.id.action_add_bookmark); showUrlActionsSheetState.value = false },
                        onDismiss = { showUrlActionsSheetState.value = false }
                    )
                }

                // iOS Downloads Sheet
                if (showDownloadsSheetState.value) {
                    DownloadsSheet(
                        onOpenFolder = { activity.openDownloadsFolder() },
                        onCleanUp = { activity.cleanUpDownloads() },
                        onRemoveAll = { activity.removeAllDownloads() },
                        onDeleteAll = { activity.deleteAllDownloads() },
                        onDownloadClick = { id -> activity.showDownloadOptions(id) },
                        onDismiss = { showDownloadsSheetState.value = false }
                    )
                }
            }
        }

        // Setup Home Screen
        homeComposeView.setContent {
            ApexTheme(darkTheme = isDarkThemeState.value) {
                EdgeSwipeOverlay(
                    enabled = true,
                    canBack = activity.tabsManager.currentTab?.canGoBack() == true,
                    canFwd = activity.tabsManager.currentTab?.canGoForward() == true,
                    hazeState = hazeState,
                    onBack = { activity.executeAction(R.id.action_back) },
                    onFwd = { activity.executeAction(R.id.action_forward) }
                ) {
                    HomeScreen(
                        hazeState = hazeState,
                        onNavigate = { url ->
                            activity.searchTheWeb(url)
                        },
                        onOpenSearch = {
                            openSearch()
                        },
                        onToggleTheme = {
                            toggleTheme()
                        },
                        onScrollCompact = { compact -> setCompact(compact) }
                    )
                }
            }
        }

        // Setup Search Screen (Suggestions & History Overlay)
        searchComposeView.setContent {
            ApexTheme(darkTheme = isDarkThemeState.value) {
                if (showSearchOverlay.value) {
                    SearchScreen(
                        hazeState = hazeState,
                        query = searchQueryState.value,
                        selectedEngine = selectedEngineState.value,
                        currentPage = currentPageInfoState.value,
                        isIncognito = activity.isIncognito(),
                        recentSearchesList = recentSearchesListState,
                        visitedSitesList = visitedSitesListState,
                        suggestionsList = searchSuggestionsListState,
                        // Compose's own insets are consumed by the activity root, so the
                        // screen is given the values the activity measured itself —
                        // without them its first section sat under the status bar.
                        statusBarTopPaddingDp = statusBarTopPaddingDp.floatValue,
                        navigationBarBottomPaddingDp = navigationBarBottomPaddingDp.floatValue,
                        onSelectEngine = { selectEngine(it) },
                        onDeleteRecentSearch = { deleteRecentSearch(it) },
                        onClearRecentSearches = { clearRecentSearches() },
                        onDismiss = { dismissSearch() },
                        onNavigate = { urlOrQuery -> submitSearch(urlOrQuery) },
                        onFillQuery = { newQuery -> onSearchQueryChange(newQuery) }
                    )
                }
            }
        }

        // Setup iOS Tab Switcher Screen
        tabsComposeView.setContent {
            ApexTheme(darkTheme = isDarkThemeState.value) {
                if (showTabSwitcherState.value) {
                    TabSwitcherScreen(
                        tabs = tabsListState,
                        isIncognito = activity.isIncognito(),
                        statusBarTopPaddingDp = statusBarTopPaddingDp.floatValue,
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
                        onNewTab = { openNewTabInSearch() },
                        onNewIncognitoTab = {
                            dismissTabs()
                            activity.startActivity(IncognitoActivity.createIntent(activity))
                        },
                        onHome = {
                            dismissTabs()
                            activity.executeAction(R.id.action_show_homepage)
                        },
                        onCloseAllTabs = {
                            activity.tabsManager.closeAllTabs()
                            refreshTabsList()
                            dismissTabs()
                            activity.newTabButtonClicked()
                        },
                        onSearch = {
                            dismissTabs()
                            openSearch()
                        },
                        onDismiss = {
                            dismissTabs()
                        }
                    )
                }
            }
        }
    }

    /** Dims the browser and runs the three-stop first-run tour. */
    fun showQuickTour() {
        if (showQuickTourState.value) return
        showQuickTourState.value = true
        quickTourView?.let {
            it.visibility = android.view.View.VISIBLE
            it.alpha = 0f
            it.animate().alpha(1f).setDuration(220).start()
        }
    }

    /** True while the tour overlay is up — the activity uses it to swallow Back. */
    fun isQuickTourVisible(): Boolean = showQuickTourState.value

    private fun endQuickTour() {
        if (!showQuickTourState.value) return
        showQuickTourState.value = false
        quickTourView?.let { view ->
            view.animate().alpha(0f).setDuration(160).withEndAction {
                if (!showQuickTourState.value) view.visibility = android.view.View.GONE
            }.start()
        }
        onQuickTourFinished?.invoke()
    }

    fun refreshTabsList() {
        tabsListState.clear()
        val current = activity.tabsManager.currentTab
        activity.tabsManager.allTabs.forEachIndexed { index, tab ->
            val url = tab.url ?: ""
            val domain = if (url.isNotEmpty() && !url.isSpecialUrl()) SearchLogic.hostOf(url) else ""
            val title = tab.title.ifEmpty {
                if (domain.isNotEmpty()) domain else activity.getString(apex.browser.R.string.start_page)
            }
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
        // Sync force-dark state with the new tab
        isForceDarkState.value = activity.tabsManager.currentTab?.darkMode == true
        refreshTabsList()
        showTabSwitcherState.value = true
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.VISIBLE
        activity.findViewById<View>(R.id.toolbar_include)?.visibility = View.GONE
    }

    /**
     * A new tab opens straight into the address/search screen, not the start page. The tab
     * creation itself is posted by [WebBrowserActivity.newTabButtonClicked], so the search
     * overlay is opened after that hop has landed on the fresh tab.
     */
    private fun openNewTabInSearch() {
        dismissTabs()
        // The tab is created asynchronously and its toolbar updates would normally dismiss an
        // open search. Keep the overlay up until the user actually closes or submits it.
        keepSearchDuringNewTabOpen = true
        activity.newTabButtonClicked()
        // Always open with an empty query: the new tab's own URL must not leak into the field.
        openSearch(ignoreCurrentPage = true)
    }

    fun dismissTabs() {
        showTabSwitcherState.value = false
        activity.findViewById<View>(R.id.tabs_compose_view)?.visibility = View.GONE
        activity.findViewById<View>(R.id.toolbar_include)?.visibility = View.VISIBLE
    }

    fun openSearch(ignoreCurrentPage: Boolean = false) {
        val tab = activity.tabsManager.currentTab
        val url = tab?.url ?: ""
        val title = tab?.title ?: ""
        if (!ignoreCurrentPage && url.isNotEmpty() && !url.isSpecialUrl()) {
            currentPageInfoState.value = PageInfo(
                url = url,
                title = title,
                domain = SearchLogic.hostOf(url)
            )
            searchQueryState.value = url
        } else {
            currentPageInfoState.value = null
            searchQueryState.value = ""
        }

        // Sync active search engine with user preference
        val curPref = activity.userPreferences.searchChoice
        selectedEngineState.value = DEFAULT_SEARCH_ENGINES.firstOrNull { it.prefChoice == curPref } ?: DEFAULT_SEARCH_ENGINES[0]

        // Load live recent searches (nothing is saved in a stealth session)
        recentSearchesListState.clear()
        if (!activity.isIncognito()) {
            syncRecentSearches()
        }

        // Load live visited sites from database
        if (!activity.isIncognito()) {
            activity.historyModel.lastHundredVisitedHistoryEntries()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe({ list ->
                    visitedSitesListState.clear()
                    val seenHosts = HashSet<String>()
                    for (entry in list) {
                        val u = entry.url
                        if (u.isNotBlank() && !u.isSpecialUrl()) {
                            val host = SearchLogic.hostOf(u)
                            if (seenHosts.add(host)) {
                                visitedSitesListState.add(entry)
                                if (visitedSitesListState.size >= 8) break
                            }
                        }
                    }
                }, { _ -> })
        } else {
            visitedSitesListState.clear()
        }

        searchSuggestionsListState.clear()
        searchSelectionIndexState.value = -1
        // Searching always gets the tall field back: the bar may have collapsed while the user
        // was scrolling, and a 24dp strip is no place to type.
        setCompact(false)
        isSearchModeState.value = true
        showSearchOverlay.value = true
        activity.findViewById<View>(R.id.search_compose_view)?.visibility = View.VISIBLE
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQueryState.value = newQuery
        // A new typed query invalidates any row the D-pad had selected.
        searchSelectionIndexState.value = -1
        suggestionsDisposable?.dispose()
        val clean = newQuery.trim()
        if (clean.length >= 2) {
            suggestionsDisposable = activity.searchEngineProvider
                .provideSearchSuggestions()
                .resultsForSearch(clean)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe({ results ->
                    searchSuggestionsListState.clear()
                    results.take(6).forEach { suggestion ->
                        searchSuggestionsListState.add(suggestion.title)
                    }
                }, { _ -> })
        } else {
            searchSuggestionsListState.clear()
        }
    }

    fun selectEngine(engine: SearchEngineItem) {
        selectedEngineState.value = engine
        if (engine.prefChoice >= 0) {
            activity.userPreferences.searchChoice = engine.prefChoice
        }
        if (searchQueryState.value.isNotBlank()) {
            onSearchQueryChange(searchQueryState.value)
        }
    }

    /** Re-read the stored queries into the state the search screen renders. */
    private fun syncRecentSearches() {
        val stored = activity.recentSearches.all()
        if (stored == recentSearchesListState.toList()) return
        recentSearchesListState.clear()
        recentSearchesListState.addAll(stored)
    }

    fun deleteRecentSearch(query: String) {
        activity.recentSearches.remove(query)
        recentSearchesListState.remove(query)
    }

    fun clearRecentSearches() {
        activity.recentSearches.clear()
        recentSearchesListState.clear()
    }

    fun dismissSearch() {
        keepSearchDuringNewTabOpen = false
        isSearchModeState.value = false
        showSearchOverlay.value = false
        searchQueryState.value = ""
        searchSelectionIndexState.value = -1
        suggestionsDisposable?.dispose()
        searchSuggestionsListState.clear()
        activity.findViewById<View>(R.id.search_compose_view)?.visibility = View.GONE
        try {
            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            val currentFocus = activity.currentFocus ?: activity.window.decorView
            imm?.hideSoftInputFromWindow(currentFocus.windowToken, 0)
        } catch (_: Exception) {}
    }

    fun isSearchOverlayOpen(): Boolean = isSearchModeState.value || showSearchOverlay.value

    /**
     * Move the D-pad selection over the suggestion rows (-1 = the typed text, 0..n-1 = a row).
     *
     * The Compose search screen has no focusable rows of its own — D-pad keys would fall
     * through to the WebView behind the overlay — so the activity forwards UP/DOWN here and
     * the selected suggestion is loaded into the field, which is also what makes ENTER act on
     * it. Returns false when there is nothing to select so the key can fall through as usual.
     */
    fun moveSearchOverlaySelection(direction: Int): Boolean {
        val count = searchSuggestionsListState.size
        if (count == 0) return false
        val nextIdx = (searchSelectionIndexState.value + direction).coerceIn(0, count - 1)
        searchSelectionIndexState.value = nextIdx
        searchQueryState.value = searchSuggestionsListState[nextIdx]
        return true
    }

    /** Load the selected row (or the typed text) into the browser. Returns false if empty. */
    fun confirmSearchOverlaySelection(): Boolean {
        val target = searchSuggestionsListState.getOrNull(searchSelectionIndexState.value)
            ?: searchQueryState.value.trim()
        if (target.isBlank()) return false
        submitSearch(target)
        return true
    }

    fun submitSearch(queryOrUrl: String, engine: SearchEngineItem? = null) {
        dismissSearch()
        val raw = queryOrUrl.trim()
        if (raw.isBlank()) return

        // Record the query here, once, for every engine. It used to be recorded only on
        // the `baseEngine == null` fallback below, so a search run through a provider
        // engine (Google/Bing/Brave/DuckDuckGo/Ecosia/Perplexity — i.e. all of them)
        // never reached "Recent Searches" and that section stayed empty forever.
        if (!activity.isIncognito() && !SearchLogic.isUrlInput(raw)) {
            activity.recentSearches.add(raw)
            syncRecentSearches()
        }

        val targetEngine = engine ?: selectedEngineState.value

        // If it's a URL or domain, load directly
        if (SearchLogic.isUrlInput(raw)) {
            val url = if (Regex("^[a-z]+:", RegexOption.IGNORE_CASE).containsMatchIn(raw)) raw else "https://$raw"
            activity.searchTheWeb(url)
            return
        }

        // It's a search query!
        val baseEngine: BaseSearchEngine? = when (targetEngine.prefChoice) {
            1 -> GoogleSearch()
            4 -> BingSearch()
            5 -> BraveSearch()
            6 -> DuckSearch()
            10 -> EcosiaSearch()
            22 -> PerplexitySearch()
            else -> null
        }

        if (baseEngine != null) {
            activity.searchTheWeb(raw, baseEngine)
        } else {
            val fullUrl = targetEngine.queryUrl + try {
                java.net.URLEncoder.encode(raw, "UTF-8")
            } catch (_: Exception) {
                raw
            }
            if (!activity.isIncognito()) {
                activity.recentSearches.add(raw)
            }
            activity.searchTheWeb(fullUrl)
        }
    }

    fun handleBackPressed(): Boolean {
        if (showTabSwitcherState.value) {
            dismissTabs()
            return true
        }
        if (isSearchModeState.value || showSearchOverlay.value) {
            dismissSearch()
            return true
        }
        if (showBookmarksSheetState.value) {
            showBookmarksSheetState.value = false
            return true
        }
        if (showDownloadsSheetState.value) {
            showDownloadsSheetState.value = false
            return true
        }
        return false
    }

    private var keepSearchDuringNewTabOpen = false

    fun onTabChanged(url: String?, tabCount: Int) {
        val u = url ?: ""
        tabCountState.intValue = tabCount
        currentUrlState.value = u
        val isHome = u.isEmpty() || u.isSpecialUrl() || u == "about:blank" ||
            activity.homePageFactory.isHomePageUrl(u)
        isHomePageState.value = isHome
        displayDomainState.value = if (isHome) "" else SearchLogic.hostOf(u)
        // The home screen has nothing to scroll through, so it is never a scrolled-down page:
        // a pill left collapsed here could only be a stale flag from the previous tab.
        if (isHome) setCompact(false)

        val homeView = activity.findViewById<View>(R.id.home_compose_container)
            ?: activity.findViewById<View>(R.id.home_compose_view)
        if (homeView != null) {
            homeView.visibility = if (isHome) View.VISIBLE else View.GONE
        }
        if (!keepSearchDuringNewTabOpen) dismissSearch()
        refreshTabsList()
        refreshBlockedCount()
    }

    /**
     * Last scroll position the pill's collapsed/expanded state was resolved against.
     *
     * Deltas are measured from this anchor, not from the previous event, because a slow drag
     * reports only a handful of pixels per frame: a per-event threshold simply never trips and
     * the bar stays tall no matter how far the page travels.
     */
    private var compactAnchorY = 0

    /** Physical units keep the scroll feel identical on a phone and on a TV box. */
    private val scrollDensity: Float
        get() = activity.resources.displayMetrics.density

    fun onScroll(scrollY: Int, oldScrollY: Int) {
        val density = scrollDensity
        val jumpPx = (PROGRAMMATIC_JUMP_DP * density).toInt()
        val stepPx = (COMPACT_SCROLL_DP * density).toInt()
        val topPx = (TOP_OF_PAGE_DP * density).toInt()
        // A restored or programmatic jump (session restore, an in-page anchor, `scrollTo`)
        // arrives as one enormous delta with no finger behind it. Reacting to it collapsed the
        // bar before the user ever scrolled, so re-anchor and ignore it.
        if (abs(scrollY - oldScrollY) > jumpPx) {
            compactAnchorY = scrollY
            if (scrollY < topPx) setCompact(false)
            return
        }
        if (scrollY < topPx) {
            // At the top of the page there is nothing below to give the space back to.
            compactAnchorY = scrollY
            setCompact(false)
        } else if (scrollY - compactAnchorY >= stepPx) {
            compactAnchorY = scrollY
            setCompact(true)
        } else if (compactAnchorY - scrollY >= stepPx) {
            compactAnchorY = scrollY
            setCompact(false)
        }
    }

    /**
     * Single entry point for the collapsed/expanded pill. Every path (page scroll, home-screen
     * scroll, a navigation reset) goes through here so the toolbar view and the Compose state can
     * never disagree, and so a redundant request never re-animates the bar.
     */
    private fun setCompact(compact: Boolean) {
        if (isCompactState.value == compact) return
        isCompactState.value = compact
        updateToolbarForCompact(compact)
    }

    private fun updateToolbarForCompact(compact: Boolean) {
        val density = activity.resources.displayMetrics.density
        // Keep docked toolbar firmly at bottom (translationY = 0); Compose BottomToolbar animates height smoothly
        activity.findViewById<android.view.View>(apex.browser.R.id.toolbar_include)
            ?.animate()
            ?.translationY(0f)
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
    }

    fun openBookmarksSheet(tab: SheetTab) {
        dismissSearch()
        bookmarksSheetInitialTab.value = tab
        // Load bookmarks
        activity.bookmarkManager.getAllBookmarksSorted()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { list ->
                    bookmarksListState.clear()
                    bookmarksListState.addAll(list)
                },
                { _ -> } // silently ignore errors
            )
        // Load history
        activity.historyModel.lastHundredVisitedHistoryEntries()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { list ->
                    historyListState.clear()
                    historyListState.addAll(list)
                },
                { _ -> }
            )
        showBookmarksSheetState.value = true
    }

    fun onPageStarted() {
        isPageLoadingState.value = true
        pageProgressState.floatValue = 0.12f
        // Clear the previous page's badge so a stale count never rides along to the next page.
        blockedCountState.intValue = 0
        // A fresh load starts at scroll 0, so the pill must be tall again and the scroll anchor
        // back at the top. Restoring a session and jumping to a saved scroll position fires one
        // huge delta right after this; without the reset that single event left the bar collapsed
        // before the user ever scrolled.
        compactAnchorY = 0
        setCompact(false)
    }

    fun onPageProgressChanged(progress: Int) {
        if (progress in 1..99) {
            isPageLoadingState.value = true
            pageProgressState.floatValue = progress / 100f
        } else if (progress >= 100) {
            pageProgressState.floatValue = 1f
            isPageLoadingState.value = false
        }
    }

    fun onPageFinished() {
        pageProgressState.floatValue = 1f
        isPageLoadingState.value = false
        updateTextZoom()
        refreshBlockedCount()
    }

    /** Refresh the shield badge from the tab's real blocked-request list. */
    fun refreshBlockedCount() {
        // `webPageClient` is a lateinit on WebPageTab, so it can still be uninitialised
        // while a tab is being created — never let a badge refresh crash the page callback.
        blockedCountState.intValue = runCatching {
            activity.tabsManager.currentTab
                ?.webPageClient
                ?.getPageRequests()
                ?.count { it.wasBlocked }
                ?: 0
        }.getOrDefault(0)
    }

    fun updateTextZoom() {
        val zoom = activity.tabsManager.currentTab?.webView?.settings?.textZoom ?: 100
        textZoomState.intValue = zoom
    }

    fun zoomIn() {
        activity.tabsManager.currentTab?.webView?.apply {
            val newZoom = minOf(settings.textZoom + 10, 200)
            settings.textZoom = newZoom
            textZoomState.intValue = newZoom
        }
    }

    fun zoomOut() {
        activity.tabsManager.currentTab?.webView?.apply {
            val newZoom = maxOf(settings.textZoom - 10, 50)
            settings.textZoom = newZoom
            textZoomState.intValue = newZoom
        }
    }

    fun resetZoom() {
        activity.tabsManager.currentTab?.webView?.apply {
            settings.textZoom = 100
            textZoomState.intValue = 100
        }
    }

    fun copyCurrentUrl() {
        val url = currentUrlState.value
        if (url.isNotEmpty()) {
            val clipboard = activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText(activity.getString(apex.browser.R.string.dialog_copy_link), url)
            clipboard?.setPrimaryClip(clip)
            activity.showSnackbar(activity.getString(apex.browser.R.string.search_overlay_link_copied))
        }
    }

    // ── Interactive Edge-Swipe Gesture Driver (Apple 1:1 Page Peek) ──
    private var isEdgeSwiping = false
    private var edgeSwipeSide = 0 // 1 = left (back), 2 = right (forward)
    private var edgeSwipeStartX = 0f
    private var edgeSwipeStartY = 0f
    private var edgeSwipeArmed = false

    fun handleDispatchTouchEvent(event: MotionEvent): Boolean {
        if (showTabSwitcherState.value || isSearchModeState.value || showBookmarksSheetState.value || showDownloadsSheetState.value) {
            return false
        }
        val currentTab = activity.tabsManager.currentTab ?: return false
        val displayMetrics = activity.resources.displayMetrics
        val density = displayMetrics.density
        val screenWidth = displayMetrics.widthPixels
        val edgePx = (32 * density).toInt()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.rawX
                val y = event.rawY
                val canBack = currentTab.canGoBack()
                val canFwd = currentTab.canGoForward()

                if (x <= edgePx && canBack) {
                    isEdgeSwiping = true
                    edgeSwipeSide = 1
                    edgeSwipeStartX = x
                    edgeSwipeStartY = y
                    edgeSwipeArmed = false
                } else if (x >= screenWidth - edgePx && canFwd) {
                    isEdgeSwiping = true
                    edgeSwipeSide = 2
                    edgeSwipeStartX = x
                    edgeSwipeStartY = y
                    edgeSwipeArmed = false
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isEdgeSwiping) return false
                val dx = event.rawX - edgeSwipeStartX
                val dy = event.rawY - edgeSwipeStartY

                // Vertical scroll lock cancellation
                if (!edgeSwipeArmed && kotlin.math.abs(dy) > 22 * density && kotlin.math.abs(dy) > kotlin.math.abs(dx)) {
                    isEdgeSwiping = false
                    activity.findViewById<View>(R.id.web_view_frame)?.translationX = 0f
                    return false
                }

                val inward = if (edgeSwipeSide == 1) maxOf(0f, dx) else maxOf(0f, -dx)
                val triggerPx = 75 * density

                // Direct physical translation of web_view_frame (Safari page peek)
                val sign = if (edgeSwipeSide == 1) 1f else -1f
                val translation = inward * 0.32f * sign
                activity.findViewById<View>(R.id.web_view_frame)?.translationX = translation

                if (inward >= triggerPx && !edgeSwipeArmed) {
                    edgeSwipeArmed = true
                    activity.findViewById<View>(R.id.web_view_frame)?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } else if (inward < triggerPx && edgeSwipeArmed) {
                    edgeSwipeArmed = false
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isEdgeSwiping) return false
                val armed = edgeSwipeArmed
                val side = edgeSwipeSide
                isEdgeSwiping = false
                edgeSwipeArmed = false
                edgeSwipeSide = 0

                val frame = activity.findViewById<View>(R.id.web_view_frame)
                frame?.animate()
                    ?.translationX(0f)
                    ?.setDuration(220)
                    ?.setInterpolator(android.view.animation.DecelerateInterpolator())
                    ?.withEndAction {
                        if (armed) {
                            if (side == 1) {
                                activity.executeAction(R.id.action_back)
                            } else {
                                activity.executeAction(R.id.action_forward)
                            }
                        }
                    }
                    ?.start()
                return armed
            }
        }
        return false
    }

    fun forceDarkMode() {
        val enabled = !isForceDarkState.value
        isForceDarkState.value = enabled
        activity.executeAction(apex.browser.R.id.action_toggle_dark_mode)
    }

    private fun toggleTheme() {
        val currentDark = isAppInDarkMode()
        val newTheme = if (currentDark) AppTheme.LIGHT else AppTheme.DARK
        activity.userPreferences.useTheme = newTheme
        // Keep the homepage zine in sync so homepage theme callbacks don't revert a manual toggle.
        val darkZines = setOf("Midnight", "Ember", "Moss")
        val lightZines = setOf("Paper", "Blush", "Sky")
        val currentZine = activity.userPreferences.homepageZineTheme
        activity.userPreferences.homepageZineTheme = if (newTheme == AppTheme.DARK) {
            // Midnight is the homepage's default dark zine, so it is the safe landing
            // spot when the current zine has no dark form.
            if (currentZine in darkZines) currentZine else "Midnight"
        } else {
            if (currentZine in lightZines) currentZine else "Paper"
        }
        isDarkThemeState.value = (newTheme == AppTheme.DARK)

        // If the web homepage (zine) is loaded, switch its theme too so it doesn't report
        // the old theme back via onHomepageThemeChanged and revert the app theme.
        val targetZine = activity.userPreferences.homepageZineTheme
        activity.tabsManager.currentTab?.webView?.post {
            activity.tabsManager.currentTab?.webView?.evaluateJavascript(
                "if(typeof setTheme==='function'){setTheme('$targetZine');}",
                null
            )
        }

        // Apply night mode now so the native chrome follows the tap. Setting night mode can
        // recreate the activity; persisting both prefs above keeps the chosen theme stable.
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            if (newTheme == AppTheme.DARK) {
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            } else {
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }
}
