package apex.browser.browser.tabs

import apex.browser.R
import apex.browser.activity.WebBrowserActivity
import apex.browser.animation.PremiumAnimations
import apex.browser.browser.WebBrowser
import apex.browser.di.configPrefs
import apex.browser.utils.ItemDragDropSwipeViewHolder
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView

/**
 * The [RecyclerView.ViewHolder] for both vertical and horizontal tabs.
 * That represents an item in our list, basically one tab.
 */
class TabViewHolder(
    view: View,
    private val webBrowser: WebBrowser
) : RecyclerView.ViewHolder(view), View.OnClickListener, View.OnLongClickListener,
    ItemDragDropSwipeViewHolder {

    // Using view binding won't give us much
    val txtTitle: TextView = view.findViewById(R.id.textTab)
    val favicon: ImageView = view.findViewById(R.id.faviconTab)
    val exitButton: View = view.findViewById(R.id.deleteAction)
    val iCardView: MaterialCardView = view.findViewById(R.id.tab_item_background)
    // Hatch additions: mint ACTIVE tag + #index label. Nullable: only present in the
    // vertical (drawer) item layout — the desktop horizontal layout has no such views.
    val activeTag: View? = view.findViewById(R.id.textTabActiveTag)
    val indexText: TextView? = view.findViewById(R.id.textTabIndex)
    // Keep a copy of our tab data to be able to understand what was changed on update
    // TODO: Is that how we should do things?
    var tab: TabViewState? = null

    init {
        exitButton.setOnClickListener(this)
        iCardView.setOnClickListener(this)
        iCardView.setOnLongClickListener(this)
        // Tactile press feedback: spring scale-down while pressed, spring back on release.
        // Uses the shared list-item depth (0.97) so tab cards match bookmarks, sessions
        // and dialog rows instead of pressing noticeably deeper than the rest of the app.
        PremiumAnimations.attachListItemFeedback(iCardView)
        // Is that the best way to access our preferences?
        // If not showing horizontal desktop tab bar, this one always shows close button.
        // Apply settings preference for showing close button on tabs.
        exitButton.visibility = if (!view.context.configPrefs.verticalTabBar
                || (view.context as WebBrowserActivity).userPreferences.showCloseTabButton) View.VISIBLE else View.GONE
    }

    override fun onClick(v: View) {
        if (v === exitButton) {
            webBrowser.tabCloseClicked(adapterPosition)
        } else if (v === iCardView) {
            webBrowser.tabClicked(adapterPosition)
        }
    }

    override fun onLongClick(v: View): Boolean {
        //uiController.showCloseDialog(adapterPosition)
        //return true
        return false
    }

    // From ItemTouchHelperViewHolder
    // Start dragging
    override fun onItemOperationStart() {
        iCardView.isDragged = true
        }

    // From ItemTouchHelperViewHolder
    // Stopped dragging
    override fun onItemOperationStop() {
        iCardView.isDragged = false
    }


}
