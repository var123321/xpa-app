package apex.browser.ui.comet

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.isVisible
import apex.browser.adblock.AdblockStats
import apex.browser.browser.TabsManager
import apex.browser.search.SearchEngineProvider
import apex.browser.settings.preferences.UserPreferences
import apex.browser.ui.comet.model.AdblockShieldState
import apex.browser.ui.comet.model.CometDefaults
import apex.browser.ui.comet.model.SearchEngineItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Controller bridging Fulguris Android runtime state with the Jetpack Compose
 * Comet presentation layer.
 *
 * Manages life-cycle, hardware composition strategies, and reactive bindings to:
 * - [AdblockStats] (Live ad and tracker metrics)
 * - [UserPreferences] (Privacy toggles, active search engine)
 * - [TabsManager] (Live tab counts and active session hooks)
 * - [SearchEngineProvider] (URL synthesis templates)
 */
class CometDashboardController(
    private val context: Context,
    private val host: ViewGroup,
    private val userPreferences: UserPreferences,
    private val adblockStats: AdblockStats,
    private val tabsManager: TabsManager,
    private val searchEngineProvider: SearchEngineProvider,
    private val onNavigate: (url: String) -> Unit,
    private val onOpenTabs: () -> Unit,
    private val onOpenMenu: () -> Unit
) {
    private val _currentUrl = MutableStateFlow("")
    val currentUrl = _currentUrl.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _tabCount = MutableStateFlow(1)
    val tabCount = _tabCount.asStateFlow()

    private val _shieldState = MutableStateFlow(
        AdblockShieldState(
            isEnabled = userPreferences.adBlockEnabled,
            adsBlockedCount = adblockStats.adsBlockedCount,
            trackersBlockedCount = adblockStats.trackersBlockedCount,
            bytesSavedFormatted = formatBytes(adblockStats.bytesSavedEstimate)
        )
    )
    val shieldState = _shieldState.asStateFlow()

    private var composeView: ComposeView? = null

    val isShowing: Boolean
        get() = composeView?.isVisible == true

    /**
     * Initializes and mounts the hardware-accelerated ComposeView into the host layout.
     */
    fun attach() {
        if (composeView != null) return

        composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            setContent {
                val url by currentUrl.collectAsState()
                val loading by isLoading.collectAsState()
                val tabs by tabCount.collectAsState()
                val shield by shieldState.collectAsState()

                BrowserAppScreen(
                    currentUrl = url,
                    isLoading = loading,
                    tabCount = tabs,
                    adblockShieldState = shield,
                    onNavigateToUrl = { targetUrl ->
                        hide()
                        onNavigate(targetUrl)
                    },
                    onSearchEngineChanged = { engine ->
                        applySearchEngineChoice(engine)
                    },
                    onAdblockToggle = { enabled ->
                        userPreferences.adBlockEnabled = enabled
                        refreshShieldMetrics()
                    },
                    onReloadCurrentPage = {
                        val current = url
                        if (current.isNotEmpty()) {
                            onNavigate(current)
                        }
                    },
                    onOpenTabsOverview = {
                        onOpenTabs()
                    },
                    onOpenMainMenu = {
                        onOpenMenu()
                    }
                )
            }
        }

        host.addView(composeView)
    }

    /**
     * Displays the Comet dashboard.
     */
    fun show() {
        if (composeView == null) attach()
        syncState()
        composeView?.visibility = View.VISIBLE
    }

    /**
     * Dismisses the Comet dashboard.
     */
    fun hide() {
        composeView?.visibility = View.GONE
    }

    /**
     * Synchronizes dynamic browser metrics with Fulguris state providers.
     */
    fun syncState() {
        _tabCount.value = tabsManager.allTabs.size.coerceAtLeast(1)
        refreshShieldMetrics()
    }

    fun setPageStatus(url: String, loading: Boolean) {
        _currentUrl.value = url
        _isLoading.value = loading
    }

    private fun refreshShieldMetrics() {
        _shieldState.value = AdblockShieldState(
            isEnabled = userPreferences.adBlockEnabled,
            adsBlockedCount = adblockStats.adsBlockedCount,
            trackersBlockedCount = adblockStats.trackersBlockedCount,
            bytesSavedFormatted = formatBytes(adblockStats.bytesSavedEstimate)
        )
    }

    private fun applySearchEngineChoice(engine: SearchEngineItem) {
        val choiceIndex = when (engine.id) {
            "google" -> 1
            "duckduckgo" -> 2
            "bing" -> 3
            "brave" -> 4
            "perplexity" -> 5
            else -> 0
        }
        userPreferences.searchChoice = choiceIndex
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun release() {
        composeView?.let { host.removeView(it) }
        composeView = null
    }
}
