package apex.browser.browser.tabs

import apex.browser.R
import apex.browser.browser.TabsView
import apex.browser.activity.WebBrowserActivity
import apex.browser.browser.WebBrowser
import apex.browser.databinding.TabDesktopViewBinding
import apex.browser.extensions.inflater
import apex.browser.extensions.isDarkTheme
import apex.browser.extensions.pressScale
import apex.browser.utils.ItemDragDropSwipeHelper
import apex.browser.view.WebPageTab
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.ImageButton
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import timber.log.Timber
import java.lang.Exception

/**
 * A view which displays browser tabs in a horizontal [RecyclerView].
 * TODO: Rename to horizontal?
 */
class TabsDesktopView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr),
    TabsView {

    private val webBrowser = context as WebBrowser
    private val tabsAdapter: TabsDesktopAdapter
    private val tabList: RecyclerView
    private var iItemTouchHelper: ItemTouchHelper? = null
    // Inflate our layout with binding support
    val iBinding: TabDesktopViewBinding = TabDesktopViewBinding.inflate(context.inflater,this, true)

    init {
        // Provide UI controller
        iBinding.uiController = webBrowser

        val layoutManager = LinearLayoutManager(context, RecyclerView.HORIZONTAL, false)


        tabsAdapter = TabsDesktopAdapter(context, context.resources, webBrowser)

        tabList = findViewById<RecyclerView>(R.id.tabs_list).apply {
            setLayerType(View.LAYER_TYPE_NONE, null)
            // We don't want that morphing animation for now
            (itemAnimator as DefaultItemAnimator).supportsChangeAnimations = false
            this.layoutManager = layoutManager
            adapter = tabsAdapter
            setHasFixedSize(true)
        }

        // Enable drag & drop but not swipe
        val callback: ItemTouchHelper.Callback = ItemDragDropSwipeHelper(tabsAdapter, true, false, ItemTouchHelper.END or ItemTouchHelper.START)
        iItemTouchHelper = ItemTouchHelper(callback)
        iItemTouchHelper?.attachToRecyclerView(iBinding.tabsList)

        applyShelfChrome()
    }

    /**
     * Style the tab actions cluster as one paper card matching the tab chips and the
     * floating bar (cream in light, graphite in dark, 1dp hairline, no elevation).
     * The glyphs take the same ink as the chip titles, and get the shared press feedback.
     */
    private fun applyShelfChrome() {
        val dark = context.isDarkTheme()
        iBinding.actionButtonsCard.apply {
            setCardBackgroundColor(
                ContextCompat.getColor(context, if (dark) R.color.tab_surface_dark else R.color.tab_surface)
            )
            strokeColor = ContextCompat.getColor(
                context, if (dark) R.color.tab_border_dark else R.color.tab_border
            )
            strokeWidth = resources.getDimensionPixelSize(R.dimen.settings_stroke_width)
        }
        val ink = ContextCompat.getColor(
            context, if (dark) R.color.tab_text_foreground_dark else R.color.tab_text_foreground
        )
        listOf(
            iBinding.actionCloseAllTabs,
            iBinding.actionRestoreAllPages,
            iBinding.actionRestorePage,
            iBinding.actionNewTab,
            iBinding.actionSessions
        ).forEach {
            it.setColorFilter(ink)
            it.pressScale()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Five 48dp actions plus room to still read a tab chip: below this the strip
        // belongs to the tabs and the action cluster steps aside (phones in portrait).
        val minWidth = (kTabsActionsMinWidthDp * resources.displayMetrics.density).toInt()
        iBinding.actionButtonsCard.isVisible = w >= minWidth
    }

    /**
     * Enable tool bar buttons according to current state of things
     * TODO: Find a way to share that code with TabsDrawerView
     */
    private fun updateTabActionButtons() {
        // If more than one tab, enable close all tabs button
        setActionEnabled(iBinding.actionCloseAllTabs, webBrowser.getTabModel().allTabs.count() > 1)
        // If we have more than one tab in our closed tabs list enable restore all pages button
        setActionEnabled(
            iBinding.actionRestoreAllPages,
            ((webBrowser as WebBrowserActivity).tabsManager.closedTabs.bundleStack.count() ?: 0) > 1
        )
        // If we have at least one tab in our closed tabs list enable restore page button
        setActionEnabled(
            iBinding.actionRestorePage,
            ((webBrowser as WebBrowserActivity).tabsManager.closedTabs.bundleStack.count() ?: 0) > 0
        )
        // No sessions in incognito mode
        if (webBrowser.isIncognito()) {
            iBinding.actionSessions.visibility = View.GONE
        }
    }

    /**
     * Enable/disable a tab action and show the state the way the tool bar's navigation
     * buttons do — a quiet glyph fades to 35% rather than staying full-strength while it
     * does nothing (the icon has a ColorFilter, so the platform's disabled alpha would
     * not show through on its own).
     */
    private fun setActionEnabled(button: ImageButton, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else 0.35f
    }


    override fun tabAdded() {
        displayTabs()
        updateTabActionButtons()
    }

    override fun tabRemoved(position: Int) {
        displayTabs()
        updateTabActionButtons()
    }

    override fun tabChanged(position: Int) {
        displayTabs()
        // Needed for the foreground tab color to update.
        // However sometimes it throws an illegal state exception so make sure we catch it.
        try {
            tabsAdapter.notifyItemChanged(position)
        } catch (e: Exception) {
            Timber.e(e,"notifyItemChanged")
        }

    }

    private fun displayTabs() {
        tabsAdapter.showTabs(webBrowser.getTabModel().allTabs.map(WebPageTab::asTabViewState))
    }

    override fun tabsInitialized() {
        tabsAdapter.notifyDataSetChanged()
        updateTabActionButtons()
    }
}

/** Below this width the tab actions cluster is hidden so the tabs keep the room. */
private const val kTabsActionsMinWidthDp = 600
