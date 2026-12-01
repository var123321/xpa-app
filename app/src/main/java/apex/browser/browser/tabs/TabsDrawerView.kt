package apex.browser.browser.tabs

import apex.browser.R
import apex.browser.browser.TabsView
import apex.browser.activity.WebBrowserActivity
import apex.browser.browser.WebBrowser
import apex.browser.databinding.TabDrawerViewBinding
import apex.browser.di.configPrefs
import apex.browser.extensions.inflater
import apex.browser.extensions.isDarkTheme
import apex.browser.utils.ItemDragDropSwipeHelper
import apex.browser.utils.fixScrollBug
import apex.browser.view.WebPageTab
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import timber.log.Timber


/**
 * A view which displays tabs in a vertical [RecyclerView].
 */
class TabsDrawerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr),
    TabsView {

    private val webBrowser = context as WebBrowser
    private val tabsAdapter: TabsDrawerAdapter

    private var mItemTouchHelper: ItemTouchHelper? = null

    var iBinding: TabDrawerViewBinding

    init {

        //context.injector.inject(this)

        orientation = VERTICAL
        isClickable = true
        isFocusable = true

        // Inflate our layout with binding support
        iBinding = TabDrawerViewBinding.inflate(context.inflater,this, true)
        // Provide UI controller for data binding to work
        iBinding.uiController = webBrowser

        tabsAdapter = TabsDrawerAdapter(webBrowser)

        applyDarkChrome()
        applyEntranceStagger()

        iBinding.tabsList.apply {
            //setLayerType(View.LAYER_TYPE_NONE, null)
            // We don't want that morphing animation for now
            val animator = DefaultItemAnimator().apply {
                supportsChangeAnimations = false
            }
            itemAnimator = animator
            // Tuned feel: quick dissolves, a touch longer moves so reordering reads clearly.
            animator.addDuration = 200
            animator.removeDuration = 170
            animator.moveDuration = 260
            // Reverse layout if using bottom tool bars
            // LinearLayoutManager.setReverseLayout is also adjusted from BrowserActivity.setupToolBar
            val lm = LinearLayoutManager(context, RecyclerView.VERTICAL, context.configPrefs.toolbarsBottom)
            // Though that should not be needed as it is taken care of by [fixScrollBug]
            // See: https://github.com/Slion/Fulguris/issues/212
            lm.stackFromEnd = context.configPrefs.toolbarsBottom
            layoutManager = lm
            adapter = tabsAdapter
            // That would prevent our recycler to resize as needed with bottom sheets
            setHasFixedSize(false)
        }



        val callback: ItemTouchHelper.Callback = ItemDragDropSwipeHelper(tabsAdapter)

        mItemTouchHelper = ItemTouchHelper(callback)
        mItemTouchHelper?.attachToRecyclerView(iBinding.tabsList)
    }

    /**
     * Swap the fixed light zine chrome for its graphite counterpart in dark themes:
     * drawer background, header title, bottom pill and action icon tints. Card colors
     * are handled by [TabsDrawerAdapter] at bind time.
     */
    private fun applyDarkChrome() {
        if (!context.isDarkTheme()) return
        val ink = ContextCompat.getColor(context, R.color.tab_text_foreground_dark)
        background = ResourcesCompat.getDrawable(resources, R.color.tab_background_dark, null)
        // Header serif title
        iBinding.textOpenTabsTitle.setTextColor(ink)
        // Bottom action bar icons stay light on graphite
        iBinding.actionCloseAllTabs.setColorFilter(ink)
        iBinding.actionRestorePage.setColorFilter(ink)
        iBinding.actionSessions.setColorFilter(ink)
        iBinding.actionHistory.setColorFilter(ink)
        // Floating bottom pill takes the graphite surface
        iBinding.bottomPill.background =
            ResourcesCompat.getDrawable(resources, R.drawable.hatch_bottom_pill_dark, null)
    }

    /**
     * Staggered entrance for the tab cards the first time the list appears (~70 ms apart):
     * a small rise + fade, soft decelerate. Only on the empty-to-filled transition so
     * routine refreshes stay instant (motion restraint).
     */
    private fun applyEntranceStagger() {
        var hadTabs = false
        tabsAdapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
            override fun onChanged() {
                maybeStagger()
            }

            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                maybeStagger()
            }

            fun maybeStagger() {
                if (hadTabs || tabsAdapter.itemCount == 0) {
                    if (tabsAdapter.itemCount > 0) hadTabs = true
                    return
                }
                hadTabs = true
                if (!isLaidOut) {
                    // Too early to trust child measurements; let first layout settle.
                    post { staggerVisibleChildren() }
                } else {
                    staggerVisibleChildren()
                }
            }
        })
    }

    private fun staggerVisibleChildren() {
        val list = iBinding.tabsList
        val rise = 22f * resources.displayMetrics.density
        for (i in 0 until list.childCount) {
            val child = list.getChildAt(i) ?: continue
            child.alpha = 0f
            child.translationY = rise
            child.scaleX = 0.96f
            child.scaleY = 0.96f
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(280)
                .setStartDelay((i * 50).toLong().coerceAtMost(250))
                .setInterpolator(apex.browser.animation.SpringInterpolators.GENTLE)
                .withEndAction {
                    child.translationY = 0f
                    child.alpha = 1f
                    child.scaleX = 1f
                    child.scaleY = 1f
                }
                .start()
        }
    }

    /**
     * Enable tool bar buttons according to current state of things
     * TODO: Find a way to share that code with TabsDesktopView
     */
    private fun updateTabActionButtons() {
        // If more than one tab, enable close all tabs button
        iBinding.actionCloseAllTabs.isEnabled = webBrowser.getTabModel().allTabs.count()>1
        // If we have more than one tab in our closed tabs list enable restore all pages button
        iBinding.actionRestoreAllPages.isEnabled = ((webBrowser as WebBrowserActivity).tabsManager.closedTabs.bundleStack.count() ?: 0) > 1
        // If we have at least one tab in our closed tabs list enable restore page button
        val closedCount = (webBrowser as WebBrowserActivity).tabsManager.closedTabs.bundleStack.count() ?: 0
        iBinding.actionRestorePage.isEnabled = closedCount > 0
        // Hatch design: bubblegum badge with the number of restorable tabs
        if (closedCount > 0) {
            iBinding.textRestoreCount.visibility = View.VISIBLE
            iBinding.textRestoreCount.text = closedCount.toString()
        } else {
            iBinding.textRestoreCount.visibility = View.GONE
        }
        // No sessions in incognito mode
        if (webBrowser.isIncognito()) {
            iBinding.actionSessionsContainer.visibility = View.GONE
        }

    }

    override fun tabAdded() {
        displayTabs()
        updateTabActionButtons()
    }

    override fun tabRemoved(position: Int) {
        displayTabs()
        //tabsAdapter.notifyItemRemoved(position)
        updateTabActionButtons()
    }

    override fun tabChanged(position: Int) {
        displayTabs()
        //tabsAdapter.notifyItemChanged(position)
    }

    /**
     * TODO: this is called way too often for my taste and should be optimized somehow.
     */
    private fun displayTabs() {
        Timber.d("displayTabs")
        val tabs = webBrowser.getTabModel().allTabs
        tabsAdapter.showTabs(tabs.map(WebPageTab::asTabViewState))
        iBinding.textOpenTabsCount.text = tabs.count().toString()

        if (fixScrollBug(iBinding.tabsList)) {
            // Scroll bug was fixed trigger a scroll to current item then
            (context as WebBrowserActivity).apply {
                mainHandler.postDelayed({ tryScrollToCurrentTab() }, 0)
            }
        }
    }

    override fun tabsInitialized() {
        tabsAdapter.notifyDataSetChanged()
        updateTabActionButtons()
    }


}
