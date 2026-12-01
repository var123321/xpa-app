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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.Gravity
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.InputMethodManager
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import apex.browser.extensions.toast
import androidx.annotation.AttrRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import apex.browser.R
import apex.browser.database.Bookmark
import apex.browser.database.HistoryEntry
import apex.browser.database.WebPage
import apex.browser.database.bookmark.BookmarkRepository
import apex.browser.database.history.HistoryRepository
import apex.browser.di.HiltEntryPoint
import apex.browser.extensions.isDarkTheme
import apex.browser.favicon.FaviconModel
import apex.browser.search.engine.BaseSearchEngine
import apex.browser.search.engine.BingSearch
import apex.browser.search.engine.BraveSearch
import apex.browser.search.engine.CustomSearch
import apex.browser.search.engine.DuckSearch
import apex.browser.search.engine.GoogleSearch
import apex.browser.search.engine.PerplexitySearch
import apex.browser.settings.preferences.UserPreferences
import dagger.hilt.android.EntryPointAccessors
import io.reactivex.Single
import io.reactivex.disposables.CompositeDisposable
import io.reactivex.disposables.Disposable
import io.reactivex.rxkotlin.subscribeBy
import java.util.Locale

/**
 * Drives the full-screen search overlay (`search_overlay.xml`).
 *
 * The toolbar's `SearchView` is the ONLY search field. It stays at the BOTTOM of
 * the screen — directly above the keyboard — and the host pushes its text in
 * through [setQuery]. The overlay presents everything above the bar, stacked
 * bottom-anchored so the best match is always the row nearest the thumb:
 *
 *     [ results (max 6 rows) | empty state: current page, recent searches, sites ]
 *     [ engine chips ]
 *     [ the bar ]
 *
 * Suggestions are computed locally (bookmarks, history, recent searches) — no
 * network round-trip, so typing stays instant. Nothing on this screen shows
 * percent-encoded text: URLs are decoded for display, and a URL is never offered
 * as a search query.
 */
