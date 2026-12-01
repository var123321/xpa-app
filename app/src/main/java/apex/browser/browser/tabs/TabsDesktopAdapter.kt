package apex.browser.browser.tabs

import apex.browser.R
import apex.browser.browser.WebBrowser
import apex.browser.extensions.inflater
import apex.browser.extensions.isDarkTheme
import apex.browser.extensions.setImageForTheme
import apex.browser.utils.ItemDragDropSwipeAdapter
import android.content.Context
import android.content.res.Resources
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.RecyclerView

/**
 * The adapter for horizontal desktop style browser tabs.
 *
 * Each chip is a paper card, the same card language as the drawer
 * ([TabsDrawerAdapter]): 1dp hairline when idle, the mint 2dp ring and bold ink when it
 * is the foreground tab, italic + muted + 70% when frozen. This replaces the old
 * page-theme tinting, where the active chip turned whatever colour the page reported —
 * a card that changes identity per page broke the one-surface language the floating
 * toolbar follows (cream in every theme, one accent only).
 */
class TabsDesktopAdapter(
    context: Context,
    private val resources: Resources,
    webBrowser: WebBrowser
) : TabsAdapter(webBrowser),
    ItemDragDropSwipeAdapter {

    /**
     * From [RecyclerView.Adapter]
     */
    override fun onCreateViewHolder(viewGroup: ViewGroup, i: Int): TabViewHolder {
        val view = viewGroup.context.inflater.inflate(R.layout.tab_list_item_horizontal, viewGroup, false)
        return TabViewHolder(view, webBrowser)
    }

    /**
     * From [RecyclerView.Adapter]
     */
    override fun onBindViewHolder(holder: TabViewHolder, position: Int) {
        holder.exitButton.tag = position

        val tab = tabList[position]

        holder.txtTitle.text = tab.title
        updateViewHolderAppearance(holder, tab)
        updateViewHolderFavicon(holder, tab)
        // Update our copy so that we can check for changes then
        holder.tab = tab.copy();
    }

    /**
     *
     */
    private fun updateViewHolderFavicon(viewHolder: TabViewHolder, tab: TabViewState) {
        // The chip surface is fixed per theme now (no page-theme fill underneath), so the
        // favicon only needs the theme's own light/dark treatment.
        viewHolder.favicon.setImageForTheme(tab.favicon, (webBrowser as Context).isDarkTheme())
    }

    /**
     *
     */
    private fun updateViewHolderAppearance(viewHolder: TabViewHolder, tab: TabViewState) {
        val ctx = viewHolder.txtTitle.context
        val dark = (webBrowser as Context).isDarkTheme()
        val density = ctx.resources.displayMetrics.density

        // Hatch chips: cream (or graphite) surface, hairline when idle, mint ring when
        // foreground. Same values as TabsDrawerAdapter, so both tab styles read alike.
        viewHolder.iCardView.apply {
            isChecked = tab.isForeground
            setCardBackgroundColor(
                ContextCompat.getColor(ctx, if (dark) R.color.tab_surface_dark else R.color.tab_surface)
            )
            strokeColor = ContextCompat.getColor(
                ctx,
                when {
                    tab.isForeground -> R.color.tab_primary
                    dark -> R.color.tab_border_dark
                    else -> R.color.tab_border
                }
            )
            strokeWidth = ((if (tab.isForeground) 2 else 1) * density).toInt()
        }

        val ink = ContextCompat.getColor(
            ctx, if (dark) R.color.tab_text_foreground_dark else R.color.tab_text_foreground
        )
        val muted = ContextCompat.getColor(
            ctx, if (dark) R.color.tab_text_muted_dark else R.color.tab_text_muted
        )
        when {
            tab.isForeground -> {
                TextViewCompat.setTextAppearance(viewHolder.txtTitle, R.style.boldText)
                viewHolder.txtTitle.setTextColor(ink)
                viewHolder.iCardView.alpha = 1f
            }
            tab.isFrozen -> {
                TextViewCompat.setTextAppearance(viewHolder.txtTitle, R.style.italicText)
                viewHolder.txtTitle.setTextColor(muted)
                viewHolder.iCardView.alpha = 0.7f
            }
            else -> {
                TextViewCompat.setTextAppearance(viewHolder.txtTitle, R.style.normalText)
                viewHolder.txtTitle.setTextColor(ink)
                viewHolder.iCardView.alpha = 1f
            }
        }
        viewHolder.exitButton.findViewById<ImageView>(R.id.deleteButton)
            .setColorFilter(if (tab.isFrozen) muted else ink)
        // Only the drawer chip carries the ACTIVE badge; the horizontal chip already has
        // the mint ring. Keep the lookup nullable (see TabViewHolder).
        viewHolder.activeTag?.visibility = if (tab.isForeground) View.VISIBLE else View.GONE
    }
}
