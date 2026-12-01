/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Apex/blob/main/LICENSE.CPAL-1.0
 *
 * The Original Code is Apex.
 * All Rights Reserved.
 */

package apex.browser.search

import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import apex.browser.R
import apex.browser.animation.PremiumAnimations
import apex.browser.database.Bookmark
import apex.browser.database.HistoryEntry
import apex.browser.extensions.isDarkTheme
import apex.browser.extensions.setImageForTheme
import apex.browser.favicon.FaviconModel
import io.reactivex.Scheduler
import io.reactivex.disposables.Disposable
import io.reactivex.rxkotlin.subscribeBy
import java.util.concurrent.ConcurrentHashMap

/**
 * Adapter for the full-screen search overlay's result list.
 *
 * One flat list of [SearchOverlayRow]s — no section headers while typing. Rows
 * carry a ↖ fill button (insert into the field without opening), and history rows
 * offer long-press → "Remove from history". Favicons are fetched lazily through
 * [FaviconModel], with a per-URL subscription map so a recycled row never shows
 * another site's icon.
 */
class SearchOverlayAdapter(
    private val faviconModel: FaviconModel,
    private val networkScheduler: Scheduler,
    private val mainScheduler: Scheduler,
    private val onRowClick: (SearchOverlayRow) -> Unit,
    private val onFill: (SearchOverlayRow) -> Unit,
    private val onRemoveHistory: (SearchOverlayRow.Site) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var rows: List<SearchOverlayRow> = emptyList()
    private val faviconSubscriptions = ConcurrentHashMap<String, Disposable>()

    fun submit(newRows: List<SearchOverlayRow>) {
        val oldRows = rows
        if (oldRows == newRows) return
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = oldRows.size
            override fun getNewListSize() = newRows.size
            override fun areItemsTheSame(oldPos: Int, newPos: Int) = oldRows[oldPos].id == newRows[newPos].id
            override fun areContentsTheSame(oldPos: Int, newPos: Int) = oldRows[oldPos] == newRows[newPos]
        })
        rows = newRows
        diff.dispatchUpdatesTo(this)
    }

    /** Cancel every in-flight favicon fetch. Called when the overlay closes. */
    fun cancelFaviconRequests() {
        faviconSubscriptions.values.forEach(Disposable::dispose)
        faviconSubscriptions.clear()
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        cancelFaviconRequests()
    }

    override fun getItemCount() = rows.size

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is SearchOverlayRow.Header) TYPE_HEADER else TYPE_ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(inflater.inflate(R.layout.search_overlay_group_header, parent, false))
        } else {
            RowHolder(inflater.inflate(R.layout.search_overlay_row, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val row = rows[position]
        when {
            holder is HeaderHolder && row is SearchOverlayRow.Header -> holder.bind(row)
            holder is RowHolder -> holder.bind(row)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        (holder as? RowHolder)?.cancelFaviconRequest()
        super.onViewRecycled(holder)
    }

    /** A group label: no icon, no fill button, not clickable. */
    class HeaderHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val label: TextView = view as TextView
        fun bind(row: SearchOverlayRow.Header) {
            label.text = row.title
        }
    }

    inner class RowHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val root: View = view.findViewById(R.id.search_overlay_row_root)
        private val favicon: apex.browser.view.ImageView = view.findViewById(R.id.search_overlay_row_favicon)
        private val icon: ImageView = view.findViewById(R.id.search_overlay_row_icon)
        private val title: TextView = view.findViewById(R.id.search_overlay_row_title)
        private val subtitle: TextView = view.findViewById(R.id.search_overlay_row_subtitle)
        private val fill: ImageView = view.findViewById(R.id.search_overlay_row_fill)

        private var boundUrl: String? = null

        fun cancelFaviconRequest() {
            boundUrl?.let { faviconSubscriptions.remove(it)?.dispose() }
        }

        fun bind(row: SearchOverlayRow) {
            val context = root.context

            title.text = highlight(row.title, row.highlightQuery)
            subtitle.text = row.subtitle
            root.setOnClickListener { onRowClick(row) }
            PremiumAnimations.attachListItemFeedback(root)
            fill.setOnClickListener { onFill(row) }

            root.setOnLongClickListener {
                if (row is SearchOverlayRow.Site && row.isHistory) {
                    onRemoveHistory(row)
                    true
                } else {
                    false
                }
            }

            boundUrl = null
            cancelFaviconRequest()

            when (row) {
                // Headers never reach RowHolder (they use HeaderHolder), but the
                // sealed hierarchy still needs the branch.
                is SearchOverlayRow.Header -> Unit
                is SearchOverlayRow.Action -> {
                    favicon.setImageDrawable(null)
                    favicon.visibility = View.GONE
                    icon.visibility = View.VISIBLE
                    icon.setImageResource(row.iconRes)
                }
                is SearchOverlayRow.Site -> {
                    val page = row.page
                    icon.visibility = View.GONE
                    favicon.visibility = View.VISIBLE
                    favicon.setImageResource(
                        when (page) {
                            is Bookmark.Entry -> R.drawable.ic_action_star
                            is HistoryEntry -> R.drawable.ic_history
                            else -> R.drawable.ic_webpage
                        }
                    )

                    // Tag guards against a late favicon landing on a recycled row.
                    boundUrl = page.url
                    faviconSubscriptions[page.url]?.dispose()
                    faviconSubscriptions[page.url] = faviconModel
                        .faviconForUrl(page.url, page.title, context.isDarkTheme())
                        .subscribeOn(networkScheduler)
                        .observeOn(mainScheduler)
                        .subscribeBy(
                            onSuccess = { bitmap ->
                                if (boundUrl == page.url) favicon.setImageForTheme(bitmap, context.isDarkTheme())
                            }
                        )
                }
            }
        }

        /** Tint the part of [text] that matches [query] with the mint highlight. */
        private fun highlight(text: String, query: String?): CharSequence {
            if (query.isNullOrEmpty()) return text
            val index = text.lowercase().indexOf(query.lowercase())
            if (index < 0) return text
            return SpannableString(text).apply {
                setSpan(
                    BackgroundColorSpan(MATCH_HIGHLIGHT),
                    index,
                    index + query.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
    }

    private companion object {
        /** Mint at ~30% — visible on any theme without shouting. */
        const val MATCH_HIGHLIGHT = 0x4D99FFCC.toInt()

        const val TYPE_ROW = 0
        const val TYPE_HEADER = 1
    }
}