class SearchOverlayController(
    private val host: ViewGroup,
    /**
     * The floating toolbar pill. The overlay is inserted immediately *before* it so
     * the pill (and the address field inside it) stays on top, at the bottom of the
     * screen, for the whole time the overlay is up.
     */
    private val toolbar: View?,
    /**
     * The engine circle in the address bar. Shown while the overlay is up; tapping
     * it expands or collapses the engine chips row.
     */
    private val engineIcon: ImageView?,
    private val isIncognito: Boolean,
    /** Navigate to [value]; [engine] is the engine picked in the overlay, if any. */
    private val onNavigate: (value: String, engine: BaseSearchEngine?) -> Unit,
    /** Insert [value] into the field without opening it (↖ fill button, Edit). */
    private val onFill: (value: String) -> Unit,
    /** The overlay was dismissed without navigating (Cancel / BACK). */
    private val onDismiss: () -> Unit,
    /** An engine chip was picked; the host refreshes anything that follows the engine. */
    private val onEnginePicked: () -> Unit = {}
) {

    /** What the overlay knows about the page it was opened from, if any. */
    data class CurrentPage(val url: String, val title: String, val displayText: String)

    private val context: Context = host.context

    /**
     * Ink for text and glyphs sitting on the mint accent. Read from the resource
     * token rather than a local literal: the address bar's download pill and the
     * suggestion rows already use `@color/hatch_ink_on_mint`, and a second
     * hand-picked value drifted from it.
     */
    private val inkOnAccent: Int = ContextCompat.getColor(context, R.color.hatch_ink_on_mint)
    private val inflater = LayoutInflater.from(context)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val entryPoint: HiltEntryPoint =
        EntryPointAccessors.fromApplication(context.applicationContext, HiltEntryPoint::class.java)

    private val userPreferences: UserPreferences = entryPoint.userPreferences
    private val bookmarkRepository: BookmarkRepository = entryPoint.bookmarkRepository
    private val historyRepository: HistoryRepository = entryPoint.historyRepository
    private val searchEngineProvider: SearchEngineProvider = entryPoint.searchEngineProvider
    private val faviconModel: FaviconModel = entryPoint.faviconModel
    private val recentSearches = RecentSearches(context)

    private val root: View = inflater.inflate(R.layout.search_overlay, host, false)
    private val card: LinearLayout = root.findViewById(R.id.search_overlay_card)
    private val resultsView: RecyclerView = root.findViewById(R.id.search_overlay_results)
    /** The empty state is a vertical scroller: with the keyboard up its content can
     *  outgrow the space above the bar, and it must stay reachable rather than clip. */
    private val emptyState: ScrollView = root.findViewById(R.id.search_overlay_empty)

    private val pageCard: LinearLayout = root.findViewById(R.id.search_overlay_page_card)
    private val pageFavicon: apex.browser.view.ImageView = root.findViewById(R.id.search_overlay_page_favicon)
    private val pageTitle: TextView = root.findViewById(R.id.search_overlay_page_title)
    private val pageUrl: TextView = root.findViewById(R.id.search_overlay_page_url)
    private val pageActions: LinearLayout = root.findViewById(R.id.search_overlay_page_actions)
    private val pageCopy: TextView = root.findViewById(R.id.search_overlay_page_copy)
    private val pageShare: TextView = root.findViewById(R.id.search_overlay_page_share)
    private val pageEdit: TextView = root.findViewById(R.id.search_overlay_page_edit)

    private val recentSection: View = root.findViewById(R.id.search_overlay_recent_section)
    private val recentClear: TextView = root.findViewById(R.id.search_overlay_recent_clear)
    private val recentList: LinearLayout = root.findViewById(R.id.search_overlay_recent_list)

    private val sitesLabel: TextView = root.findViewById(R.id.search_overlay_sites_label)
    private val sitesGrid: GridLayout = root.findViewById(R.id.search_overlay_sites)

    /** Mint tag in the header, showing the engine that will run the search. */
    private val titleTag: TextView = root.findViewById(R.id.search_overlay_title_tag)

    private val enginesBar: HorizontalScrollView = root.findViewById(R.id.search_overlay_engines)
    private val enginesContainer: LinearLayout = root.findViewById(R.id.search_overlay_engines_container)

    private val adapter = SearchOverlayAdapter(
        faviconModel = faviconModel,
        networkScheduler = entryPoint.networkScheduler(),
        mainScheduler = entryPoint.mainScheduler(),
        onRowClick = ::onRowClicked,
        onFill = ::fillRow,
        onRemoveHistory = ::removeFromHistory
    )

    private val subscriptions = CompositeDisposable()
    private val gridSubscriptions = CompositeDisposable()

    /** Every engine the app supports, in preference-index order. */
    private val engines: List<BaseSearchEngine> by lazy {
        searchEngineProvider.provideAllSearchEngines()
    }

    /**
     * The engines offered as chips on the search screen: a short, curated
     * quick-switcher — Google, DuckDuckGo, Brave, Bing and an AI answer engine
     * (Perplexity) — not the full catalogue. Settings still lists every engine;
     * this row is for switching mid-search, so it stays short enough to read at a
     * glance without scrolling.
     *
     * Selected by class rather than by name so it keeps working if an engine's title
     * is reworded, and every entry here is a provider engine, so [pickEngine] can keep
     * persisting the choice by preference index.
     */
    private val chipEngines: List<BaseSearchEngine> by lazy {
        listOf(
            GoogleSearch::class.java,
            DuckSearch::class.java,
            BraveSearch::class.java,
            BingSearch::class.java,
            PerplexitySearch::class.java
        ).mapNotNull { type -> engines.firstOrNull(type::isInstance) }
    }

    /** Engine picked in the overlay; null means "use the global preference". */
    private var pickedEngine: BaseSearchEngine? = null

    private var currentPage: CurrentPage? = null
    private var bookmarks: List<Bookmark.Entry> = emptyList()

    /** True while the overlay is on screen. */
    var isShowing: Boolean = false
        private set

    /**
     * True while the soft keyboard is actually visible above the overlay.
     *
     * Tracked from the IME window inset rather than
     * `InputMethodManager.isAcceptingText()`: the toolbar's field keeps focus after
     * the keyboard is dismissed, so `isAcceptingText()` stays true and BACK would
     * keep re-issuing "hide keyboard" forever, leaving the overlay undismissable.
     */
    var isKeyboardVisible: Boolean = false
        private set

    /** Toolbar visibility to put back on [hide], captured when [show] ran. */
    private var toolbarRestoreVisibility: Int? = null

    /** The live query, pushed in by the host from the toolbar address field. */
    private var queryText: String = ""

    /** The live query the results are built from. */
    val query: String get() = queryText

    /**
     * The recent searches as they were before the last Clear, or null when no undo is
     * pending. Held here rather than in the preference store so backing out of the
     * search screen simply forgets it.
     */
    private var clearedRecents: List<String>? = null

    /** One [refresh] in flight, so rapid typing only ever runs the latest text. */
    private val debounce = Runnable { refresh(queryText) }

    private var engineIconDisposable: Disposable? = null

    /** Recomputes the chips' clearance and the keyboard flag on every layout pass. */
    private var iInsetsLayoutListener: ViewTreeObserver.OnGlobalLayoutListener? = null

    init {
        // The overlay lives in the activity's own view tree (not a separate window).
        // Inserted immediately before the toolbar it renders *below* the floating pill,
        // which keeps the address field — the only search field — visible at the bottom.
        val index = host.indexOfChild(toolbar!!).coerceAtLeast(0)
        host.addView(root, index)
        root.visibility = View.GONE

        resultsView.layoutManager = LinearLayoutManager(context).apply { stackFromEnd = true }
        // Newest rows pin to the bottom (see submitRows) — also start the scroll there.
        resultsView.scrollToPosition(0)
        resultsView.adapter = adapter
        // Rows share one card, separated by hair lines instead of gaps (spec §5).
        resultsView.addItemDecoration(SuggestionDivider())

        pageCopy.setOnClickListener { copyCurrentPage() }
        pageShare.setOnClickListener { shareCurrentPage() }
        pageEdit.setOnClickListener { editCurrentPage() }
        recentClear.setOnClickListener { toggleClearRecents() }
        engineIcon?.setOnClickListener { toggleEngines() }

        refreshEngineChips()
        applyWindowInsets()
    }

    /**
     * Keep the chips row immediately above the toolbar pill, and track the keyboard.
     *
     * The overlay is added from code, so the activity's inset handling never sees it —
     * and that handling consumes the insets at the binding root anyway, which means an
     * `setOnApplyWindowInsetsListener` here would only ever observe zeroed values (which
     * is why `isKeyboardVisible` used to stay false and the two-stage BACK never got past
     * its first stage). Read the real state from the layout pass instead:
     *
     *  - the keyboard is up iff the root window currently reports an IME inset;
     *  - the gap to leave under the card is measured as the distance from the card's
     *    bottom to the pill's top. The activity already lifts the whole root above the
     *    keyboard and gives the pill whatever margin the navigation bar needs, so
     *    measuring the gap directly keeps the chips against the bar in every case
     *    (keyboard up, gesture bar, 3-button bar, hidden toolbar).
     */
    private fun applyWindowInsets() {
        val basePadding = card.paddingBottom
        val basePaddingTop = card.paddingTop
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            isKeyboardVisible =
                ViewCompat.getRootWindowInsets(root)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            // The activity root only pads horizontally and for the IME, so our header
            // must lift itself clear of the status bar (and punch-hole cutout).
            val topInset = ViewCompat.getRootWindowInsets(root)
                ?.getInsets(WindowInsetsCompat.Type.systemBars())?.top ?: 0
            val pill = toolbar
            val reserved = if (pill != null && pill.visibility == View.VISIBLE) {
                (root.bottom - pill.top).coerceAtLeast(0)
            } else {
                0
            }
            card.updatePadding(top = basePaddingTop + topInset, bottom = basePadding + reserved)
        }
        iInsetsLayoutListener = listener
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        ViewCompat.requestApplyInsets(root)
    }

    // ── public API ────────────────────────────────────────────────────────────

    /**
     * Show the overlay with [initialQuery] as the live query. The address field
     * keeps focus and the keyboard (it owns both); the overlay only presents what
     * matches. [page] describes the page the overlay was opened from, if any.
     */
    fun show(initialQuery: String, page: CurrentPage?) {
        isShowing = true
        root.visibility = View.VISIBLE
        // The toolbar stays visible on purpose, but remember its visibility so a
        // "hide tool bar after" timeout that had already hidden it is not undone.
        if (toolbarRestoreVisibility == null) {
            toolbarRestoreVisibility = toolbar?.visibility
        }

        currentPage = page
        pickedEngine = null
        queryText = initialQuery
        // A fresh visit to the search screen drops any pending Clear undo.
        clearedRecents = null

        refreshEngineChips()
        loadEngineIcon(currentEngine())
        loadBookmarks()
        refreshEmptyState()
        refresh(initialQuery)

        // Premium entrance: card fades and slides up with spring physics;
        // engine chips stagger in for a orchestrated feel.
        card.translationY = context.resources.displayMetrics.density * 16f
        card.alpha = 0f
        card.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(280)
            .setInterpolator(apex.browser.animation.SpringInterpolators.GENTLE)
            .start()

        // Stagger the header elements for a cascading reveal
        root.findViewById<View>(R.id.search_overlay_header)?.let { h ->
            h.translationY = -8f
            h.alpha = 0f
            h.animate()
                .translationY(0f)
                .alpha(1f)
                .setStartDelay(60)
                .setDuration(240)
                .setInterpolator(apex.browser.animation.SpringInterpolators.GENTLE)
                .start()
        }

        // Stagger engine chips
        enginesContainer.let { container ->
            for (i in 0 until container.childCount) {
                val child = container.getChildAt(i)
                child.scaleX = 0.85f
                child.scaleY = 0.85f
                child.alpha = 0f
                child.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setStartDelay(80 + i * 40L)
                    .setDuration(220)
                    .setInterpolator(apex.browser.animation.SpringInterpolators.STANDARD)
                    .start()
            }
        }
    }

    /** Hide the overlay with a smooth exit animation before going GONE. */
    fun hide() {
        if (!isShowing) return
        isShowing = false
        mainHandler.removeCallbacks(debounce)
        toolbarRestoreVisibility?.let { toolbar?.visibility = it }
        toolbarRestoreVisibility = null
        hideKeyboard()

        // Premium exit: fade and slide down, then set GONE
        card.animate()
            .translationY(context.resources.displayMetrics.density * 12f)
            .alpha(0f)
            .setDuration(200)
            .setInterpolator(apex.browser.animation.SpringInterpolators.SNAPPY)
            .withEndAction {
                root.visibility = View.GONE
                card.alpha = 1f
                card.translationY = 0f
            }
            .start()

        subscriptions.clear()
        gridSubscriptions.clear()
        engineIconDisposable?.dispose()
        adapter.cancelFaviconRequests()
    }

    /** Detach the overlay and drop every pending request. Call from the host's onDestroy. */
    fun release() {
        subscriptions.clear()
        gridSubscriptions.clear()
        adapter.cancelFaviconRequests()
        iInsetsLayoutListener?.let { root.viewTreeObserver.removeOnGlobalLayoutListener(it) }
        iInsetsLayoutListener = null
        (root.parent as? ViewGroup)?.removeView(root)
    }

    /**
     * Push the address field's text into the overlay and rebuild the result list.
     * Called by the host on every change of the toolbar [apex.browser.view.SearchView].
     * Debounced by 50ms so fast typing never queues overlapping rebuilds.
     */
    fun setQuery(text: String) {
        queryText = text
        if (!isShowing) return
        mainHandler.removeCallbacks(debounce)
        mainHandler.postDelayed(debounce, DEBOUNCE_MS)
    }

    /** Show or hide the engine chips row (toggled by the engine circle in the bar). */
    fun toggleEngines() {
        enginesBar.visibility =
            if (enginesBar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    // ── navigation ────────────────────────────────────────────────────────────

    private fun onRowClicked(row: SearchOverlayRow) {
        when (row) {
            is SearchOverlayRow.Action -> navigate(row.value, usePickedEngine = row.runAsSearch)
            is SearchOverlayRow.Site -> navigate(row.page.url, usePickedEngine = false)
            // A group label has no action of its own.
            is SearchOverlayRow.Header -> Unit
        }
    }

    private fun fillRow(row: SearchOverlayRow) {
        onFill(row.fillValue)
    }

    private fun removeFromHistory(row: SearchOverlayRow.Site) {
        subscriptions.add(
            historyRepository.deleteHistoryEntry(row.page.url)
                .subscribeOn(entryPoint.networkScheduler())
                .observeOn(entryPoint.mainScheduler())
                .subscribeBy { refresh(queryText) }
        )
    }

    private fun navigate(value: String, usePickedEngine: Boolean) {
        // Pass an engine ONLY when the user explicitly picked one this session.
        // Otherwise stay null so the host keeps its "an unmodified URL reloads instead
        // of searching" rule. An explicit pick is a deliberate engine change, so the
        // query must run even while the field still reads as the current page URL —
        // that was the "I picked Brave and it still searched Google" bug.
        val engine = if (usePickedEngine) pickedEngine else null
        hide()
        onNavigate(value, engine)
    }

    // ── engines ───────────────────────────────────────────────────────────────

    private fun engineTitle(engine: BaseSearchEngine?): String = when {
        engine == null || engine is CustomSearch -> context.getString(R.string.search_overlay_engine_custom)
        else -> context.getString(engine.titleRes)
    }

    private fun currentEngine(): BaseSearchEngine? = engines.getOrNull(userPreferences.searchChoice)

    private fun pickEngine(engine: BaseSearchEngine) {
        pickedEngine = engine
        // The selected engine is saved and remembered (spec §7).
        userPreferences.searchChoice = searchEngineProvider.mapSearchEngineToPreferenceIndex(engine)
        refreshEngineChips()
        loadEngineIcon(engine)
        refresh(queryText)
        // Typed suggestions follow the engine: let the host re-pick its
        // suggestions repository now that the engine preference is persisted.
        onEnginePicked()
    }

    private fun refreshEngineChips() {
        // Header tag always shows the engine that will run the search.
        titleTag.text = engineTitle(pickedEngine ?: currentEngine())
        enginesContainer.removeAllViews()
        val density = context.resources.displayMetrics.density
        val ink = themeColor(R.attr.settingsTitleColor)
        val card = themeColor(R.attr.settingsCard)
        val tile = themeColor(R.attr.settingsTile)
        val stroke = themeColor(R.attr.settingsStroke)
        val bg = themeColor(android.R.attr.colorBackground)
        val accent = ContextCompat.getColor(context, R.color.tab_primary)
        val softAccent = ColorUtils.blendARGB(card, accent, 0.12f)
        val selectedIconBorder = ColorUtils.setAlphaComponent(inkOnAccent, 0x24)
        val unselectedIconBorder = ColorUtils.setAlphaComponent(stroke, 0xCC)
        val chipFace = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)

        if (isIncognito) {
            // Lilac chip marking a private session; nothing is saved in this mode.
            // Text on accents is always dark ink (spec §9), in every theme.
            enginesContainer.addView(TextView(context).apply {
                text = context.getString(R.string.search_overlay_private)
                textSize = 13f
                setTypeface(chipFace, android.graphics.Typeface.BOLD)
                setTextColor(inkOnAccent)
                background = chipStateBackground(
                    restFill = HATCH_LILAC,
                    restBorder = selectedIconBorder,
                    focusFill = accent,
                    focusBorder = selectedIconBorder,
                    pressFill = tile,
                    pressBorder = stroke
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    (42 * density).toInt()
                ).apply { marginEnd = (10 * density).toInt() }
                gravity = Gravity.CENTER
                setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
            })
        }

        chipEngines.forEach { engine ->
            val selected = engineTitle(engine) == engineTitle(pickedEngine ?: currentEngine())
            val restFill = if (selected) accent else card
            val restBorder = if (selected) selectedIconBorder else stroke
            val textColor = if (selected) inkOnAccent else ink
            enginesContainer.addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                // Selected chips use the app's mint accent instead of a heavy black
                // pill. Rest/focus/press states stay theme-derived so light/dark mode
                // remain readable, and TV users keep an obvious focus target.
                background = chipStateBackground(
                    restFill = restFill,
                    restBorder = restBorder,
                    focusFill = accent,
                    focusBorder = selectedIconBorder,
                    pressFill = tile,
                    pressBorder = stroke
                )
                elevation = if (selected) 2.5f * density else 0.75f * density
                val ripple = TypedValue()
                if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
                    foreground = ContextCompat.getDrawable(context, ripple.resourceId)
                }
                setPadding((8 * density).toInt(), 0, (16 * density).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    (44 * density).toInt()
                ).apply { marginEnd = (10 * density).toInt() }

                // The engine's favicon sits in a small soft tile; that gives every
                // chip the same visual weight even when favicons have different shapes.
                val iconTile = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        (28 * density).toInt(),
                        (28 * density).toInt()
                    ).apply { marginEnd = (8 * density).toInt() }
                    background = chipIconBackground(
                        fill = if (selected) bg else softAccent,
                        border = if (selected) selectedIconBorder else unselectedIconBorder
                    )
                    val bitmap = assetBitmap(engine.iconUrl)
                    if (bitmap == null) {
                        visibility = View.GONE
                    } else {
                        addView(ImageView(context).apply {
                            setImageBitmap(bitmap)
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = FrameLayout.LayoutParams(
                                (18 * density).toInt(),
                                (18 * density).toInt(),
                                Gravity.CENTER
                            )
                        })
                    }
                }
                addView(iconTile)

                addView(TextView(context).apply {
                    text = engineTitle(engine)
                    textSize = 14f
                    setTypeface(chipFace, android.graphics.Typeface.BOLD)
                    maxLines = 1
                    includeFontPadding = false
                    setTextColor(textColor)
                })

                setOnClickListener { pickEngine(engine) }
            })
        }
    }

    /** A fully-rounded chip: [fill] colour, with an optional 1dp [border]. */
    private fun chipBackground(fill: Int, border: Int?): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = 999f * context.resources.displayMetrics.density
            setColor(fill)
            border?.let { setStroke(1, it) }
        }

    /** Small rounded tile behind an engine favicon, used inside engine chips. */
    private fun chipIconBackground(fill: Int, border: Int?): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = 10f * context.resources.displayMetrics.density
            setColor(fill)
            border?.let { setStroke(1, it) }
        }

    /**
     * A chip's background with explicit rest/focus/press states. The same state
     * model is used for touch, D-pad and keyboard so active chips feel consistent
     * across phone and TV.
     */
    private fun chipStateBackground(
        restFill: Int,
        restBorder: Int?,
        focusFill: Int,
        focusBorder: Int?,
        pressFill: Int,
        pressBorder: Int?
    ): Drawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), chipBackground(focusFill, focusBorder))
        addState(intArrayOf(android.R.attr.state_pressed), chipBackground(pressFill, pressBorder))
        addState(intArrayOf(), chipBackground(restFill, restBorder))
    }

    /**
     * Decode a small bundled engine icon (`file:///android_asset/...`). Returns
     * null for anything that is not a bundled asset or fails to decode, so chips
     * degrade to text-only instead of crashing.
     */
    private fun assetBitmap(iconUrl: String): Bitmap? = try {
        val assetPath = iconUrl.removePrefix("file:///android_asset/")
        if (assetPath == iconUrl) {
            null
        } else {
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        }
    } catch (_: Exception) {
        null
    }

    /** Resolve a theme attribute to a colour so dark mode stays readable. */
    private fun themeColor(@AttrRes attr: Int): Int {
        val value = TypedValue()
        if (!context.theme.resolveAttribute(attr, value, true)) {
            return ContextCompat.getColor(context, R.color.hatch_ink)
        }
        return if (value.resourceId != 0) {
            ContextCompat.getColor(context, value.resourceId)
        } else {
            value.data
        }
    }

    /** Show [engine]'s favicon in the address-bar circle. */
    private fun loadEngineIcon(engine: BaseSearchEngine?) {
        val target = engineIcon ?: return
        if (engine == null) return
        val assetPath = engine.iconUrl.removePrefix("file:///android_asset/")
        if (assetPath == engine.iconUrl) return
        engineIconDisposable?.dispose()
        engineIconDisposable = Single.fromCallable {
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        }
            .subscribeOn(entryPoint.networkScheduler())
            .observeOn(entryPoint.mainScheduler())
            .subscribeBy(
                onSuccess = { bitmap -> if (isShowing) target.setImageBitmap(bitmap) },
                onError = { /* keep the previous icon */ }
            )
    }

    // ── empty state ───────────────────────────────────────────────────────────

    private fun loadBookmarks() {
        subscriptions.add(
            bookmarkRepository.getAllBookmarksSorted()
                .onErrorReturnItem(emptyList())
                .subscribeOn(entryPoint.networkScheduler())
                .observeOn(entryPoint.mainScheduler())
                .subscribeBy { entries ->
                    bookmarks = entries.filterIsInstance<Bookmark.Entry>().filter { it.url.isNotBlank() }
                    refreshEmptyState()
                }
        )
    }

    private fun refreshEmptyState() {
        val page = currentPage
        val fromWebPage = page != null

        // Current page card: only when opened from a web page.
        pageCard.visibility = if (fromWebPage) View.VISIBLE else View.GONE
        pageActions.visibility = if (fromWebPage) View.VISIBLE else View.GONE
        if (page != null) {
            pageTitle.text = page.title.ifBlank { page.displayText }
            pageUrl.text = shortUrl(page.url)
            pageFavicon.setImageResource(R.drawable.ic_webpage)
            loadPageFavicon(page)
        }

        // Recent searches: a vertical list of up to MAX_RECENT_SHOWN rows; none in
        // incognito (nothing is saved). While an undo is pending the section stays up
        // even with an empty list — it carries the Undo button, so hiding it would make
        // the undo unreachable.
        val recents = if (isIncognito) emptyList() else recentSearches.all().take(MAX_RECENT_SHOWN)
        val undoPending = clearedRecents != null
        recentClear.text = context.getString(
            if (undoPending) R.string.search_overlay_undo else R.string.search_overlay_clear
        )
        recentSection.visibility =
            if (recents.isEmpty() && !undoPending) View.GONE else View.VISIBLE
        recentList.visibility = if (recents.isEmpty()) View.GONE else View.VISIBLE
        buildRecentList(recents)

        // Your sites: the first 8 bookmarks in a 4-column grid.
        val sites = bookmarks.take(8)
        sitesLabel.visibility = if (sites.isEmpty()) View.GONE else View.VISIBLE
        sitesGrid.visibility = sitesLabel.visibility
        buildSitesGrid(sites)
    }

    /**
     * Clear the recent searches, then offer Undo (spec §6). One step only: while an
     * undo is pending the button reads "Undo" and puts the exact previous list back.
     */
    private fun toggleClearRecents() {
        val pending = clearedRecents
        if (pending == null) {
            clearedRecents = recentSearches.all()
            recentSearches.clear()
        } else {
            recentSearches.restore(pending)
            clearedRecents = null
        }
        refreshEmptyState()
    }

    /**
     * Build the recent searches as a vertical list of rows inside one card (spec §6).
     *
     * Each row is a clock glyph tile plus the query, separated by a hair line
     * indented to the text — the same row language as the suggestion card, so the
     * two screens read as one design. Tapping a row runs that search again. The
     * list is not a scroller of its own: it scrolls with the empty state above the
     * bar, which keeps a single, predictable vertical scroll on this screen.
     */
    private fun buildRecentList(recents: List<String>) {
        recentList.removeAllViews()
        val density = context.resources.displayMetrics.density
        val ink = themeColor(R.attr.settingsTitleColor)
        val line = themeColor(R.attr.settingsStroke)
        val glyphTint = ColorUtils.setAlphaComponent(
            themeColor(R.attr.settingsSummaryColor), 0xCC
        )
        recents.forEachIndexed { index, query ->
            // Hair line between rows, indented past the glyph tile like the
            // suggestion card's dividers.
            if (index > 0) {
                recentList.addView(View(context).apply {
                    setBackgroundColor(line)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        density.toInt().coerceAtLeast(1)
                    ).apply {
                        marginStart = (54 * density).toInt()
                        marginEnd = (10 * density).toInt()
                    }
                })
            }

            recentList.addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                // Transparent at rest, mint on D-pad focus, theme tile while pressed.
                background = ContextCompat.getDrawable(context, R.drawable.bg_search_row_item)
                setPaddingRelative((10 * density).toInt(), 0, (10 * density).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (48 * density).toInt()
                )
                // Tap = search again.
                setOnClickListener { navigate(query, usePickedEngine = true) }

                // Clock tile marks it as a recent search (spec §6).
                addView(android.widget.FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        (32 * density).toInt(),
                        (32 * density).toInt()
                    )
                    background = ContextCompat.getDrawable(context, R.drawable.bg_search_icon_tile)
                    addView(ImageView(context).apply {
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            (16 * density).toInt(),
                            (16 * density).toInt(),
                            Gravity.CENTER
                        )
                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                        contentDescription = null
                        val clock = ContextCompat.getDrawable(context, R.drawable.ic_history)?.mutate()
                        clock?.setTint(glyphTint)
                        setImageDrawable(clock)
                    })
                })

                addView(TextView(context).apply {
                    text = query
                    textSize = 14f
                    typeface = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(ink)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply { marginStart = (12 * density).toInt() }
                })
            })
        }
    }

    private fun buildSitesGrid(sites: List<Bookmark.Entry>) {
        sitesGrid.removeAllViews()
        gridSubscriptions.clear()
        val density = context.resources.displayMetrics.density
        sites.forEach { entry ->
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
                // Rounded focus/press highlight (same mint-on-focus language as the
                // suggestion rows) so D-pad users can see where they are on TV.
                background = ContextCompat.getDrawable(context, R.drawable.bg_search_site_cell)
                setPadding((4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt(), (6 * density).toInt())
                layoutParams = GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f)
                ).apply { width = 0 }
                setOnClickListener { navigate(entry.url, usePickedEngine = false) }
            }

            val tile = android.widget.FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (48 * density).toInt(),
                    (48 * density).toInt()
                )
                background = context.getDrawable(R.drawable.hatch_favicon_box)
                val icon = apex.browser.view.ImageView(context).apply {
                    layoutParams = android.widget.FrameLayout.LayoutParams(
                        (28 * density).toInt(),
                        (28 * density).toInt(),
                        Gravity.CENTER
                    )
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setImageResource(R.drawable.ic_action_star)
                }
                addView(icon)
                gridSubscriptions.add(
                    faviconModel
                        .faviconForUrl(entry.url, entry.title, context.isDarkTheme())
                        .subscribeOn(entryPoint.networkScheduler())
                        .observeOn(entryPoint.mainScheduler())
                        .subscribeBy(onSuccess = { bitmap -> icon.setImageBitmap(bitmap) })
                )
            }
            cell.addView(tile)

            cell.addView(TextView(context).apply {
                text = shortName(entry.title, entry.url)
                textSize = 11f
                typeface = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setTextColor(themeColor(R.attr.settingsTitleColor))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (4 * density).toInt() }
            })

            sitesGrid.addView(cell)
        }
    }

    // ── current page actions ──────────────────────────────────────────────────

    private fun copyCurrentPage() {
        val page = currentPage ?: return
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        manager.setPrimaryClip(ClipData.newPlainText(null, page.url))
        context.toast(R.string.search_overlay_link_copied)
    }

    private fun shareCurrentPage() {
        val page = currentPage ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, page.url)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    /** "Edit" puts the cursor at the end of the decoded URL so typing replaces it. */
    private fun editCurrentPage() {
        val page = currentPage ?: return
        onFill(page.displayText)
    }

    // ── results ───────────────────────────────────────────────────────────────

    private fun refresh(rawQuery: String) {
        val query = rawQuery.trim()
        val unchangedCurrentUrl = currentPage != null && query == currentPage?.displayText

        if (query.isEmpty() || unchangedCurrentUrl) {
            subscriptions.clear()
            adapter.submit(emptyList())
            showEmpty(true)
            return
        }

        showEmpty(false)
        subscriptions.clear()
        subscriptions.add(
            Single.zip(
                bookmarkRepository.getAllBookmarksSorted().onErrorReturnItem(emptyList()),
                historyRepository.findHistoryEntriesContaining(query).onErrorReturnItem(emptyList())
            ) { allBookmarks, history ->
                buildRows(query, allBookmarks.filterIsInstance<Bookmark.Entry>(), history)
            }
                .subscribeOn(entryPoint.networkScheduler())
                .observeOn(entryPoint.mainScheduler())
                .subscribeBy(onSuccess = ::submitRows)
        )
    }

    /**
     * Display [rows] with the best match nearest the bar (spec §5).
     *
     * The list is laid out BOTTOM-UP ([LinearLayoutManager.setStackFromEnd]), and a
     * bottom-up list renders index 0 at the BOTTOM — so the natural list order already
     * achieves the spec, no reversal here. The card also shrinks to hug its rows: with
     * a full-height RecyclerView that pins to the TOP instead, leaving rows floating
     * far from the bar with dead space below. WRAP_CONTENT keeps the card tight against
     * the stacked content, and gravity bottom keeps it anchored above the chips when
     * there are rows to spare.
     */
    private fun submitRows(rows: List<SearchOverlayRow>) {
        // The list is a child of this FrameLayout; its parent is itself weighted in a LinearLayout.
        // Keep the parent's LinearLayout.LayoutParams and position only the list within the frame.
        resultsView.updateLayoutParams<android.widget.FrameLayout.LayoutParams> {
            height = ViewGroup.LayoutParams.WRAP_CONTENT
            gravity = Gravity.BOTTOM
        }
        adapter.submit(rows)
    }

    /**
     * Row order (spec §5): best match nearest the bar — the adapter's list is laid
     * out bottom-up via stackFromEnd, so index 0 ends up closest to the field.
     */
    private fun buildRows(
        query: String,
        allBookmarks: List<Bookmark.Entry>,
        history: List<HistoryEntry>
    ): List<SearchOverlayRow> {
        val lower = query.lowercase(Locale.getDefault())
        val isUrl = AddressInput.looksLikeUrl(query)
        val engineName = engineTitle(pickedEngine ?: currentEngine())
        val raw = mutableListOf<SearchOverlayRow>()

        // One action per destination: a recent search equal to the query is the very
        // same action as the query row, so it is dropped rather than shown twice.
        val actionValues = mutableSetOf<String>()
        val shownPages = mutableSetOf<String>()

        // 1. Open website — only when the input is a URL. A URL is never a search.
        if (isUrl) {
            raw += SearchOverlayRow.Header(
                GROUP_OPEN, context.getString(R.string.search_overlay_group_open)
            )
            raw += SearchOverlayRow.Action(
                id = "goto:$query",
                title = query,
                subtitle = context.getString(R.string.search_overlay_open_website_subtitle),
                fillValue = query,
                value = query,
                iconRes = R.drawable.ic_webpage,
                runAsSearch = false
            )
            actionValues += lower
        } else {
            // 2. Search the web — only when the input is NOT a URL. No quotes, ever.
            raw += SearchOverlayRow.Header(
                GROUP_SEARCH, context.getString(R.string.search_overlay_group_search)
            )
            raw += SearchOverlayRow.Action(
                id = "search:$query",
                title = query,
                subtitle = context.getString(R.string.search_overlay_search_with, engineName),
                fillValue = query,
                value = query,
                iconRes = R.drawable.ic_find,
                runAsSearch = true
            )
            actionValues += lower
        }

        // 3. Saved sites (bookmarks) matching name or domain, max 2.
        val saved = allBookmarks
            .filter { entry -> "${entry.title} ${entry.url}".lowercase(Locale.getDefault()).contains(lower) }
            .filter { entry -> shownPages.add(AddressInput.historyKey(entry.url)) }
            .take(2)
        if (saved.isNotEmpty()) {
            raw += SearchOverlayRow.Header(
                GROUP_SAVED, context.getString(R.string.search_overlay_group_saved)
            )
            saved.forEach { entry ->
                raw += SearchOverlayRow.Site(
                    page = entry,
                    isHistory = false,
                    title = entry.title.ifBlank { shortUrl(entry.url) },
                    subtitle = hostOf(entry.url),
                    highlightQuery = query
                )
            }
        }

        // 4. History matches, max 3 — skipping bad entries and already-shown pages.
        val hist = history
            .filter { entry -> !isBadHistoryEntry(entry) }
            .filter { entry -> shownPages.add(AddressInput.historyKey(entry.url)) }
            .take(3)
        if (hist.isNotEmpty()) {
            raw += SearchOverlayRow.Header(
                GROUP_HISTORY, context.getString(R.string.search_overlay_group_history)
            )
            hist.forEach { entry ->
                raw += SearchOverlayRow.Site(
                    page = entry,
                    isHistory = true,
                    title = entry.title.ifBlank { shortUrl(entry.url) },
                    subtitle = shortUrl(entry.url),
                    highlightQuery = query
                )
            }
        }

        // 5. Recent searches, max 2. None in incognito, and never a repeat of the
        //    query row above (same text means the same action).
        if (!isIncognito) {
            val recents = recentSearches.all()
                .filter { it.lowercase(Locale.getDefault()).contains(lower) }
                .filter { actionValues.add(it.lowercase(Locale.getDefault())) }
                .take(2)
            if (recents.isNotEmpty()) {
                raw += SearchOverlayRow.Header(
                    GROUP_RECENT, context.getString(R.string.search_overlay_section_recent)
                )
                recents.forEach { recent ->
                    raw += SearchOverlayRow.Action(
                        id = "recent:$recent",
                        title = recent,
                        subtitle = context.getString(R.string.search_overlay_section_recent),
                        fillValue = recent,
                        value = recent,
                        iconRes = R.drawable.ic_history,
                        runAsSearch = true
                    )
                }
            }
        }

        // Keep a header only when its group contributes a row, and cap content rows:
        // headers are chrome, not results.
        val out = mutableListOf<SearchOverlayRow>()
        var pending: SearchOverlayRow.Header? = null
        var count = 0
        for (row in raw) {
            if (row is SearchOverlayRow.Header) {
                pending = row
                continue
            }
            if (count >= MAX_ROWS) break
            pending?.let { out += it; pending = null }
            out += row
            count++
        }
        return out
    }

    private fun showEmpty(empty: Boolean) {
        val show = empty
        val hide = !empty
        val viewToShow = if (show) emptyState else resultsView
        val viewToHide = if (show) resultsView else emptyState

        // If the view to show is already visible, nothing to do
        if (viewToShow.visibility == View.VISIBLE && viewToHide.visibility != View.VISIBLE) return

        // Crossfade with subtle slide for premium feel
        viewToShow.alpha = 0f
        viewToShow.translationY = if (show) 12f else 8f
        viewToShow.visibility = View.VISIBLE

        viewToShow.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(200)
            .setInterpolator(apex.browser.animation.SpringInterpolators.GENTLE)
            .start()

        viewToHide.animate()
            .alpha(0f)
            .translationY(if (show) -6f else 6f)
            .setDuration(160)
            .setInterpolator(apex.browser.animation.SpringInterpolators.SNAPPY)
            .withEndAction {
                viewToHide.visibility = View.GONE
                viewToHide.translationY = 0f
            }
            .start()

        if (empty) refreshEmptyState()
    }

    // ── small helpers ─────────────────────────────────────────────────────────

    private fun loadPageFavicon(page: CurrentPage) {
        gridSubscriptions.add(
            faviconModel
                .faviconForUrl(page.url, page.title, context.isDarkTheme())
                .subscribeOn(entryPoint.networkScheduler())
                .observeOn(entryPoint.mainScheduler())
                .subscribeBy(onSuccess = { bitmap -> pageFavicon.setImageBitmap(bitmap) })
        )
    }

    /** `example.com/a/b?x=1` — the URL shown under titles, never percent-encoded. */
    private fun shortUrl(url: String): String {
        val decoded = AddressInput.decodeForDisplay(url)
        return decoded.removePrefix("https://").removePrefix("http://")
    }

    private fun hostOf(url: String): String =
        Uri.parse(url).host?.removePrefix("www.") ?: shortUrl(url)

    private fun shortName(title: String, url: String): String {
        val clean = title.replace(Regex("\\s*[|—–:].*$"), "").trim()
        if (clean.isNotEmpty() && clean.length <= 18) return clean
        return hostOf(url).substringBefore('.')
    }

    /**
     * Legacy bad entries (spec §8): old rows saved a quoted, sometimes percent-
     * encoded URL as a "search". They are cleaned from the database on write too;
     * this keeps the survivors out of the suggestions.
     */
    private fun isBadHistoryEntry(entry: HistoryEntry): Boolean {
        val quoted = entry.title.startsWith("Search \"") || entry.title.startsWith("Search “")
        val encodedQuotes = entry.url.contains("%E2%80%9C") || entry.url.contains("%E2%80%9D")
        val blank = entry.url.isBlank() || entry.url == "about:blank"
        return quoted || encodedQuotes || blank
    }

    /** Dismiss the soft keyboard, keeping the overlay open (BACK stage 1). */
    fun hideKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val token = toolbar?.windowToken ?: root.windowToken
        imm?.hideSoftInputFromWindow(token, 0)
        isKeyboardVisible = false
    }

    /** Hair line between suggestion rows inside the grouped card. */
    private inner class SuggestionDivider : RecyclerView.ItemDecoration() {
        private val paint = Paint()
        private val density = context.resources.displayMetrics.density

        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            if (parent.getChildAdapterPosition(view) > 0) {
                outRect.top = density.toInt().coerceAtLeast(1)
            }
        }

        override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            paint.color = themeColor(R.attr.settingsStroke)
            // The line starts after the 36dp icon tile, like the mock's dividers.
            val left = parent.paddingLeft + (52 * density).toInt()
            val right = parent.width - parent.paddingRight
            val height = density.coerceAtLeast(1f)
            for (i in 0 until parent.childCount - 1) {
                val bottom = parent.getChildAt(i).bottom + outRectTop()
                c.drawRect(left.toFloat(), bottom.toFloat(), right.toFloat(), bottom + height, paint)
            }
        }

        private fun outRectTop() = density.toInt().coerceAtLeast(1)
    }

    private companion object {
        /** Local-only suggestions: a frame of debounce is enough, no network lag. */
        const val DEBOUNCE_MS = 50L

        /** The suggestion card holds at most six *content* rows (spec §5); group
         *  headers are chrome and do not count against it. */
        const val MAX_ROWS = 6

        /** How many recent searches the empty state lists (spec §6). The list is
         *  vertical and scrolls with the empty state, so it can afford to be longer
         *  than the old chip row. */
        const val MAX_RECENT_SHOWN = 8

        /** Group keys: stable ids for DiffUtil, independent of the shown label. */
        const val GROUP_OPEN = "open"
        const val GROUP_SEARCH = "search"
        const val GROUP_SAVED = "saved"
        const val GROUP_HISTORY = "history"
        const val GROUP_RECENT = "recent"

        const val HATCH_LILAC = 0xFFCFC0FF.toInt()
    }
}
