package apex.browser.browser.tabs

import apex.browser.R
import apex.browser.browser.WebBrowser
import apex.browser.extensions.dimen
import apex.browser.extensions.inflater
import apex.browser.extensions.isDarkTheme
import apex.browser.extensions.setImageForTheme
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.RecyclerView
import timber.log.Timber

/**
 * The adapter for vertical mobile style browser tabs.
 */
class TabsDrawerAdapter(
    webBrowser: WebBrowser
) : TabsAdapter(webBrowser) {

    /**
     * From [RecyclerView.Adapter]
     */
    override fun onCreateViewHolder(viewGroup: ViewGroup, i: Int): TabViewHolder {
        val view = viewGroup.context.inflater.inflate(R.layout.tab_list_item, viewGroup, false)
        return TabViewHolder(view, webBrowser) //.apply { setIsRecyclable(false) }
    }

    /**
     * From [RecyclerView.Adapter]
     */
    override fun onBindViewHolder(holder: TabViewHolder, position: Int) {
        holder.exitButton.tag = position

        val tab = tabList[position]

        holder.txtTitle.text = tab.title
        holder.indexText?.text = "#${position + 1}"
        updateViewHolderAppearance(holder, tab)
        updateViewHolderFavicon(holder, tab.favicon, tab.isForeground)
        updateViewHolderBackground(holder, tab.isForeground)
        // Update our copy so that we can check for changes then
        holder.tab = tab.copy();
    }

    private fun updateViewHolderFavicon(viewHolder: TabViewHolder, favicon: Bitmap, isForeground: Boolean) {
        // Apply filter to favicon if needed
        viewHolder.favicon.setImageForTheme(favicon, (webBrowser as Context).isDarkTheme())
    }

    private fun updateViewHolderBackground(viewHolder: TabViewHolder, isForeground: Boolean) {
        Timber.v("updateViewHolderBackground: $isForeground - ${viewHolder.txtTitle.text}")
        // Dark theme keeps the same card geometry but swaps the fixed light zine palette
        // for its graphite counterpart, so the drawer stops glowing white in dark mode.
        val dark = (webBrowser as Context).isDarkTheme()
        viewHolder.iCardView.apply {
            isChecked = isForeground
            val ctx = context
            val strokePx = (2 * ctx.resources.displayMetrics.density).toInt()
            if (isForeground) {
                // Hatch active card: themed surface + mint 2dp ring + themed border
                setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, if (dark) R.color.tab_surface_dark else R.color.tab_surface))
                strokeColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.tab_primary)
                strokeWidth = strokePx
            } else {
                setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, if (dark) R.color.tab_surface_dark else R.color.tab_surface))
                strokeColor = androidx.core.content.ContextCompat.getColor(ctx, if (dark) R.color.tab_border_dark else R.color.tab_border)
                strokeWidth = 1
            }
            val params = layoutParams
            params.height = (64 * ctx.resources.displayMetrics.density).toInt()
            layoutParams = params
        }
        // Close-tab circle follows the same surface palette.
        viewHolder.exitButton.background = androidx.core.content.ContextCompat.getDrawable(
            viewHolder.exitButton.context,
            if (dark) R.drawable.hatch_close_circle_dark else R.drawable.hatch_close_circle
        )
        // Mint ACTIVE tag next to the title (design badge)
        viewHolder.activeTag?.visibility = if (isForeground) View.VISIBLE else View.GONE
    }

    private fun updateViewHolderAppearance(viewHolder: TabViewHolder, tab: TabViewState) {
        val ctx = viewHolder.txtTitle.context
        val dark = (webBrowser as Context).isDarkTheme()
        if (tab.isForeground) {
            TextViewCompat.setTextAppearance(viewHolder.txtTitle, R.style.boldText)
            viewHolder.txtTitle.setTextColor(androidx.core.content.ContextCompat.getColor(ctx, if (dark) R.color.tab_text_foreground_dark else R.color.tab_text_foreground))
            viewHolder.iCardView.alpha = 1.0f
            webBrowser.changeToolbarBackground(tab.favicon, tab.themeColor, null)
        } else if (tab.isFrozen) {
            TextViewCompat.setTextAppearance(viewHolder.txtTitle, R.style.italicText)
            viewHolder.txtTitle.setTextColor(androidx.core.content.ContextCompat.getColor(ctx, if (dark) R.color.tab_text_muted_dark else R.color.tab_text_muted))
            viewHolder.iCardView.alpha = 0.7f
        } else {
            TextViewCompat.setTextAppearance(viewHolder.txtTitle, R.style.normalText)
            viewHolder.txtTitle.setTextColor(androidx.core.content.ContextCompat.getColor(ctx, if (dark) R.color.tab_text_foreground_dark else R.color.tab_text_foreground))
            viewHolder.iCardView.alpha = 1.0f
        }
    }

}
