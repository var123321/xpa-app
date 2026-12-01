/*
 * Copyright � 2020 St�phane Lenclud. All Rights Reserved.
 * Copyright 2015 Anthony Restaino
 */

package apex.browser.activity


import android.animation.*
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatDelegate
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipboardManager
import android.app.DownloadManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.hardware.input.InputManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.view.View.*
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient.CustomViewCallback
import android.webkit.WebView.HitTestResult.SRC_ANCHOR_TYPE
import android.webkit.WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
import android.widget.*
import android.widget.AdapterView.OnItemClickListener
import android.widget.ImageView
import android.widget.TextView.OnEditorActionListener
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.GestureDetectorCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.customview.widget.ViewDragHelper
import androidx.databinding.DataBindingUtil
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.LifecycleOwner
import androidx.fragment.app.FragmentManager
import androidx.palette.graphics.Palette
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.volley.*
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import apex.browser.*
import apex.browser.BuildConfig
import apex.browser.R
import apex.browser.adblock.AbpUserRules
import apex.browser.animation.PremiumAnimations
import apex.browser.animation.SpringInterpolators
import apex.browser.browser.*
import apex.browser.browser.bookmarks.BookmarksDrawerView
import apex.browser.browser.cleanup.ExitCleanup
import apex.browser.browser.sessions.FocusSpaces
import apex.browser.browser.sessions.SessionsPopupWindow
import apex.browser.browser.tabs.TabsDesktopView
import apex.browser.browser.tabs.TabsDrawerView
import apex.browser.cursor.CursorController
import apex.browser.cursor.CursorSettings
import apex.browser.database.Bookmark
import apex.browser.database.HistoryEntry
import apex.browser.database.SearchSuggestion
import apex.browser.database.WebPage
import apex.browser.database.bookmark.BookmarkRepository
import apex.browser.database.history.HistoryRepository
import apex.browser.databinding.ActivityMainBinding
import apex.browser.databinding.ToolbarContentBinding
import apex.browser.di.*
import apex.browser.dialog.BrowserDialog
import apex.browser.dialog.DialogItem
import apex.browser.dialog.LightningDialogBuilder
import apex.browser.download.DownloadProgressController
import apex.browser.download.DownloadUtils
import apex.browser.enums.HeaderInfo
import apex.browser.extensions.*
import apex.browser.html.bookmark.BookmarkPageFactory
import apex.browser.html.history.HistoryPageFactory
import apex.browser.html.homepage.HomePageFactory
import apex.browser.html.incognito.IncognitoPageFactory
import apex.browser.notifications.IncognitoNotification
import apex.browser.permissions.PermissionsManager
import apex.browser.search.AddressInput
import apex.browser.search.RecentSearches
import apex.browser.search.SearchEngineProvider
import apex.browser.search.SearchOverlayController
import android.view.KeyEvent
import apex.browser.search.SuggestionsAdapter
import apex.browser.search.engine.BaseSearchEngine
import apex.browser.settings.Config
import apex.browser.settings.NewTabPosition
import apex.browser.settings.fragment.BottomSheetDialogFragment
import apex.browser.settings.fragment.DisplaySettingsFragment.Companion.MAX_BROWSER_TEXT_SIZE
import apex.browser.settings.fragment.DisplaySettingsFragment.Companion.MIN_BROWSER_TEXT_SIZE
import apex.browser.settings.fragment.OptionsSettingsFragment
import apex.browser.settings.fragment.SponsorshipSettingsFragment
import apex.browser.settings.preferences.ConfigurationCustomPreferences
import apex.browser.ssl.SslState
import apex.browser.ssl.createSslDrawableForState
import apex.browser.ssl.showSslDialog
import apex.browser.ui.ToolbarAutoHideController
import apex.browser.ui.ToolbarLabel
import apex.browser.utils.*
import apex.browser.view.*
import apex.browser.view.SearchView
import io.reactivex.Completable
import io.reactivex.Scheduler
import io.reactivex.rxkotlin.subscribeBy
import org.json.JSONObject
import timber.log.Timber
import java.io.IOException
import java.util.*
import javax.inject.Inject
import kotlin.math.abs
import kotlin.system.exitProcess
import kotlin.time.TimeSource
import kotlin.toString


/**
 *
 */
@AndroidEntryPoint
abstract class WebBrowserActivity : ThemedBrowserActivity(),
    WebBrowser, OnClickListener, PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    // Notifications
    lateinit var CHANNEL_ID: String

    // Tab view being currently displayed
    private val currentTabView: WebViewEx?
        get () = tabsManager.currentTab?.webView

    // Only used to avoid setting up the same tab again
    // Don't use it for anything else as it can potentially get destroyed anytime
    private var lastTabView: View? = null

    // Our tab view back and front containers
    // We swap them as needed to make sure our view animations are performed smoothly and without flicker
    private lateinit var iTabViewContainerBack: PullRefreshLayout
    private lateinit var iTabViewContainerFront: PullRefreshLayout
    // Points to current tab animator or null if no tab animation is running
    private var iTabAnimator: ViewPropertyAnimator? = null

    // Full Screen Video Views
    private var fullscreenContainerView: FrameLayout? = null
    private var videoView: VideoView? = null
    private var customView: View? = null

    // Adapter
    private var suggestionsAdapter: SuggestionsAdapter? = null

    // Callback
    private var customViewCallback: CustomViewCallback? = null
    private var uploadMessageCallback: ValueCallback<Uri>? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    // Primitives
    private var isFullScreen: Boolean = false
    private var hideStatusBar: Boolean = false

    private var isImmersiveMode = false
    private var verticalTabBar: Boolean = false
    private var tabBarInDrawer: Boolean = false
    private var swapBookmarksAndTabs: Boolean = false

    private var originalOrientation: Int = 0
    private var currentUiColor = Color.BLACK
    var currentToolBarTextColor = Color.BLACK
    private var keyDownStartTime: Long = 0
    private var searchText: String? = null
    private var cameraPhotoPath: String? = null


    // The singleton BookmarkManager
    @Inject lateinit var bookmarkManager: BookmarkRepository
    @Inject lateinit var historyModel: HistoryRepository
    @Inject lateinit var searchEngineProvider: SearchEngineProvider
    @Inject lateinit var inputMethodManager: InputMethodManager
    @Inject lateinit var clipboardManager: ClipboardManager
    @Inject lateinit var notificationManager: NotificationManager
    @Inject @field:DiskScheduler
    lateinit var diskScheduler: Scheduler
    @Inject @field:DatabaseScheduler
    lateinit var databaseScheduler: Scheduler
    @Inject @field:MainScheduler
    lateinit var mainScheduler: Scheduler
    @Inject lateinit var homePageFactory: HomePageFactory
    @Inject lateinit var incognitoPageFactory: IncognitoPageFactory
    @Inject lateinit var incognitoPageInitializer: IncognitoPageInitializer
    @Inject lateinit var bookmarkPageFactory: BookmarkPageFactory
    @Inject lateinit var historyPageFactory: HistoryPageFactory
    @Inject lateinit var historyPageInitializer: HistoryPageInitializer
    @Inject lateinit var downloadPageInitializer: DownloadPageInitializer
    @Inject lateinit var homePageInitializer: HomePageInitializer
    @Inject lateinit var bookmarkPageInitializer: BookmarkPageInitializer
    @Inject @field:MainHandler
    lateinit var mainHandler: Handler
    @Inject lateinit var bookmarksDialogBuilder: LightningDialogBuilder
    @Inject lateinit var exitCleanup: ExitCleanup
    @Inject lateinit var abpUserRules: AbpUserRules
    //
    @Inject lateinit var tabsManager: TabsManager
    @Inject lateinit var sessionsManager: SessionsManager

    // To be notified when preference are changed
    @Inject @PrefsPortrait
    lateinit var portraitSharedPrefs: SharedPreferences
    @Inject @PrefsLandscape
    lateinit var landscapeSharedPrefs: SharedPreferences
    // Need to keep reference of listener otherwise they get garbage collected
    // Used to apply changes live when configuration preferences are adjusted from options settings
    private val configPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
        Timber.d("Config prefs changed")
        updateConfiguration()
    }


    // HTTP
    private lateinit var queue: RequestQueue

    // Image
    private val backgroundDrawable = ColorDrawable()
    private var incognitoNotification: IncognitoNotification? = null

    private var tabsView: TabsView? = null
    private var bookmarksView: BookmarksDrawerView? = null

    // Menus
    private lateinit var iMenuCustom: MenuPopupWindow
    lateinit var iMenuSessions: SessionsPopupWindow
    //TODO: put that in settings
    private lateinit var tabsDialog: BottomSheetDialog
    private lateinit var bookmarksDialog: BottomSheetDialog

    // Android TV cursor. All the logic lives in the self-contained apex.browser.cursor package;
    // this activity only forwards input events and wires the overlay / menu / settings.
    private lateinit var iCursorController: CursorController
    private var iInputManager: InputManager? = null
    // Debug-only: lets the automated cursor tests place the cursor at exact screen coordinates
    // (a D-pad press count can't deterministically land on a specific control across devices —
    // the per-press step is DPI-dependent and key events get dropped over network adb). See
    // [iCursorTeleportReceiver]. Never registered in release builds.
    private val iCursorTeleportReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!BuildConfig.DEBUG) return
            val x = intent.getFloatExtra("x", Float.NaN)
            val y = intent.getFloatExtra("y", Float.NaN)
            if (!x.isNaN() && !y.isNaN() && ::iCursorController.isInitialized) {
                iCursorController.setPosition(x, y)
            }
        }
    }
    // While an HTML5 video is fullscreen the cursor must dispatch into (and overlay) the fullscreen
    // custom view instead of the WebView. See onShowCustomView / onHideCustomView.
    private var iCursorTargetOverride: View? = null
    private val iCursorSettings = object : CursorSettings {
        override val hotkeyEnabled: Boolean get() = userPreferences.cursorHotkeyEnabled
        override val speed: Float get() = userPreferences.cursorSpeed
        override val acceleration: Float get() = userPreferences.cursorAcceleration
        override val fadeTimeoutSec: Float get() = userPreferences.cursorFadeTimeoutSec
        override val actionHoldSec: Float get() = userPreferences.cursorActionHoldSec
        override val minActionHoldSec: Float get() = 0.5F
    }
    // Registered so the Cursor menu item can appear/disappear live as a gamepad is (dis)connected.
    private val iInputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {}
        override fun onInputDeviceRemoved(deviceId: Int) {}
        override fun onInputDeviceChanged(deviceId: Int) {}
    }

    // Options settings menu
    private val iBottomSheet = BottomSheetDialogFragment(supportFragmentManager)

    // Binding
    lateinit var iBinding: ActivityMainBinding
    lateinit var iBindingToolbarContent: ToolbarContentBinding

    // Toolbar Views
    private lateinit var searchView: SearchView

    // Full-screen search overlay (see SearchOverlayController). Null until the toolbar
    // is set up; isShowing tells whether it is currently on screen.
    private var iSearchOverlay: SearchOverlayController? = null

    /** True while the panic-trigger confirmation is up, so a repeat intent cannot stack it. */
    private var iPanicDialogShowing = false

    /** Recent search queries, shown as chips and suggestion rows on the search screen. */
    val recentSearches: RecentSearches by lazy { RecentSearches(this) }

    /** Pill tint for one homepage zine theme (mirrors the body[data-theme] palettes in homepage.html). */
    private data class HatchPillPalette(
        val surface: Int,
        val ink: Int,
        val inkMuted: Int,
        val border: Int
    )

    // Hatch zine-theme pill tinting: the pill card takes the theme's surface color, ink flips
    // light on the dark themes, the 1dp border follows each palette's border color. Seeded
    // from the persisted theme so the pill is already tinted at startup, before the homepage
    // reports it again over the apex: apex-theme console channel. null => design default:
    // the fixed white paper card with black ink from the original mock.
    private val hatchPillPalettes: Map<String, HatchPillPalette> = mapOf(
        // "Comet" is a retired name: no homepage palette emits it (see homepage.html)
        // and nothing selects it any more. Kept so a preference stored by an older build
        // still gets a sane tint; the live vocabulary is Paper/Blush/Sky/Midnight/Ember/Moss.
        "Comet" to HatchPillPalette(Color.parseColor("#0F1020"), Color.parseColor("#D9FFFFFF"), Color.parseColor("#8CFFFFFF"), Color.parseColor("#3300E5FF")),
        "Paper" to HatchPillPalette(Color.WHITE, Color.BLACK, Color.parseColor("#5A5750"), Color.parseColor("#E6000000")),
        "Blush" to HatchPillPalette(Color.WHITE, Color.parseColor("#1B1214"), Color.parseColor("#6B5257"), Color.parseColor("#E6000000")),
        "Sky" to HatchPillPalette(Color.WHITE, Color.parseColor("#0E1A2B"), Color.parseColor("#4C5D72"), Color.parseColor("#E6000000")),
        "Midnight" to HatchPillPalette(Color.parseColor("#221258"), Color.parseColor("#EDE7FF"), Color.parseColor("#C8BDEB"), Color.parseColor("#47EDE7FF")),
        "Ember" to HatchPillPalette(Color.parseColor("#271E1C"), Color.parseColor("#FAF4EC"), Color.parseColor("#C4B3A6"), Color.parseColor("#33FFFFFF")),
        "Moss" to HatchPillPalette(Color.parseColor("#14251A"), Color.parseColor("#E8F5EC"), Color.parseColor("#A9C4B4"), Color.parseColor("#33FFFFFF")),
    )
    private var hatchPillPalette: HatchPillPalette? = hatchPillPalettes[userPreferences.homepageZineTheme]

    // Pill re-tint cross-fade: live blended (surface, ink, border) while animating, null when
    // idle. applyHatchPillChrome reads the blend so every painter — including page-driven
    // applyToolbarColor — composites smoothly during the transition.
    private var hatchPillBlend: Array<Any>? = null
    private var hatchPillTintAnimator: ValueAnimator? = null
    private val hatchPillTintEvaluator = ArgbEvaluator()
    private val hatchPillTintAnimMs: Long = 250

    // Homepage immersive mode (full-screen pack editor): the tab that told us over the
    // console.debug channel that the native tool bar must stay hidden while it is up.
    // Tracking the tab keeps the flag from leaking onto other tabs, and the page load
    // edge drops it when the editor's document goes away.
    private var iHomepageImmersiveTab: WebPageTab? = null
    private lateinit var buttonSessions: ImageButton

    // State for the "Hide tool bar after" timeout (0 = disabled). The countdown starts when the
    // current page is fully loaded, and again whenever the web view regains input focus (e.g. after
    // editing the search field). It is never reset by other user interaction; it is cancelled by a
    // new page load, HTML5 video fullscreen and app stop. The tool bar only ever hides while the
    // web view has input focus, so it is never yanked out while the user is editing the address
    // field. The timer and the guard evaluation live in ToolbarAutoHideController.
    private val toolbarAutoHide: ToolbarAutoHideController by lazy {
        ToolbarAutoHideController(
            handler = mainHandler,
            timeoutMillis = {
                if (::searchView.isInitialized) configPrefs.hideToolBarTimeout.toInt() * 1000L else 0L
            },
            isToolBarVisible = { isToolBarVisible() },
            canAutoHide = { canAutoHideToolBarNow() },
            onHide = {
                doHideToolBar()
                currentTabView?.requestFocus()
            }
        )
    }

    // Settings
    private var crashReport = true
    private var analytics = true
    private var showCloseTabButton = false

    private val longPressBackRunnable = Runnable {
        // Disable this for now as it is popping up when exiting full screen video mode.
        // See: https://github.com/Slion/Fulguris/issues/81
        //showCloseDialog(tabsManager.positionOf(tabsManager.currentTab))
    }

    // We had to use that to avoid crashes when using tab animations
    private var iPlaceHolder: Space? = null

    /**
     * Only called when the current tab just opened from an ACTION_VIEW intent is closed
     * Tab could have been opened by another app or by ourselves from another activity
     */
    override fun closeActivity(aIntent: Intent) {
        //performExitCleanUp()

        //aIntent.log("CloseActivity")

        mainHandler.postDelayed({
            // TODO: All extras name in one place
            try {
                val fromSelf = aIntent.getStringExtra("PACKAGE") == packageName
                val className = aIntent.getStringExtra("ACTIVITY")
                val fragment = aIntent.getStringExtra(FRAGMENT_CLASS_NAME)
                // Check if the tab was open by ourselves
                if (fromSelf) {
                    if (className != null) {
                        // Go back to the activity that opened the closing tab
                        val intent: Intent = Intent(this, Class.forName(className)).apply {
                            // For settings to open the proper page
                            putExtra(FRAGMENT_CLASS_NAME, fragment)
                        }
                        // You can notably test this code path through Settings > About > Privacy Policy
                        startActivity(intent)
                    } else {
                        // If from ourselves and no activity specified then just close the tab
                        // Don't send ourselves to the background or launch an activity
                        // Notably the case when opening URL from page request list
                        Timber.i("Just close that tab we opened ourselves")
                    }
                } else {
                    // Opening tab intent did not belong to us, just send ourselves to the background for user to resume where it was
                    moveTaskToBack(true)
                }
            } catch (ex: Throwable) {
                Timber.w(ex, "Workflow issue after closing new tab")
            }
        // Have a delay so that user gets to see the tab close animation and the task switcher preview is refreshed
        }, if (userPreferences.onTabChangeShowAnimation) userPreferences.onTabChangeAnimationDuration.toLong() + 50 else 50)
    }


    /**
     * Choose what to do when the browser visits a website.
     *
     * @param title the title of the site visited.
     * @param url the url of the site visited.
     */
    abstract override fun updateHistory(title: String?, url: String)

    /**
     * An observable which asynchronously updates the user's cookie preferences.
     */
    protected abstract fun updateCookiePreference(): Completable

    override fun onCreate(savedInstanceState: Bundle?) {
        Timber.v("onCreate")
        // Need to go first to inject our components
        super.onCreate(savedInstanceState)
        // Check if terms have been accepted
        if (!userPreferences.acceptTerms) {
            // Show app introduction for first-time users
            startActivity(Intent(this, IntroActivity::class.java))
            // User will have to restart incognito mode himself if this was an incognito activity
            finish()
            // Not sure why but if we return here we crash even after IntroActivity is shown
            //return
        }
        //
        updateConfigurationSharedPreferences()
        // We want to control our decor
        WindowCompat.setDecorFitsSystemWindows(window,false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Keep the system from drawing a dark contrast scrim behind our transparent
            // navigation bar — it turned the light Hatch background into a black band.
            window.isNavigationBarContrastEnforced = false
        }

        // Register lifecycle observers
        lifecycle.addObserver(tabsManager)
        //
        createKeyboardShortcuts()

       iPlaceHolder = Space(this).apply{ isVisible = false}

        if (app.justStarted) {
            app.justStarted = false
            // Since amazingly on Android you can't tell when your app is closed we do exit cleanup on start-up, go figure
            // See: https://github.com/Slion/Fulguris/issues/106
            performExitCleanUp()
        }

        iBinding = DataBindingUtil.setContentView(this, R.layout.activity_main)


        // Setup a callback when we need to apply window insets
        ViewCompat.setOnApplyWindowInsetsListener(iBinding.root) { view, windowInsets ->
            Timber.d("OnApplyWindowInsetsListener")

            applyWindowInsets(view, windowInsets)

            //windowInsets
            WindowInsetsCompat.CONSUMED
        }

        // On some ROMs (e.g. Android 16 OxygenOS, edge-to-edge) the insets listener is
        // not re-dispatched when the IME shows, leaving the layout under the keyboard.
        // Watch the root insets on every layout pass and re-apply when the IME state
        // changes; cheap (no allocation when nothing changed). Removed in onDestroy.
        iImeLayoutListener = ViewTreeObserver.OnGlobalLayoutListener {
            val ime = ViewCompat.getRootWindowInsets(iBinding.root)
                ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
            if (ime != iLastImeHeight) {
                iLastImeHeight = ime
                ViewCompat.getRootWindowInsets(iBinding.root)?.let {
                    applyWindowInsets(iBinding.root, it)
                }
            }
        }
        iBinding.root.viewTreeObserver.addOnGlobalLayoutListener(iImeLayoutListener)

        iTabViewContainerBack = iBinding.tabViewContainerOne
        iTabViewContainerFront = iBinding.tabViewContainerTwo

        // Setup our find in page bindings
        iBinding.findInPageInclude.searchQuery.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                    // Trigger on setText
                }
                override fun afterTextChanged(s: Editable) {
                    if (!iSkipNextSearchQueryUpdate) {
                        tabsManager.currentTab?.find(s.toString())
                    }
                    iSkipNextSearchQueryUpdate = false
                }
            })
        iBinding.findInPageInclude.buttonNext.setOnClickListener(this)
        iBinding.findInPageInclude.buttonBack.setOnClickListener(this)
        iBinding.findInPageInclude.buttonQuit.setOnClickListener(this)

        queue = Volley.newRequestQueue(this)
        createMenuCustom()
        createMenuSessions()
        createCursorController()
        tabsDialog = BottomSheetDialog(this)
        bookmarksDialog = BottomSheetDialog(this)
        // A bottom sheet steals window focus when it opens (which suspends the cursor via
        // onWindowFocusChanged) but dismissing one does NOT reliably re-deliver
        // onWindowFocusChanged(true) to this activity, so the cursor would stay suspended
        // (dead) until the next app restart. The sheet's own close is the reliable "closed"
        // signal, so resume from there. For iBottomSheet (a BottomSheetDialogFragment) we use
        // its observers' onCancel, which fires when this cancelable dialog is fully dismissed
        // (back at the root of its child back stack, outside tap, or a programmatic
        // dismiss()); note a BACK that merely pops a child fragment does NOT close the sheet
        // and correctly does not fire it. For the two plain BottomSheetDialogs we use
        // Dialog.setOnDismissListener. This covers every iBottomSheet-based sheet (options,
        // domain, page requests, history, console, cookies, downloads) and both dialogs.
        iBottomSheet.observers.add { aSheet ->
            if (::iCursorController.isInitialized) iCursorController.resumeCursor()
        }
        tabsDialog.setOnDismissListener {
            if (::iCursorController.isInitialized) iCursorController.resumeCursor()
        }
        bookmarksDialog.setOnDismissListener {
            if (::iCursorController.isInitialized) iCursorController.resumeCursor()
        }


        if (isIncognito()) {
            incognitoNotification = IncognitoNotification(this, notificationManager)
        }
        tabsManager.addTabNumberChangedListener {
            if (isIncognito()) {
                if (it == 0) {
                    incognitoNotification?.hide()
                } else {
                    incognitoNotification?.show(it)
                }
            }
        }
        tabsManager.addTabNumberChangedListener(::updateTabNumber)

        // Setup our presenter
        tabsManager.iWebBrowser = this
        tabsManager.closedTabs = RecentTabsModel()

        // Swipe between tabs: the WebView hands horizontal flings to the activity,
        // which walks to the neighbour tab in tab-list order. See onWebViewSwipeToSwitchTab.
        iWebViewSwipeDetector = GestureDetectorCompat(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(event1: MotionEvent?, event2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (event1 == null || event2 == null) return false
                val dX = abs(event1.x - event2.x)
                val dY = abs(event1.y - event2.y)
                // Direction gate like the tool bar detector: mostly horizontal
                if (dX < kMinSwipeDistance || dY > kMaxSwipeDistance) return false
                // Honour the user's tab-change animation duration so the slide feels consistent
                if (userPreferences.onTabChangeAnimationDuration <= 0) return false
                return onWebViewSwipeToSwitchTab(swipeLeft = velocityX < 0)
            }
        })


        initialize(savedInstanceState)

        if (BuildConfig.FLAVOR.contains("slionsFullDownload")) {
            tabsManager.doOnceAfterInitialization {
                // Check for update after a short delay, hoping user engagement is better and message more visible
                mainHandler.postDelayed({ checkForUpdates() }, 3000)
            }
        }

        // Welcome new users or notify of updates
        tabsManager.doOnceAfterInitialization {
            // If our version code was changed, persist new version code
            if (userPreferences.versionCode != BuildConfig.VERSION_CODE) {
                userPreferences.versionCode = BuildConfig.VERSION_CODE
            }
        }

        // This callback is trigger after we switch session, Could be useful at some point
        //tabsManager.doAfterInitialization {}

        // Hook in buttons with onClick handler
        iBindingToolbarContent.buttonReload.setOnClickListener(this)
        // Press feedback for the reload button is installed by pressScale() in
        // applyHatchPillChrome(), together with the rest of the bar. Do NOT also call
        // setOnTouchListener here: the slot holds one listener, so whichever runs last
        // silently wins and the other feedback disappears.
    }

    /**
     * Call this whenever our configuration could have changed.
     * It takes care of setting our global configPrefs and make sure we are listening to changes.
     */
    private fun updateConfigurationSharedPreferences() {
        //
        updateConfigPrefs()
        // I reckon that should prevent accumulating listeners
        // Single unneeded notifications should not impact performance and functionality
        configPrefs.preferences.unregisterOnSharedPreferenceChangeListener(configPrefsListener)
        configPrefs.preferences.registerOnSharedPreferenceChangeListener(configPrefsListener)
    }

    /**
     * Update our views according to current configuration.
     * Notably called when the configuration changes or when configuration preferences are adjusted.
     */
    private fun updateConfiguration(aConfig: Configuration = resources.configuration) {
        Timber.d("updateConfiguration")

        ViewCompat.getRootWindowInsets(iBinding.root)?.let{applyWindowInsets(iBinding.root, it)}

        setupDrawers()
        setFullscreenIfNeeded()
        if (!setupTabBar(aConfig)) {
            // useBottomsheets settings could have changed
            addTabsViewToParent()
        }

        setupToolBar(aConfig)
        setupBookmarksView()

        // Can't find a proper event to do that after the configuration changes were applied so we just delay it
        mainHandler.postDelayed({
            setupToolBar()
            setupPullToRefresh(aConfig)
            iBinding.drawerLayout.requestLayout()
        },500);

        //TODO: on Samsung Galaxy Tab S8 Ultra after turn on status bar in options configuration is does not render properly until we change tab
        // The thing below did not help for some reason. Would be nice to find a fix for that.
//        tabsManager.currentTab?.let{
//            tabsManager.tabChanged(tabsManager.tabsModel.indexOfTab(it),false,false)
//        }

    }

    /**
     *
     */
    private fun createMenuSessions() {
        iMenuSessions = SessionsPopupWindow(layoutInflater, sessionsManager)
        // Make it full screen gesture friendly
        iMenuSessions.setOnDismissListener { justClosedMenuCountdown() }
    }

    // Used to avoid running that too many times, by keeping a reference to it we can cancel that runnable
    //  That works around graphical glitches happening when run too many times
    var onSizeChangeRunnable : Runnable = Runnable {};
    // Used to cancel that runnable as needed
    private var resetBackgroundColorRunnable : Runnable = Runnable {};

    /**
     * Used for both tabs and bookmarks.
     */
    private fun createBottomSheetDialog(aContentView: View) : BottomSheetDialog {
        val dialog = BottomSheetDialog(this)

        // Set up BottomSheetDialog
        dialog.window?.decorView?.systemUiVisibility = window.decorView.systemUiVisibility
        dialog.window?.setFlags(window.attributes.flags, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        // TODO: All windows should have consistent cutout modes
        //dialog.window?.let {WindowCompat.setDecorFitsSystemWindows(it,false)}
        //if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        //    dialog.window?.attributes?.layoutInDisplayCutoutMode = configPrefs.cutoutMode.value
        //}
        //dialog.window?.setLayout(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        //dialog.window?.setFlags(dialog.window?.attributes!!.flags, WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        //dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)

        // Needed to make sure our bottom sheet shows below our session pop-up
        // TODO: that breaks status bar icon color with our light theme somehow
        //dialog.window?.attributes?.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
        //

        // We need to set private data member edgeToEdgeEnabled to true to get full screen effect
        // That won't be needed past material:1.4.0-alpha02 as it is read from our theme definition from then on
        //val field = BottomSheetDialog::class.java.getDeclaredField("edgeToEdgeEnabled")
        //field.isAccessible = true
        //field.setBoolean(dialog, true)

        //
        aContentView.removeFromParent()
        dialog.setContentView(aContentView)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.isDraggable = !userPreferences.lockedDrawers
        // Fix for https://github.com/Slion/Fulguris/issues/226
        dialog.behavior.maxWidth = -1 // We want fullscreen width
        // Shared drag-release physics, so both drawers settle the same way.
        dialog.behavior.applyPremiumSheetPhysics()

        // Make sure dialog top padding and status bar icons color are updated whenever our dialog is resized
        // Since we keep recreating our dialogs every time we open them we should not accumulate observers here
        (aContentView.parent as View).onSizeChange {
            // This is designed so that callbacks are cancelled unless our timeout expires
            // That avoids spamming adjustBottomSheet while our view is animated or dragged
            mainHandler.removeCallbacks(onSizeChangeRunnable)
            onSizeChangeRunnable = Runnable {
                // Catch and ignore exceptions as adjustBottomSheet is using reflection to call private methods.
                // Jamal was reporting this was not working on his device for some reason.
                try {
                    // Also I'm not sure now why we needed that, maybe it has since been fixed in the material components library.
                    // Though the GitHub issue specified in that function description is still open.
                    adjustBottomSheet(dialog)
                } catch (ex: java.lang.Exception) {
                    Timber.e(ex, "adjustBottomSheet failed")
                }
            }
            mainHandler.postDelayed(onSizeChangeRunnable, 100)
        }

        return dialog;
    }


    /**
     *
     */
    private fun createTabsDialog()
    {
        tabsDialog.dismiss() // Defensive
        // Workaround issue with black icons during transition after first use
        // See: https://github.com/material-components/material-components-android/issues/2168
        tabsDialog = createBottomSheetDialog(tabsView as View)
        // Once our bottom sheet is open we want it to scroll to current tab
        tabsDialog.setOnShowListener {
            tryScrollToCurrentTab()
        }
        /*
        tabsDialog.behavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                // State change is not called if we don't recreate our dialog or actually change the state, which makes sense
                if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    mainHandler.postDelayed({scrollToCurrentTab()},1000)
                }
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) {
            }
        }
        )*/

    }

    /**
     *
     */
    private fun createBookmarksDialog()
    {
        bookmarksDialog.dismiss() // Defensive
        // Workaround issue with black icons during transition after first use.
        // See: https://github.com/material-components/material-components-android/issues/2168
        bookmarksDialog = createBottomSheetDialog(bookmarksView as View)

    }

    /**
     * Open our sessions pop-up menu.
     */
    private fun showSessions() {
        // If using horizontal tab bar
        // or if our bottom sheet dialog is opened
        // or if using vertical embedded tab bar
        // or drawer is opened, assuming tab drawer since that's the only one with sessions button
        if (tabsView is TabsDesktopView || tabsDialog.isShowing || !tabBarInDrawer || drawerOpened) {
            // Use on screen session button as anchor
            buttonSessions.let { iMenuSessions.show(it) }
        }
        else {
            // Otherwise use main menu button as anchor
            // Certainly calling sessions dialog from main menu option
            iBindingToolbarContent.buttonMore.let { iMenuSessions.show(it) }
        }
    }

    // Set whenever a menu was just closed
    private var iJustClosedMenu = false

    /** IME insets watcher (see onCreate); kept so onDestroy can remove it. */
    private var iImeLayoutListener: ViewTreeObserver.OnGlobalLayoutListener? = null
    private var iLastImeHeight = -1

    /**
     * Used to avoid processing back commands when we just closed a menu.
     * That's done to improve user experience when user is using full screen gesture.
     * As user does its full screen back gesture it in fact dismisses the menu just by touching the screen outside the menu.
     * That meant once the back gesture was completed it reached the activity which was processing it as if the menu were not there.
     * In the end it looked like two back keys were processed.
     */
    private fun justClosedMenuCountdown() {
        iJustClosedMenu = true; mainHandler.postDelayed({iJustClosedMenu = false},250)
    }

    /**
     * Create our unified custom menu that handles both MainMenu and TabMenu modes
     */
    private fun createMenuCustom() {
        iMenuCustom = MenuPopupWindow(layoutInflater, mode = MenuType.MainMenu)

        iMenuCustom.apply {
            // Menu switchers
            onMenuItemClicked(iBinding.menuItemMainMenu) { dismiss(); showMenuMain() }
            onMenuItemClicked(iBinding.menuItemTabMenu) { dismiss(); showMenuWebPage() }

            // Main menu items
            onMenuItemClicked(iBinding.menuItemSessions) { dismiss(); executeAction(R.id.action_sessions) }
            onMenuItemClicked(iBinding.menuItemNewTab) { dismiss(); executeAction(R.id.action_new_tab) }
            onMenuItemClicked(iBinding.menuItemHistory) { dismiss(); executeAction(R.id.action_history) }
            onMenuItemClicked(iBinding.menuItemDownloads) { dismiss(); executeAction(R.id.action_downloads) }
            onMenuItemClicked(iBinding.menuItemBookmarks) { dismiss(); executeAction(R.id.action_bookmarks) }
            onMenuItemClicked(iBinding.menuItemExit) { dismiss(); executeAction(R.id.action_exit) }
            onMenuItemClicked(iBinding.menuItemSettings) { dismiss(); executeAction(R.id.action_settings) }
            onMenuItemClicked(iBinding.menuItemOptions) {
                dismiss()
                app.domain = currentHost()
                iBottomSheet.setLayout(R.layout.fragment_settings_options).show()
            }

            // Tab/Web page menu items
            onMenuItemClicked(iBinding.menuItemPageHistory) {
                dismiss()
                showPageHistory()
            }
            onMenuItemClicked(iBinding.menuItemDomainSettings) {
                dismiss()
                currentHost()?.let { showDomainSettings(it) }
            }
            onMenuItemClicked(iBinding.menuItemPageRequests) {
                dismiss()
                showPageRequests()
            }
            onMenuItemClicked(iBinding.menuItemConsole) {
                dismiss()
                showConsole()
            }
            onMenuItemClicked(iBinding.menuItemCookies) {
                dismiss()
                showCookies()
            }
            onMenuItemClicked(iBinding.menuItemShare) { dismiss(); executeAction(R.id.action_share) }
            onMenuItemClicked(iBinding.menuItemAddBookmark) { dismiss(); executeAction(R.id.action_add_bookmark) }
            onMenuItemClicked(iBinding.menuItemFind) { dismiss(); executeAction(R.id.action_find) }
            onMenuItemClicked(iBinding.menuItemPrint) { dismiss(); executeAction(R.id.action_print) }
            onMenuItemClicked(iBinding.menuItemAddToHome) { dismiss(); executeAction(R.id.action_add_to_homescreen) }
            onMenuItemClicked(iBinding.menuItemReaderMode) { dismiss(); executeAction(R.id.action_reading_mode) }
            onMenuItemClicked(iBinding.menuItemDesktopMode) { dismiss(); executeAction(R.id.action_toggle_desktop_mode) }
            onMenuItemClicked(iBinding.menuItemDarkMode) { dismiss(); executeAction(R.id.action_toggle_dark_mode) }
            onMenuItemClicked(iBinding.menuItemAdBlock) { dismiss(); executeAction(R.id.action_block) }
            onMenuItemClicked(iBinding.menuItemTranslate) { dismiss(); executeAction(R.id.action_translate) }
            onMenuItemClicked(iBinding.menuItemForceReload) { dismiss(); executeAction(R.id.action_force_reload) }
            onMenuItemClicked(iBinding.menuItemLaunchApp) { dismiss(); executeAction(R.id.action_launch_app) }
            onMenuItemClicked(iBinding.menuItemPip) { dismiss(); executeAction(R.id.action_pip) }
            onMenuItemClicked(iBinding.menuItemCursor) { dismiss(); executeAction(R.id.action_toggle_cursor) }
            onMenuItemClicked(iBinding.menuItemFullMenu) {
                dismiss()
                showMenuFull()
            }

            // Popup menu action shortcut icons (work for both modes)
            onMenuItemClicked(iBinding.menuShortcutRefresh) { dismiss(); executeAction(R.id.action_reload) }
            onMenuItemClicked(iBinding.menuShortcutHome) { dismiss(); executeAction(R.id.action_show_homepage) }
            onMenuItemClicked(iBinding.menuShortcutBookmarks) { dismiss(); executeAction(R.id.action_bookmarks) }
            // Back and forward do not dismiss the menu to make it easier for users to navigate tab history
            onMenuItemClicked(iBinding.menuShortcutForward) { iBinding.layoutMenuItemsContainer.isVisible=false; executeAction(R.id.action_forward) }
            onMenuItemClicked(iBinding.menuShortcutBack) { iBinding.layoutMenuItemsContainer.isVisible=false; executeAction(R.id.action_back) }

            // Make it full screen gesture friendly
            setOnDismissListener { justClosedMenuCountdown() }
        }
    }

    /**
     * Create the Android TV cursor controller and hook it up to the overlay view.
     * See the apex.browser.cursor package for the actual implementation.
     */
    private fun createCursorController() {
        iCursorController = CursorController(
            overlay = iBinding.cursorOverlay,
            targetProvider = { iCursorTargetOverride ?: currentTabView },
            // The browser's own UI root: the cursor overlay spans the whole activity (toolbar
            // included), so when the cursor point lies over this view (rather than over the web
            // target) a click is dispatched through it, activating the control under the cursor
            // (a toolbar button, the address field, the tab bar, a drawer…).
            uiRootProvider = { iBinding.coordinatorLayout },
            // The boundary between "web content" and "browser UI". This is the web content
            // CONTAINER (below the toolbar), not the raw WebView: the WebView's layout can reach
            // up behind the status bar, so testing against its own bounds would treat the toolbar
            // as web content. In HTML5 fullscreen the override IS the (full-screen) custom view.
            contentBoundsProvider = { iCursorTargetOverride ?: iBinding.webViewFrame },
            // The confirm key only clicks at the cursor while the web content holds input focus;
            // otherwise it is yielded to the focused control (a toolbar widget, the address field,
            // a menu…). In HTML5 fullscreen the tab is INVISIBLE (onShowCustomView), which strips
            // the WebView's focus, so the fullscreen custom view counts as focused web content
            // — the cursor keeps its click there.
            webContentFocusedProvider = { customView != null || currentTabView?.hasFocus() == true },
            settings = iCursorSettings,
            onCursorToggled = { enabled ->
                application.toast(getString(if (enabled) R.string.cursor_on else R.string.cursor_off))
                vibrate()
                if (!enabled) {
                    // Give D-pad navigation a predictable starting point once the cursor is gone.
                    iBindingToolbarContent.buttonMore.requestFocus()
                }
            }
        )
    }

    /**
     * True when the cursor should be offered to the user: on Android TV, or whenever a gamepad,
     * joystick or D-pad-capable remote is currently connected. Queried live when the menu opens.
     */
    fun isCursorAvailable(): Boolean {
        if (packageManager.hasSystemFeature("android.software.leanback")) return true
        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue
            if (device.isVirtual) continue
            val sources = device.sources
            if (sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
                || sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
                || sources and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD) {
                return true
            }
        }
        return false
    }

    /** Whether the cursor is currently on. Used to sync the menu checkbox. */
    fun isCursorOn(): Boolean = ::iCursorController.isInitialized && iCursorController.enabled

    /** Toggle the cursor on/off, wired to both the hotkey and the menu item. */
    fun toggleCursor() {
        if (::iCursorController.isInitialized) iCursorController.toggle()
    }

    /**
     * While an HTML5 video is fullscreen (onShowCustomView), the visible/interactive view is the
     * custom fullscreen view added on top of the decor view — not the WebView. Move the cursor
     * overlay on top of it and retarget synthetic event dispatch there so the cursor stays visible
     * and functional (e.g. YouTube fullscreen).
     */
    private fun attachCursorOverlayToFullscreen(target: View) {
        val overlay = iBinding.cursorOverlay
        (overlay.parent as? ViewGroup)?.removeView(overlay)
        fullscreenContainerView?.addView(overlay, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        iCursorTargetOverride = target
    }

    /** Restore the cursor overlay to its home (the host FrameLayout at the top of the root layout) and retarget dispatch to the WebView. */
    private fun detachCursorOverlayFromFullscreen() {
        iCursorTargetOverride = null
        if (!::iBinding.isInitialized) return
        val overlay = iBinding.cursorOverlay
        (overlay.parent as? ViewGroup)?.removeView(overlay)
        iBinding.cursorOverlayHost.addView(overlay, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /**
     * Bridge hardware media keys to the current page's `<video>`. Short-press play/pause toggles,
     * rewind/fast-forward seek ±10s. Works generically wherever a page has an HTML5 video in its
     * top document (cross-origin iframes, e.g. some embeds, are not reachable — a known limitation).
     * Returns true when the key was handled (and consumed). Long-press play/pause is the cursor
     * toggle, and while the cursor is on fast-forward/rewind become a wheel scroll — both handled
     * earlier by the cursor controller, so only the remaining short presses reach here.
     */
    private fun handleMediaKey(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                // Only intercept when a real web page is showing; otherwise leave the keys to the
                // system (e.g. a background music app).
                if (currentTabView == null) return false
                if (event.action == KeyEvent.ACTION_UP) controlPageMedia(event.keyCode)
                return true
            }
        }
        return false
    }

    private fun controlPageMedia(keyCode: Int) {
        val web = currentTabView ?: return
        val op = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "if(v.paused){v.play()}else{v.pause()}"
            KeyEvent.KEYCODE_MEDIA_PLAY -> "v.play()"
            KeyEvent.KEYCODE_MEDIA_PAUSE -> "v.pause()"
            KeyEvent.KEYCODE_MEDIA_REWIND -> "v.currentTime=Math.max(0,v.currentTime-10)"
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "v.currentTime=Math.min(v.duration||1e9,v.currentTime+10)"
            else -> return
        }
        // Pick the playing video if any, else the first one on the page.
        val js = "(function(){try{var vs=[].slice.call(document.querySelectorAll('video'));" +
                "var v=vs.filter(function(x){return !x.paused})[0]||vs[0];if(!v)return;$op;}catch(e){}})()"
        web.evaluateJavascript(js, null)
    }

    /**
     * Show settings for the provided domain
     */
    fun showDomainSettings(aDomain: String) {
        app.domain = aDomain
        iBottomSheet.setLayout(R.layout.fragment_settings_domain).show()
    }

    /**
     * Open the options bottom sheet and navigate straight to the configuration settings for
     * the current configuration (portrait / landscape / custom).
     * Used notably by the [INTENT_OPEN_CONFIGURATION] intent so the sheet can be driven from
     * the command line (tests, debugging).
     */
    fun openConfigurationBottomSheet() {
        app.domain = currentHost()
        iBottomSheet.setLayout(R.layout.fragment_settings_options).show()
        // Let the sheet inflate its fragment, then click the configuration entry for the
        // current configuration (only one of the three is visible, see
        // OptionsSettingsFragment.setupConfiguration()).
        mainHandler.postDelayed({
            val options = iBottomSheet.childFragmentManager.fragments
                .find { it is OptionsSettingsFragment } as? OptionsSettingsFragment ?: return@postDelayed
            val key = when {
                configPrefs is ConfigurationCustomPreferences -> R.string.pref_key_configuration_custom
                isPortrait -> R.string.pref_key_portrait
                else -> R.string.pref_key_landscape
            }
            options.findPreference<Preference>(getString(key))?.performClick()
        }, 500)
    }

    /**
     * Show all page requests and their blocked status in a bottom sheet
     */
    private fun showPageRequests() {
        iBottomSheet.setLayout(R.layout.fragment_page_requests).show()
    }

    /**
     * Show page history in a bottom sheet
     */
    private fun showPageHistory() {
        iBottomSheet.setLayout(R.layout.fragment_settings_page_history).show()
    }

    /**
     * Show all console messages from the current page in a bottom sheet
     */
    private fun showConsole() {
        iBottomSheet.setLayout(R.layout.fragment_console).show()
    }

    /**
     * Show all cookies for the current page in a bottom sheet
     */
    private fun showCookies() {
        iBottomSheet.setLayout(R.layout.fragment_cookies).show()
    }

    /**
     * Show main menu
     */
    private fun showMenuMain() {
        // Dismiss menu if already shown
        iMenuCustom.dismiss()
        // Web page is losing focus as we open our menu
        // Should notably hide the virtual keyboard
        currentTabView?.clearFocus()
        searchView.clearFocus()
        // Show popup menu once our virtual keyboard is hidden
        doOnceVirtualKeyboardIsGone { doShowMenuMain() }
    }

    /**
     * Actually show the main menu
     */
    private fun doShowMenuMain() {
        // Switch to main menu mode
        iMenuCustom.switchMode(MenuType.MainMenu)
        // Open our menu
        iMenuCustom.show(iBindingToolbarContent.buttonMore)
    }

    /**
     * Show full menu (all non-optional items from all menus)
     * This is a public method that can be called from Options menu
     */
    fun showMenuFull() {
        // Dismiss menu if already shown
        iMenuCustom.dismiss()
        // Web page is losing focus as we open our menu
        // Should notably hide the virtual keyboard
        currentTabView?.clearFocus()
        searchView.clearFocus()
        // Show popup menu once our virtual keyboard is hidden
        doOnceVirtualKeyboardIsGone { doShowMenuFull() }
    }

    /**
     * Dismiss bottom sheet dialog if it's currently showing
     * This is a public method that can be called from fragment within the bottom sheet
     */
    fun dismissBottomSheet() {
        iBottomSheet.dismiss()
    }

    /**
     * Actually show the full menu
     */
    private fun doShowMenuFull() {
        // Switch to all menu mode
        iMenuCustom.switchMode(MenuType.FullMenu)
        // Open our menu
        iMenuCustom.show(iBindingToolbarContent.buttonMore)
    }

    /**
     * Show tab/web page menu
     */
    private fun showMenuWebPage() {
        // Dismiss menu if already shown
        iMenuCustom.dismiss()
        // Web page is losing focus as we open our menu
        // Should notably hide the virtual keyboard
        currentTabView?.clearFocus()
        searchView.clearFocus()
        // Show popup menu once our virtual keyboard is hidden
        doOnceVirtualKeyboardIsGone { doShowMenuWebPage() }
    }


    /**
     * Actually show the tab/web page menu
     */
    private fun doShowMenuWebPage() {
        // Switch to tab menu mode
        iMenuCustom.switchMode(MenuType.TabMenu)
        // Open our menu
        iMenuCustom.show(iBindingToolbarContent.buttonMore)
    }


    /**
     * Needed to be able to display system notifications
     */
    private fun createNotificationChannel() {
        // Is that string visible in system UI somehow?
        CHANNEL_ID = "Fulguris Channel ID"
        // Create the NotificationChannel, but only on API 26+ because
        // the NotificationChannel class is new and not in the support library
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.downloads)
            val descriptionText = getString(R.string.downloads_notification_description)
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            // Register the channel with the system
            val notificationManager: NotificationManager =
                    getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Provide primary color, typically used as default toolbar color.
     */
    private val primaryColor: Int
        get() {
            // If current tab is using forced dark mode and we do not use a dark theme�
            return if (tabsManager.currentTab?.darkMode == true && !isDarkTheme()) {
                // �then override primary color�
                Color.BLACK
            } else {
                // �otherwise just use current theme surface color.
                ThemeUtils.getSurfaceColor(this)
            }
        }


    /**
     * See below.
     */
    private val iDisableFabs : Runnable = Runnable {
        iBinding.fabInclude.fabContainer.isVisible = false
        tabSwitchStop()
    }

    // Used to manage our Easy Tab Switcher
    private var iTabsButtonLongPressed = false
    private var iEasyTabSwitcherWasUsed = false

    /**
     * Will disable floating action buttons once our countdown expires
     */
    private fun restartDisableFabsCountdown() {
        if (!iTabsButtonLongPressed) {
            // Cancel any pending action if any
            cancelDisableFabsCountdown()
            // Restart our countdown
            // TODO: make that delay a settings option?
            mainHandler.postDelayed(iDisableFabs, 5000)
        }
    }

    /**
     *
     */
    private fun cancelDisableFabsCountdown() {
        mainHandler.removeCallbacks(iDisableFabs)
    }

    /**
     * Maximum distance touch event can travel on the off axis before we abort swipe gesture.
     */
    val kMaxSwipeDistance = 40.px

    /**
     * Minimum distance touch event must travel before we register swipe gesture in DP
     */
    val kMinSwipeDistance = 60.px

    /**
     * Maximum duration of a swipe gesture
     */
    val kMaxSwipeTime = 800

    /**
     * Address field focus cross-fade, in ms. Restrained on purpose: the field only shifts
     * its fill and ring, and the transition has to finish before the keyboard's own
     * animation so the two read as one gesture rather than two competing ones.
     */
    private val kAddressFocusFadeInMs = 180
    private val kAddressFocusFadeOutMs = 160

    /**
     * Reload/stop morph timings. Two halves of [kReloadMorphHalfMs] make the full turn
     * ~200 ms, and the visibility fade is a touch shorter so an appearing button has
     * settled by the time its icon finishes turning.
     */
    private val kReloadMorphHalfMs = 100L
    private val kReloadVisibilityMs = 160L

    /** Navigation button enabled/disabled fade, and the tab-count pop on a real change. */
    private val kNavButtonStateMs = 140L
    private val kTabCountPopMs = 180L

    /** Bar control show/hide fade, and the clear control's reveal. */
    private val kBarControlMs = 180L
    private val kSearchClearMs = 160L
    private val kSearchClearFromScale = 0.7f

    /** Drawable currently on the reload button; 0 until the first update paints it. */
    private var iReloadIconRes = 0

    /** Last requested visibility per bar control, so a fade can settle on the newest intent. */
    private val iBarControlWanted = HashMap<View, Boolean>()

    /** Last tab count painted on the chip; -1 until the first update, so it never pops on load. */
    private var iLastTabCount = -1

    /** (surface, ink) the address field's background was last built for, or null if never. */
    private var iAddressFieldPalette: Pair<Int, Int>? = null
    var apexIosUiController: apex.browser.ui.ios.ApexIosUiController? = null

    /**
     *
     */
    private fun createToolbar() {
        // Create our toolbar and hook it to its parent
        iBindingToolbarContent = ToolbarContentBinding.inflate(layoutInflater, iBinding.toolbarInclude.toolbar, true)
        iBinding.toolbarInclude.toolbar.isVisible = false
        homePageFactory.createHomePage().delete()
        val controller = apex.browser.ui.ios.ApexIosUiController(this)
        apexIosUiController = controller
        controller.setupViews(
            iBinding.homeComposeView,
            iBinding.toolbarInclude.toolbarComposeView,
            iBinding.searchComposeView,
            iBinding.tabsComposeView,
            iBinding.tourComposeView
        )
        // The coach-mark tour ends any way the user can end it; record that so it never
        // comes back on its own. Settings has a "Show the tour again" entry that clears it.
        controller.onQuickTourFinished = {
            userPreferences.quickTourShown = true
        }

        // Stop the "Hide tool bar after" timer once the app is stopped / backgrounded.
        (this as LifecycleOwner).lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                cancelHideToolBarTimeout()
            }
        })

        // Create a gesture detector to catch horizontal swipes our on toolbar
        val toolbarSwipeDetector = GestureDetectorCompat(this, object : GestureDetector.SimpleOnGestureListener() {

            override fun onFling(event1: MotionEvent?, event2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {

                if (event1==null) {
                    return false
                }

                // No swipe action when our text field is focused
                if (searchView.hasFocus()) {
                    return false
                }

                // No swipe when too long, that allows scrolling page title text for instance
                if ((event2.eventTime - event1.eventTime) > kMaxSwipeTime) {
                    return false
                }

                //Timber.d("onFling: $event1 $event2")
                val dX = abs(event1.x - event2.x)
                val dY = abs(event1.y - event2.y)
                Timber.d("onFling toolbar: $velocityX ; $velocityY : $dX ; $dY : $kMinSwipeDistance ; $kMaxSwipeDistance")
                if (dX > kMinSwipeDistance && dY < kMaxSwipeDistance) {
                    if (velocityX < 0) {
                        // Swipe left
                        if (!tabSwitchInProgress()) {
                            easyTabSwitcherStart()
                        }
                        easyTabSwitcherBack()
                        // Needed otherwise the text field can gain focus
                        return true

                    } else {
                        // Swipe right
                        if (!tabSwitchInProgress()) {
                            easyTabSwitcherStart()
                        }
                        easyTabSwitcherForward()
                        // Needed otherwise the text field can gain focus
                        return true
                    }
                }
                return false
            }
        })

        // Hook in our gesture detector
        iBinding.toolbarInclude.toolbar.setOnTouchInterceptor { v, event ->
            if (toolbarSwipeDetector.onTouchEvent(event)) {
                v.performClick()
                return@setOnTouchInterceptor true
            }
            false
        }
    }

    // Tab swipe: gesture detector fed from each tab's TouchListener (see WebPageTab).
    private var iWebViewSwipeDetector: GestureDetectorCompat? = null
    /** True while a tab change triggered by a swipe animation is settling. */
    @Volatile
    private var iTabSwipeInProgress = false

    /**
     * Called from [WebPageTab] when the user flings horizontally on page content.
     * Walks one tab right (swipe left) or left (swipe right) in tab-list order.
     * 
     * @return true if the fling was consumed as a tab switch.
     */
    fun onWebViewSwipeToSwitchTab(swipeLeft: Boolean): Boolean {
        // One gesture at a time, same guard as the easy tab switcher session
        if (iTabSwipeInProgress || tabSwitchInProgress()) return false
        // Never swipe while an HTML5 fullscreen custom view is showing — the page owns the screen
        if (customView != null) return false
        // Don't fight a tab animation already in flight
        if (iTabAnimator != null) return false
        // Don't switch tabs while the user is editing the address field
        if (searchView.hasFocus()) return false
        // Don't swipe while the search overlay (find in page style) is up
        if (iSearchOverlay?.isShowing == true) return false
        val current = tabsManager.currentTab ?: return false
        val index = tabsManager.indexOfTab(current)
        if (index < 0) return false
        val target = when {
            swipeLeft && index < tabsManager.size() - 1 -> index + 1
            !swipeLeft && index > 0 -> index - 1
            else -> return false
        }
        iTabSwipeInProgress = true
        mainHandler.post {
            iTabSwipeInProgress = false
            tabsManager.switchToTab(target)?.let {
                // Slide animation direction: swipe left -> next tab slides in from the right,
                // swipe right -> previous tab slides in from the left (setTabView's aGoingBack flags).
                tabsManager.onTabChangedForSwipe(it, swipeLeft)
            }
        }
        return true
    }

    /**
     * Feed a touch event from a tab's WebView into our swipe detector.
     * Called on the UI thread from [WebPageTab]'s TouchListener after the page
     * had its chance to handle the event (listener returns false there as before).
     */
    fun dispatchWebViewSwipeEvent(event: MotionEvent): Boolean {
        return iWebViewSwipeDetector?.onTouchEvent(event) ?: false
    }

    /**
     *
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun initialize(savedInstanceState: Bundle?) {

        createNotificationChannel()

        createToolbar()

        // TODO: disable those for incognito mode?
        analytics = userPreferences.analytics
        crashReport = userPreferences.crashReport
        showCloseTabButton = userPreferences.showCloseTabButton

        if (!isIncognito()) {
            // For some reason that was crashing when incognito
            // I'm guessing somehow that's already disabled when incognito
            setAnalyticsCollectionEnabled(this, userPreferences.analytics)
            setCrashlyticsCollectionEnabled(userPreferences.crashReport)
        }

        swapBookmarksAndTabs = userPreferences.bookmarksAndTabsSwapped

        // initialize background ColorDrawable
        backgroundDrawable.color = primaryColor

        // Drawer stutters otherwise
        //left_drawer.setLayerType(LAYER_TYPE_NONE, null)
        //right_drawer.setLayerType(LAYER_TYPE_NONE, null)


        iBinding.drawerLayout.addDrawerListener(DrawerLocker())


        // Show incognito icon in more menu button
        if (isIncognito()) {
            iBindingToolbarContent.buttonMore.setImageResource(R.drawable.ic_incognito)
        }

        // Is that still needed
        val customView = iBinding.toolbarInclude.toolbar
        customView.layoutParams = customView.layoutParams.apply {
            width = LayoutParams.MATCH_PARENT
            height = LayoutParams.MATCH_PARENT
        }

        // Define tabs button clicks handlers
        iBindingToolbarContent.tabsButton.setOnClickListener(this)
        iBindingToolbarContent.tabsButton.setOnLongClickListener { view ->
            iTabsButtonLongPressed = true
            easyTabSwitcherStart()
            // We still want tooltip to show so return false here
            false
        }

        // Handle release of tabs button after long press
        iBindingToolbarContent.tabsButton.setOnTouchListener{ v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Premium spring press feedback
                    PremiumAnimations.applySpringFeedback(v, true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    PremiumAnimations.applySpringFeedback(v, false)
                    if (iTabsButtonLongPressed) {
                        iTabsButtonLongPressed = false
                        if (iEasyTabSwitcherWasUsed) {
                            // Tabs button was released after using tab switcher
                            // User was using multiple fingers
                            // Hide fabs on the spot to emulate CTRL+TAB best
                            iDisableFabs.run()
                        } else {
                            // Tabs button was released without using tab switcher
                            // Give a chance to the user to use it with a single finger
                            // Only hide fabs after countdown
                            restartDisableFabsCountdown()
                        }
                    }
                }
            }
            false
        }

        // Close current tab during tab switch
        // TODO: What if a tab is opened during tab switch?
        iBinding.fabInclude.fabTabClose.setOnClickListener {
            iEasyTabSwitcherWasUsed = true
            restartDisableFabsCountdown()
            tabsManager.let { tabsManager.deleteTab(it.indexOfCurrentTab()) }
            tabSwitchReset()
        }

        // Switch back in our tab list
        iBinding.fabInclude.fabBack.setOnClickListener {
            easyTabSwitcherBack()
        }

        // Switch forward in our tab list
        iBinding.fabInclude.fabForward.setOnClickListener{
            easyTabSwitcherForward()
        }


        iBindingToolbarContent.homeButton.setOnClickListener(this)
        iBindingToolbarContent.buttonActionBack.setOnClickListener{executeAction(R.id.action_back)}
        iBindingToolbarContent.buttonActionForward.setOnClickListener{executeAction(R.id.action_forward)}

        // Long press on back button to show page history
        iBindingToolbarContent.buttonActionBack.setOnLongClickListener {
            showPageHistory()
            true
        }

        // Long press on forward button to show page history
        iBindingToolbarContent.buttonActionForward.setOnLongClickListener {
            showPageHistory()
            true
        }

        // Long press on menu navigation buttons to access page history
        iMenuCustom.iBinding.menuShortcutBack.setOnLongClickListener {
            showPageHistory()
            // Had to delay dismiss for the vibrator feedback to work
            mainHandler.post { iMenuCustom.dismiss() }
            true
        }
        iMenuCustom.iBinding.menuShortcutForward.setOnLongClickListener {
            showPageHistory()
            // Had to delay dismiss for the vibrator feedback to work
            mainHandler.post { iMenuCustom.dismiss() }
            true
        }
        //setFullscreenIfNeeded(resources.configuration) // As that's needed before bottom sheets creation
        createTabsView()
        //createTabsDialog()
        bookmarksView = BookmarksDrawerView(this)
        //createBookmarksDialog()

        // create the search EditText in the ToolBar
        searchView = iBindingToolbarContent.addressBarInclude.search.apply {
            iBindingToolbarContent.addressBarInclude.searchSslStatus.setOnClickListener {
                tabsManager.currentTab?.let { tab ->
                    tab.sslCertificate?.let { showSslDialog(it, tab.currentSslState()) }
                }
            }
            iBindingToolbarContent.addressBarInclude.searchSslStatus.updateVisibilityForContent()
            //setMenuItemIcon(R.id.action_reload, R.drawable.ic_action_refresh)
            //toolbar?.menu?.findItem(R.id.action_reload)?.let { it.icon = ContextCompat.getDrawable(this@BrowserActivity, R.drawable.ic_action_refresh) }

            val searchListener = SearchListenerClass()
            setOnKeyListener(searchListener)
            onFocusChangeListener = searchListener
            setOnEditorActionListener(searchListener)
            onPreFocusListener = searchListener
            editListener = searchListener
            addTextChangedListener(StyleRemovingTextWatcher())

            initializeSearchSuggestions(this)
        }

        // Full-screen search overlay. It replaces the address bar's suggestion popup:
        // it shows on edit start and presents everything ABOVE the address pill —
        // grouped results, the engine chips row and the empty state. The overlay has
        // NO field of its own: the address pill in the floating toolbar stays at the
        // bottom of the screen, directly above the keyboard, and remains the only
        // search field; the activity feeds its text in.
        iSearchOverlay = SearchOverlayController(
            host = iBinding.root as ViewGroup,
            toolbar = iBinding.toolbarInclude.root,
            engineIcon = iBindingToolbarContent.addressBarInclude.searchEngineIcon,
            isIncognito = isIncognito(),
            onNavigate = { value, engine ->
                searchView.isSuggestionPopupSuppressed = false
                searchTheWeb(value, engine)
            },
            onFill = { value ->
                // ↖ fill / Edit: put the text into the field without opening it.
                searchView.setText(value)
                searchView.setSelection(value.length)
            },
            onDismiss = { cancelSearchOverlay() },
            onEnginePicked = {
                // Typed suggestions follow the picked engine (per-engine suggestion
                // support); re-resolve the toolbar's suggestions repository now.
                suggestionsAdapter?.refreshPreferences()
                // Also refresh the cached search URL used by the IME "go"/Enter path
                // (searchTheWeb without an explicit engine). Without this, changing
                // the chip and pressing Enter kept using the previous engine.
                searchText = searchEngineProvider.provideSearchEngine().queryUrl
            }
        )

        // Cancel closes the search screen and shows the normal bar again.
        iBindingToolbarContent.searchCancel.setOnClickListener { cancelSearchOverlay() }
        // ✕ clears the field while the search screen is open.
        iBindingToolbarContent.addressBarInclude.searchClear.setOnClickListener { searchView.setText("") }
        // A session restored after a kill can carry saved view state from when the
        // search screen was up; put the bar back into its normal shape.
        setSearchModeChrome(false)

        // The overlay has no field of its own, so push the address field's text into
        // it as the user types to keep the result list in sync.
        searchView.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) {
                iSearchOverlay?.setQuery(s?.toString().orEmpty())
                // The ✕ clear button shows only while searching with text in the field.
                if (iSearchOverlay?.isShowing == true) {
                    setSearchClearVisible(s?.isNotEmpty() == true)
                }
            }
        })

        // Paint the bar's chrome up front (surface, hairline, ink and the address field's
        // two states) so the bar is never shown in its bare XML default state.
        applyHatchPillChrome()

        // Wierd stuff?
        var intent: Intent? = if (savedInstanceState == null) {
            intent
        } else {
            null
        }

        val launchedFromHistory = intent != null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0

        // A panic trigger is destructive and arrives from another app, so it must not
        // erase anything on its own: it asks first (see confirmPanicClean). The session is
        // loaded as usual, so declining leaves the browser exactly as it was.
        var panicTriggerPending = false
        if (intent?.action == INTENT_PANIC_TRIGGER) {
            setIntent(null)
            intent = null
            panicTriggerPending = true
        }
        if (launchedFromHistory) {
            intent = null
        }
        // Load our tabs
        // TODO: Consider not reloading our session if it is already loaded.
        // That could be the case notably when the activity is restarted after theme change in settings
        // However that would require we careful setup our UI anew from an already loaded session
        tabsManager.setupTabs()
        if (panicTriggerPending) {
            // Once the window exists, so the dialog has something to attach to and the
            // tabs behind it are already restored.
            window.decorView.post { confirmPanicClean() }
        }

        // Enable swipe to refresh
        iTabViewContainerFront.setOnRefreshListener {
            tabsManager.currentTab?.reload()
            mainHandler.postDelayed({ iTabViewContainerFront.isRefreshing = false }, 1000)   // Stop the loading spinner after one second
        }

        iTabViewContainerBack.setOnRefreshListener {
            tabsManager.currentTab?.reload()
            // Assuming this guys will be in front when refreshing
            mainHandler.postDelayed({ iTabViewContainerFront.isRefreshing = false }, 1000)   // Stop the loading spinner after one second
        }
        // TODO: define custom transitions to make flying in and out of the tool bar nicer
        //ui_layout.layoutTransition.setAnimator(LayoutTransition.DISAPPEARING, ui_layout.layoutTransition.getAnimator(LayoutTransition.CHANGE_DISAPPEARING))
        // Disabling animations which are not so nice
        iBinding.uiLayout.layoutTransition.disableTransitionType(LayoutTransition.CHANGE_DISAPPEARING)
        iBinding.uiLayout.layoutTransition.disableTransitionType(LayoutTransition.CHANGE_APPEARING)


        setupButtonMore()
    }

    /**
     *
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun setupButtonMore() {

        iBindingToolbarContent.buttonMore.setOnClickListener {
            // Without that handler we don't get audio feedback on F(x)tec Pro
            // On TV there is no touch input, so the remote select key reaches this click
            // listener (the GestureDetector below only reacts to MotionEvent). Open the menu
            // here or the button would only play its ripple without doing anything.
            if (packageManager.hasSystemFeature("android.software.leanback")) {
                showMenuMain()
            }
        }

        val menuSwipeDetector = GestureDetectorCompat(this, object : GestureDetector.SimpleOnGestureListener() {

            override fun onDoubleTapEvent(e: MotionEvent): Boolean {
                Timber.d("onDoubleTapEvent menu")
                showMenuWebPage()
                return true
            }

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                Timber.d("onSingleTapUp menu")
                showMenuMain()
                return true
            }

//            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
//                Timber.d("onSingleTapConfirmed menu")
//                showMenuMain()
//                return true
//            }

            override fun onFling(event1: MotionEvent?, event2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {

                if (event1==null) {
                    return false
                }

                // No swipe when too long
                if ((event2.eventTime - event1.eventTime) > kMaxSwipeTime) {
                    return false
                }
                //Timber.d("onFling: $event1 $event2")
                val dX = abs(event1.x - event2.x)
                val dY = abs(event1.y - event2.y)
                Timber.d("onFling menu: $velocityX ; $velocityY : $dX ; $dY : $kMinSwipeDistance ; $kMaxSwipeDistance")
                if (dY > kMinSwipeDistance && dX < kMaxSwipeDistance) {
                    showMenuWebPage()
                    return true
                }
                return false
            }
        })

        iBindingToolbarContent.buttonMore.setOnTouchListener { v, event ->
            // Press feedback lives here rather than via pressScale(): that helper installs
            // its own touch listener, which would replace this one and take the
            // swipe-down-to-open-menu gesture with it.
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> PremiumAnimations.applySpringFeedback(v, true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    PremiumAnimations.applySpringFeedback(v, false)
            }
            if (menuSwipeDetector.onTouchEvent(event)) {
                v.performClick()
                // Set focus to menu button
                v.requestFocus()
                return@setOnTouchListener true
            }
            false
        }
    }

    /**
     *
     */
    fun easyTabSwitcherStart() {
        iBinding.fabInclude.fabContainer.isVisible = true
        iEasyTabSwitcherWasUsed = false
        cancelDisableFabsCountdown()
        tabSwitchStart()
    }

    /**
     *
     */
    fun easyTabSwitcherBack() {
        iEasyTabSwitcherWasUsed = true
        restartDisableFabsCountdown()
        tabSwitchBack()
        tabSwitchApply(true)
    }

    /**
     *
     */
    fun easyTabSwitcherForward() {
        iEasyTabSwitcherWasUsed = true
        restartDisableFabsCountdown()
        tabSwitchForward()
        tabSwitchApply(false)
    }

    // Make sure we will show our popup menu at some point
    private var iPopupMenuTries: Int = 0
    private val kMaxPopupMenuTries: Int = 5

    /**
     * Show popup menu once our virtual keyboard is hidden.
     * This was designed so that popup menu does not remain in the middle of the screen once virtual keyboard is hidden,
     * notably when using toolbars at the bottom option.
     */
    private fun doOnceVirtualKeyboardIsGone(runnable: Runnable) {
        // Check if virtual keyboard is showing and if we have another try to wait for it to close
        if (inputMethodManager.isVirtualKeyboardVisible() && iPopupMenuTries<kMaxPopupMenuTries) {
            // Increment our tries counter
            iPopupMenuTries++
            // Open our menu with a slight delay giving enough time for our virtual keyboard to close
            mainHandler.postDelayed({ doOnceVirtualKeyboardIsGone(runnable) }, 100)
        } else {
            //Display our popup menu instantly
            runnable.run()
            // Reset tries counter for the next time around
            iPopupMenuTries = 0
        }
    }

    /**
     *
     */
    private fun closePanelTabs() {
        iBinding.drawerLayout.closeDrawer(getTabDrawer())
        tabsDialog.dismiss()
    }

    /**
     *
     */
    private fun closePanelBookmarks() {
        iBinding.drawerLayout.closeDrawer(getBookmarkDrawer())
        bookmarksDialog.dismiss()
    }

    /**
     * Used to create or recreate our tabs view according to current settings.
     */
    private fun createTabsView() {

        verticalTabBar = configPrefs.verticalTabBar
        tabBarInDrawer = configPrefs.tabBarInDrawer
        // Which configuration actually loaded. The config prefs live in a portrait- or
        // landscape-specific file rather than the default one, so "my pref was ignored" is
        // far more often "a different file was read" — say which.
        Timber.d("createTabsView: verticalTabBar=$verticalTabBar tabBarInDrawer=$tabBarInDrawer "
                + "prefs=${configPrefs.javaClass.simpleName}")

        // Was needed when resizing on Windows 11 and changing from horizontal to vertical tab bar
        mainHandler.postDelayed( {closePanels()},100)

        // Remove existing tab view if any
        (tabsView as View?)?.removeFromParent()
        // Instantiate our view
        tabsView = if (verticalTabBar) {
            TabsDrawerView(this)
        } else {
            TabsDesktopView(this)
        }
        createTabsDialog()
        // Add it to proper parent
        addTabsViewToParent()

        buttonSessions = (tabsView as View).findViewById(R.id.action_sessions)

        if (verticalTabBar) {
            iBindingToolbarContent.tabsButton.isVisible = true
            iBindingToolbarContent.homeButton.isVisible = false
            iBinding.toolbarInclude.tabBarContainer.isVisible = false
            iBinding.layoutTabsLeft.isVisible = !tabBarInDrawer && !swapBookmarksAndTabs
            iBinding.layoutTabsRight.isVisible = !tabBarInDrawer && swapBookmarksAndTabs
            //iBinding.leftDrawer.isVisible = tabBarInDrawer
            //iBinding.rightDrawer.isVisible = tabBarInDrawer
        } else {
            iBindingToolbarContent.tabsButton.isVisible = false
            iBindingToolbarContent.homeButton.isVisible = true
            iBinding.toolbarInclude.tabBarContainer.isVisible = true
            iBinding.layoutTabsLeft.isVisible = false
            iBinding.layoutTabsRight.isVisible = false
            //iBinding.leftDrawer.isVisible = true
            //iBinding.rightDrawer.isVisible = true
        }

        // The search screen hides the tab count and the bolt. This method also runs
        // on configuration changes (the keyboard opening is one), so re-apply the
        // search chrome or those buttons pop back while the search screen is open.
        if (iSearchOverlay?.isShowing == true) {
            setSearchModeChrome(true)
        }
    }

    /**
     * Add our tabs view to proper parent according to current configuration and settings.
     * Parent can be the bottom sheet dialog, one of our side drawers, or the tab bar container.
     * We are also taking care of checking which parent is currently the current to make sure we do not take action if not needed.
     */
    private fun addTabsViewToParent() {
        val v = (tabsView as View)
        // Use bottom sheet if desired unless tab bar is always on screen, vertically or horizontally
        if (verticalTabBar && tabBarInDrawer && userPreferences.useBottomSheets) {
            // Check if our tabs list already belongs to our bottom sheet
            if (tabsDialog.findViewById<ViewGroup>(R.id.tabs_list) != v.findViewById<ViewGroup>(R.id.tabs_list)) {
                // It was not found, just put it there then
                v.removeFromParent()
                tabsDialog.setContentView(v)
            }
        } else {
            // Check if our tab view is already in place
            if (v.parent != getTabBarContainer()) {
                // It was not, lets put it there then
                v.removeFromParent()
                getTabBarContainer().addView(v)
            }
        }
    }

    private fun getBookmarksContainer(): ViewGroup = if (swapBookmarksAndTabs) {
        iBinding.leftDrawerContent
    } else {
        iBinding.rightDrawerContent
    }

    /**
     *
     */
    private fun getTabBarContainer(): ViewGroup =
            if (verticalTabBar) {
                if (swapBookmarksAndTabs) {
                    if (tabBarInDrawer) {
                        iBinding.rightDrawerContent
                    } else {
                        iBinding.layoutTabsRight
                    }
                } else {
                    if (tabBarInDrawer) {
                        iBinding.leftDrawerContent
                    } else {
                        iBinding.layoutTabsLeft
                    }
                }
            } else {
                iBinding.toolbarInclude.tabBarContainer
            }

    private fun getBookmarkDrawer(): View = if (swapBookmarksAndTabs) {
        iBinding.leftDrawer
    } else {
        iBinding.rightDrawer
    }

    private fun getTabDrawer(): View = if (swapBookmarksAndTabs) {
        iBinding.rightDrawer
    } else {
        iBinding.leftDrawer
    }

    /**
     * Ask before a panic trigger erases anything.
     *
     * Any installed app can fire PanicKit's `TRIGGER` ([MainActivity] is exported and the
     * filter needs no permission) and [panicClean] is irreversible: every open tab, every
     * saved session and the history go, then the process exits. A prompt keeps the
     * feature deliberate instead of letting any app drive it.
     */
    fun confirmPanicClean() {
        if (iPanicDialogShowing) {
            return
        }
        iPanicDialogShowing = true
        MaterialAlertDialogBuilder(this)
            .setCancelable(true)
            .setTitle(R.string.panic_trigger_title)
            .setMessage(R.string.panic_trigger_message)
            .setNegativeButton(android.R.string.cancel) { _, _ -> iPanicDialogShowing = false }
            .setOnCancelListener { iPanicDialogShowing = false }
            .setPositiveButton(R.string.panic_trigger_erase) { _, _ ->
                iPanicDialogShowing = false
                panicClean()
            }
            .show()
    }

    protected fun panicClean() {
        Timber.d("Closing browser")
        tabsManager.newTab(this, NoOpInitializer(), NewTabPosition.END_OF_TAB_LIST)
        tabsManager.switchToTab(0)
        sessionsManager.clearAllSavedState()

        historyPageFactory.deleteHistoryPage().subscribe()
        closeBrowser()
        // System exit needed in the case of receiving
        // the panic intent since finish() isn't completely
        // closing the browser
        exitProcess(1)
    }

    private inner class SearchListenerClass : OnKeyListener,
            OnEditorActionListener,
            OnFocusChangeListener,
            SearchView.PreFocusListener,
            SearchView.EditListener {

        override fun onKey(view: View, keyCode: Int, keyEvent: KeyEvent): Boolean {
            when (keyCode) {
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_BUTTON_A -> {
                    // When the field is focused for navigation but not yet editing, let the
                    // key start the edition (handled in SearchView.onKeyDown) rather than
                    // triggering a search straight away.
                    if (!searchView.isEditing) {
                        return false
                    }
                    // Ignore the key up that belongs to the press which just started editing.
                    if (searchView.shouldSwallowConfirmUp()) {
                        return true
                    }
                    // Act on key up only so we don't run the action twice.
                    if (keyEvent.action != KeyEvent.ACTION_UP) {
                        return true
                    }
                    searchView.let {
                        if (it.listSelection == ListView.INVALID_POSITION) {
                            // No suggestion pop up item selected, just trigger a search then
                            inputMethodManager.hideSoftInputFromWindow(it.windowToken, 0)
                            searchTheWeb(it.text.toString())
                        } else {
                            // An item in our selection pop up is selected, just action it
                            doSearchSuggestionAction(it, it.listSelection)
                        }
                    }
                    searchView.cancelEditing()
                    tabsManager.currentTab?.requestFocus()
                    return true
                }
                else -> {
                }
            }
            return false
        }

        override fun onEditorAction(arg0: TextView, actionId: Int, arg2: KeyEvent?): Boolean {
            // hide the keyboard and search the web when the enter key
            // button is pressed
            if (actionId == EditorInfo.IME_ACTION_GO
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || actionId == EditorInfo.IME_ACTION_NEXT
                    || actionId == EditorInfo.IME_ACTION_SEND
                    || actionId == EditorInfo.IME_ACTION_SEARCH
                    || arg2?.action == KeyEvent.KEYCODE_ENTER) {
                searchView.let {
                    inputMethodManager.hideSoftInputFromWindow(it.windowToken, 0)
                    searchTheWeb(it.text.toString())
                }

                searchView.cancelEditing()
                tabsManager.currentTab?.requestFocus()
                return true
            }
            return false
        }

        override fun onFocusChange(v: View, hasFocus: Boolean) {
            val currentView = tabsManager.currentTab

            if (currentView != null) {
                setIsLoading(currentView.progress < 100)

                if (!hasFocus) {
                    updateToolBarText()
                } else if (hasFocus) {
                    // Focusing for navigation shows the label; the URL only appears once the
                    // edition starts (see onEditStart).
                    if (!(v as SearchView).isEditing) {
                        showLabel()
                    }
                }
            }

            if (!hasFocus) {
                iBindingToolbarContent.addressBarInclude.searchSslStatus.updateVisibilityForContent()
                searchView.let {
                    inputMethodManager.hideSoftInputFromWindow(it.windowToken, 0)
                }
            } else {
                // Sync the SSL icon with whatever the field is showing.
                if ((v as SearchView).isEditing) {
                    iBindingToolbarContent.addressBarInclude.searchSslStatus.visibility = GONE
                } else {
                    iBindingToolbarContent.addressBarInclude.searchSslStatus.updateVisibilityForContent()
                }
            }
        }

        override fun onEditStart() {
            showUrl()
            iBindingToolbarContent.addressBarInclude.searchSslStatus.visibility = GONE
            postEditStartGuard()
            showSearchOverlay()
        }

        override fun onEditEnd() {
            // Leaving edit mode: show the label and restore the SSL icon.
            hideSearchOverlay()
            showLabel()
            iBindingToolbarContent.addressBarInclude.searchSslStatus.updateVisibilityForContent()
        }

        override fun onPreFocus() {
            // SL: hopefully not needed anymore
            // That was never working with keyboard
            //val currentView = tabsManager.currentTab ?: return
            //val url = currentView.url
            //if (!url.isSpecialUrl()) {
            //    if (searchView.hasFocus() == false) {
            //        searchView.setText(url)
            //    }
            //}
        }
    }

    /**
     *
     */
    private fun currentUrl() : String {
        val currentView = tabsManager.currentTab ?: return ""
        return currentView.url
    }

    // ── Full-screen search overlay ────────────────────────────────────────────

    /**
     * Open the full-screen search overlay, seeded with whatever the address field is
     * showing (the decoded URL or the page's search query, per [showUrl]). It
     * replaces the field's suggestion popup, so that popup is suppressed for as long
     * as the overlay is up. The tab count, bolt and reload buttons hide while it is
     * up; Cancel and the engine circle take their place on the bar.
     */
    private fun showSearchOverlay() {
        val overlay = iSearchOverlay ?: return
        if (overlay.isShowing) return
        searchView.isSuggestionPopupSuppressed = true
        searchView.dismissDropDown()
        setSearchModeChrome(true)
        overlay.show(searchView.text.toString(), searchOverlayPage())
    }

    /** Dismiss the overlay and restore the field's own suggestion popup. */
    private fun hideSearchOverlay() {
        searchView.isSuggestionPopupSuppressed = false
        iSearchOverlay?.hide()
        setSearchModeChrome(false)
    }

    /**
     * The bar changes while the search screen is up: Cancel replaces the tab count
     * and the bolt, reload steps aside, and the engine circle appears (spec §2).
     */
    private fun setSearchModeChrome(searchMode: Boolean) {
        with(iBindingToolbarContent) {
            animateBarControl(searchCancel, searchMode)
            // Tabs and home follow the tab-bar style (see createTabsView): the tab count
            // belongs to drawer-style tabs, home to the desktop-style tab strip. Search
            // mode hides whichever one the current style shows — and nothing in browse
            // mode may resurrect the other one.
            animateBarControl(tabsButton, !searchMode && configPrefs.verticalTabBar)
            animateBarControl(homeButton, !searchMode && !configPrefs.verticalTabBar)
            animateBarControl(buttonMore, !searchMode)
            animateBarControl(addressBarInclude.searchEngineIcon, searchMode)
            if (searchMode) {
                animateBarControl(buttonReload, false)
                // ✕ shows whenever the field carries text, including the URL/query
                // the field was seeded with on open.
                setSearchClearVisible(searchView.text?.isNotEmpty() == true)
            } else {
                // Reload has its own rule (pull-to-refresh hides it unless loading):
                // hand control back to it instead of forcing it visible.
                updateReloadButton()
                // The ✕ belongs to the search screen and to nothing else. Leaving it up
                // here is what left a stray close glyph sitting in the address field while
                // browsing — the bar kept showing a control that no longer did anything.
                setSearchClearVisible(false)
            }
            // Search mode changes WHICH controls the bar shows, never the bar's chrome:
            // the surface, hairline and ink are owned by applyHatchPillChrome() in both
            // modes, so the bar does not lose its surface the moment the keyboard opens.
            floatingToolbarCard.cardElevation = 0f
        }
    }

    /**
     * Fade a bar control in or out, and settle its definitive visibility when the fade ends.
     *
     * The end listener is the ONLY thing that sets GONE, and it reconciles against the latest
     * *requested* state rather than the state captured when the fade started. That distinction
     * matters: the reload button's visibility depends on whether the current page can scroll,
     * which changes underneath the animation. Deciding from the captured state left the button
     * visible-but-transparent — still reserving its 48dp in the row while drawing nothing, so
     * the bar had a mysterious empty hole where the reload icon should be.
     */
    private fun fadeBarControl(view: View, visible: Boolean, duration: Long, shrinkTo: Float? = null) {
        iBarControlWanted[view] = visible
        // Publish the new intent BEFORE cancelling: cancelling runs the previous end listener,
        // which must see the new state or it will collapse a control we are about to show.
        view.animate().cancel()

        if (visible) {
            if (view.visibility != View.VISIBLE) {
                view.alpha = 0f
                if (shrinkTo != null) {
                    view.scaleX = shrinkTo
                    view.scaleY = shrinkTo
                }
                view.isVisible = true
            }
            view.animate().alpha(1f)
                .apply { if (shrinkTo != null) scaleX(1f).scaleY(1f) }
                .setDuration(duration)
                .setInterpolator(DecelerateInterpolator())
                .setListener(null)
                .start()
        } else {
            view.animate().alpha(0f)
                .apply { if (shrinkTo != null) scaleX(shrinkTo).scaleY(shrinkTo) }
                .setDuration(duration)
                .setInterpolator(AccelerateInterpolator())
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (iBarControlWanted[view] == true) {
                            // A show request landed mid-fade: finish showing, don't hide.
                            view.alpha = 1f
                            if (shrinkTo != null) {
                                view.scaleX = 1f
                                view.scaleY = 1f
                            }
                            view.isVisible = true
                        } else {
                            view.isVisible = false
                            // Reset alpha/scale on the way out. A GONE view is neither laid
                            // out nor drawn, so these cost nothing visually — but several
                            // call sites flip a control straight back to VISIBLE without
                            // going through this helper (setupPullToRefresh does exactly
                            // that for the reload button). Leaving alpha at 0 meant those
                            // showed an invisible button, and it also added `alpha=0.0` to
                            // the `dumpsys activity top` view line that the device tests
                            // parse to read the button's state.
                            view.alpha = 1f
                            if (shrinkTo != null) {
                                view.scaleX = 1f
                                view.scaleY = 1f
                            }
                        }
                    }
                })
                .start()
        }
    }

    /** Fade a bar control in or out (no scaling). */
    private fun animateBarControl(view: View, visible: Boolean) =
        fadeBarControl(view, visible, kBarControlMs)

    /**
     * Show or hide the address field's clear control. It lives inside the field, so it has
     * to fade and shrink in place: appearing instantly shifted the URL text sideways under
     * the user's eyes the moment they started typing.
     */
    private fun setSearchClearVisible(visible: Boolean) =
        fadeBarControl(
            iBindingToolbarContent.addressBarInclude.searchClear,
            visible,
            kSearchClearMs,
            kSearchClearFromScale
        )

    /** What the overlay should know about the current page, or null when there is none. */
    private fun searchOverlayPage(): SearchOverlayController.CurrentPage? {
        val tab = tabsManager.currentTab ?: return null
        val url = tab.url
        if (url.isNullOrEmpty() || url.isSpecialUrl()) return null
        return SearchOverlayController.CurrentPage(
            url = url,
            title = tab.title.orEmpty(),
            displayText = AddressInput.displayFor(url)
        )
    }

    /**
     * The overlay asked to be dismissed (close button, scrim tap, cancel): put the
     * field back into navigation mode on the page label, like a normal cancel.
     */
    private fun cancelSearchOverlay() {
        searchView.isSuggestionPopupSuppressed = false
        searchView.cancelEditing()
    }

    /**
     * Handle BACK while the overlay is up, mirroring the address field's two-stage
     * model: the first press only hides the keyboard, the second cancels the edition.
     * Returns true when the press was consumed.
     */
    private fun handleSearchOverlayBack(): Boolean {
        val overlay = iSearchOverlay ?: return false
        if (!overlay.isShowing) return false
        // Stage 1 hides the keyboard, stage 2 cancels. Use the overlay's real IME
        // visibility: the overlay's field keeps focus once the keyboard is gone, so
        // isAcceptingText() would stay true and swallow every further BACK.
        if (overlay.isKeyboardVisible) {
            overlay.hideKeyboard()
        } else {
            cancelSearchOverlay()
        }
        return true
    }

    /**
     *
     */
    private fun currentHost(): String {
        return Uri.parse(currentUrl()).host.toString()
    }



    /**
     * Called when search view gains focus
     */
    private fun showUrl() {
        val currentView = tabsManager.currentTab ?: return
        val url = currentView.url
        if (!url.isSpecialUrl()) {
            // Show the page's own URL, percent-decoded. A search-results page used
            // to surface its previous query here, which made opening a fresh search
            // look pre-filled with a stale query.
            searchView.setText(AddressInput.decodeForDisplay(url))
        }
        else {
            // Special URLs like home page and history just show search field then
            searchView.setText("")
        }
    }

    /**
     * Show the address bar idle text: the site name (e.g. "anilist.co"), or the user's chosen
     * toolbar label for special URLs (home page, history, ...). The full URL is only shown
     * once the edition starts (see onEditStart / showUrl).
     */
    private fun showLabel() {
        val tab = tabsManager.currentTab
        if (tab == null || tab.url.isSpecialUrl()) {
            // No tab or special URL: fall back to the user's configured label.
            searchView.setText(getHeaderInfoText(userPreferences.toolbarLabel), false)
        } else {
            // Web page: show just the site name so the address bar stays compact.
            searchView.setText(Utils.getDisplayDomainName(tab.url), false)
        }
    }

    /**
     * On Android TV the leanback IME delivers stale commits that wipe the URL right after
     * entering edit mode. Check 150 ms later and restore if needed; all stale commits arrive
     * within ~50 ms so this window is always sufficient.
     */
    private fun postEditStartGuard() {
        searchView.isEditGuarded = true
        // 400 ms clears two problems in one shot:
        //   touch — super.onTouchEvent places the cursor at the tap point; we run after it.
        //   TV    — the leanback IME fires onShown at ~288 ms and can wipe the URL; we run after it.
        mainHandler.postDelayed({                if (searchView.isEditing) {
                    if (searchView.text.isNullOrEmpty()) {
                        val url = tabsManager.currentTab?.url ?: return@postDelayed
                        if (!url.isSpecialUrl()) showUrl()
                    }
                    searchView.selectAll()
                    // Select everything but keep the cursor at the START, so the URL
                    // shows from its beginning and typing replaces it (spec §3).
                    searchView.text?.let { searchView.setSelection(it.length, 0) }
                }
            searchView.isEditGuarded = false
        }, 400)
    }

    // ── Download progress pill (Hatch design) ──────────────────────────────────
    // While a file is downloading, a small mint pill sits at the end of the address
    // bar showing live progress ("42%", or the filename when the size is unknown).
    // Tapping it opens the downloads list.
    //
    // The pill, its DownloadManager poller and the matching ongoing notification
    // live in [apex.browser.download.DownloadProgressController]; the activity
    // only forwards the two events DownloadHandler and the download broadcasts
    // raise. Keeping it out of this class is part of the ongoing decomposition,
    // see docs/features/activity-decomposition.md.

    private val iSystemDownloadManager by lazy {
        getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    }

    /** Created on first use so a session that never downloads allocates nothing. */
    private var iDownloadProgress: DownloadProgressController? = null

    private fun downloadProgress(): DownloadProgressController =
        iDownloadProgress ?: DownloadProgressController(
            context = this,
            channelId = { CHANNEL_ID },
            pill = {
                if (::iBindingToolbarContent.isInitialized) {
                    iBindingToolbarContent.addressBarInclude.downloadProgressPill
                } else {
                    null
                }
            },
            onPillClick = { openDownloads() },
            onLabelChanged = { label ->
                // Feed the iOS Compose toolbar
                apexIosUiController?.downloadFileNameState?.value = label
            },
            onProgressChanged = { progress ->
                apexIosUiController?.downloadProgressState?.value = progress
            },
            downloadsIntent = {
                Utils.getIntentForDownloads(this, userPreferences.downloadDirectory)
            }
        ).also { iDownloadProgress = it }

    /**
     * Start showing download progress for [aId] in the address bar.
     * Called from [apex.browser.download.DownloadHandler] once a download is enqueued.
     */
    fun showDownloadProgressForId(aId: Long, aFilename: String) {
        downloadProgress().show(aId, aFilename)
    }

    /**
     * Retire the pill when the download identified by [aId] finished (success or
     * failure). No-op for any other id so unrelated completions don't hide a live one.
     */
    fun hideDownloadProgressForId(aId: Long) {
        iDownloadProgress?.hide(aId)
    }

    var drawerOpened : Boolean = false
    var drawerOpening : Boolean = false
    var drawerClosing : Boolean = false

    private inner class DrawerLocker : DrawerLayout.DrawerListener {

        override fun onDrawerClosed(v: View) {
            drawerOpened = false
            drawerClosing = false
            drawerOpening = false

            // Trying to sort out our issue with touch input reaching through drawer into address bar
            //toolbar_layout.isEnabled = true

            // This was causing focus problems when switching directly from tabs drawer to bookmarks drawer
            //currentTabView?.requestFocus()

            if (userPreferences.lockedDrawers) return; // Drawers remain locked
            val tabsDrawer = getTabDrawer()
            val bookmarksDrawer = getBookmarkDrawer()

            if (v === tabsDrawer) {
                iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, bookmarksDrawer)
            } else if (verticalTabBar) {
                iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, tabsDrawer)
            }

        }

        override fun onDrawerOpened(v: View) {

            drawerOpened = true
            drawerClosing = false
            drawerOpening = false

            // Trying to sort out our issue with touch input reaching through drawer into address bar
            //toolbar_layout.isEnabled = false

            if (userPreferences.lockedDrawers) return; // Drawers remain locked

            val tabsDrawer = getTabDrawer()
            val bookmarksDrawer = getBookmarkDrawer()

            if (v === tabsDrawer) {
                iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, bookmarksDrawer)
            } else {
                iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, tabsDrawer)
            }
        }

        override fun onDrawerSlide(v: View, arg: Float) = Unit

        override fun onDrawerStateChanged(arg: Int) {

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                return;
            }

            // Make sure status bar icons have the proper color set when we start opening and closing a drawer
            // We set status bar icon color according to current theme
            if (arg == ViewDragHelper.STATE_SETTLING) {
                if (!drawerOpened) {
                    drawerOpening = true
                    // Make sure icons on status bar remain visible
                    // We should really check the primary theme color and work out its luminance but that should do for now
                    window.setStatusBarIconsColor(!isDarkTheme() && !userPreferences.useBlackStatusBar)
                }
                else {
                    drawerClosing = true
                    // Restore previous system UI visibility flag
                    setToolbarColor()
                }
            }
        }
    }


    private fun lockDrawers()
    {
        iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, getTabDrawer())
        iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, getBookmarkDrawer())
    }

    private fun unlockDrawers()
    {
        iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, getTabDrawer())
        iBinding.drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED, getBookmarkDrawer())
    }


    /**
     * Set toolbar color corresponding to the current tab
     */
    private fun setToolbarColor()
    {
        val currentView = tabsManager.currentTab
        if (isColorMode() && currentView != null && currentView.htmlMetaThemeColor!=Color.TRANSPARENT && !currentView.darkMode) {
            // Web page does specify theme color, use it much like Google Chrome does
            mainHandler.post {applyToolbarColor(currentView.htmlMetaThemeColor)}
        }
        else if (isColorMode() && currentView?.favicon != null && !currentView.darkMode) {
            // Web page has favicon, use it to extract page theme color
            changeToolbarBackground(currentView.favicon, Color.TRANSPARENT, null)
        } else {
            // That should be the primary color from current theme
            mainHandler.post {applyToolbarColor(primaryColor)}
        }
    }

    /**
     *
     */
    private fun initFullScreen() {
        isFullScreen = configPrefs.hideToolBar
    }



    /**
     * Setup our tool bar as collapsible or always-on according to orientation and user preferences.
     * Also manipulate our layout according to toolbars-at-bottom user preferences.
     *
     * TODO: Configuration parameter should not be needed. Remove it at some point
     */
    private fun setupToolBar(configuration: Configuration) {
        initFullScreen()
        initializeToolbarHeight(configuration)
        showActionBar()
        setToolbarColor()
        setFullscreenIfNeeded()

        // Put our toolbar where it belongs, top or bottom according to user preferences
        iBinding.toolbarInclude.apply {
            if (configPrefs.toolbarsBottom) {

                // Move search bar to the bottom
                iBinding.findInPageInclude.root.let {
                    it.removeFromParent()?.addView(it)
                }

                // Move toolbar to the bottom
                root.removeFromParent()?.addView(root)
                (root.layoutParams as? androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams)?.apply {
                    gravity = android.view.Gravity.BOTTOM
                }

                // Rearrange it so that it is upside down
                // Put tab bar at the bottom
                tabBarContainer.removeFromParent()?.addView(tabBarContainer)
                // Put progress bar at the top
                progressView.removeFromParent()?.addView(progressView, 0)
                // Take care of tab drawer if any
                (tabsView as? TabsDrawerView)?.apply {
                    // Put our tab list on top then to push toolbar to the bottom
                    iBinding.tabsList.removeFromParent()?.addView(iBinding.tabsList, 0)
                    // Use reversed layout from bottom to top
                    (iBinding.tabsList.layoutManager as? LinearLayoutManager)?.apply {
                        reverseLayout = true
                        // Fix broken scroll to item
                        //stackFromEnd = true
                    }
                }

                // Take care of bookmarks drawer
                (bookmarksView as? BookmarksDrawerView)?.apply {
                    // Put our list on top then to push toolbar to the bottom
                    iBinding.listBookmarks.removeFromParent()?.addView(iBinding.listBookmarks, 0)
                    // Use reversed layout from bottom to top
                    (iBinding.listBookmarks.layoutManager as? LinearLayoutManager)?.reverseLayout = true
                }

                // Deal with session menu
                if (configPrefs.verticalTabBar && !configPrefs.tabBarInDrawer) {
                    iMenuSessions.animationStyle = R.style.AnimationMenuDesktopBottom
                } else {
                    iMenuSessions.animationStyle = R.style.AnimationMenuBottom
                }
                (iMenuSessions.iBinding.recyclerViewSessions.layoutManager as? LinearLayoutManager)?.apply {
                    reverseLayout = true
                    stackFromEnd = true
                }
                // Move sessions menu toolbar to the bottom
                iMenuSessions.iBinding.toolbar.apply{removeFromParent()?.addView(this)}

                // Setup custom menu for bottom toolbars
                iMenuCustom.setupToolbarLayout()

                // Set search dropdown anchor to avoid gap
                searchView.dropDownAnchor = R.id.address_bar_include

                // Floating Action Buttons at the bottom
                iBinding.fabInclude.fabContainer.apply {setGravityBottom(layoutParams as CoordinatorLayout.LayoutParams)}

                // FAB tab close button at the bottom
                iBinding.fabInclude.fabTabClose.apply {setGravityBottom(layoutParams as LinearLayout.LayoutParams)}

                // ctrlTabBack at the top
                iBinding.fabInclude.fabBack.apply{removeFromParent()?.addView(this, 0)}
            } else {
                // Move search in page to top
                iBinding.findInPageInclude.root.let {
                    it.removeFromParent()?.addView(it, 0)
                }
                // Move toolbar to the top
                root.removeFromParent()?.addView(root, 0)
                //iBinding.uiLayout.addView(root, 0)
                // Rearrange it so that it is the right way up
                // Put tab bar at the bottom
                tabBarContainer.removeFromParent()?.addView(tabBarContainer, 0)
                // Put progress bar at the top
                progressView.removeFromParent()?.addView(progressView)
                // Take care of tab drawer if any
                (tabsView as? TabsDrawerView)?.apply {
                    // Put our tab list at the bottom
                    iBinding.tabsList.removeFromParent()?.addView(iBinding.tabsList)
                    // Use straight layout from top to bottom
                    (iBinding.tabsList.layoutManager as? LinearLayoutManager)?.apply {
                        reverseLayout = false
                        //stackFromEnd = false
                    }
                    // We don't need that spacer now
                    //iBinding.tabsListSpacer.isVisible = false
                }

                // Take care of bookmarks drawer
                (bookmarksView as? BookmarksDrawerView)?.apply {
                    // Put our list at the bottom
                    iBinding.listBookmarks.removeFromParent()?.addView(iBinding.listBookmarks)
                    // Use reversed layout from bottom to top
                    (iBinding.listBookmarks.layoutManager as? LinearLayoutManager)?.reverseLayout = false
                }

                // Deal with session menu
                if (configPrefs.verticalTabBar && !configPrefs.tabBarInDrawer) {
                    iMenuSessions.animationStyle = R.style.AnimationMenuDesktopTop
                } else {
                    iMenuSessions.animationStyle = R.style.AnimationMenu
                }
                (iMenuSessions.iBinding.recyclerViewSessions.layoutManager as? LinearLayoutManager)?.apply {
                    reverseLayout = false
                    stackFromEnd = false
                }
                // Move sessions menu toolbar to the top
                iMenuSessions.iBinding.toolbar.apply{removeFromParent()?.addView(this, 0)}

                // Setup custom menu for top toolbars
                iMenuCustom.setupToolbarLayout()

                // Set search dropdown anchor to avoid gap
                searchView.dropDownAnchor = R.id.toolbar_include

                // Floating Action Buttons at the top
                iBinding.fabInclude.fabContainer.apply {setGravityTop(layoutParams as CoordinatorLayout.LayoutParams)}

                // FAB tab close button at the bottom
                iBinding.fabInclude.fabTabClose.apply {setGravityTop(layoutParams as LinearLayout.LayoutParams)}

                // ctrlTabBack at the bottom
                iBinding.fabInclude.fabBack.apply{removeFromParent()?.addView(this)}
            }
        }
    }

    /**
     *
     */
    private fun setupToolBar() {
        // Back and forward are real controls in the two-row bar (navigation row), so they
        // must NOT be hidden here. (In the old single-row bar they were 0x0 DataBinding
        // stubs and this used to hide them.)
        //
        // The desktop tab shelf owns its own action-cluster visibility (TabsDesktopView
        // hides it when the strip is too narrow), so nothing to do for it here.
    }

    private fun initializePreferences() {

        // TODO layout transition causing memory leak
        //        iBinding.contentFrame.setLayoutTransition(new LayoutTransition());

        val currentSearchEngine = searchEngineProvider.provideSearchEngine()
        searchText = currentSearchEngine.queryUrl

        updateCookiePreference().subscribeOn(diskScheduler).subscribe()
    }

    public override fun onWindowVisibleToUserAfterResume() {
        super.onWindowVisibleToUserAfterResume()
    }

    fun actionFocusTextField() {
        if (!isToolBarVisible()) {
            showActionBar()
        }
        searchView.requestFocus()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            keyDownStartTime = System.currentTimeMillis()
            mainHandler.postDelayed(longPressBackRunnable, ViewConfiguration.getLongPressTimeout().toLong())
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            mainHandler.removeCallbacks(longPressBackRunnable)
            if (System.currentTimeMillis() - keyDownStartTime > ViewConfiguration.getLongPressTimeout()) {
                return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    // For CTRL+TAB implementation
    private var iRecentTabIndex = -1;

    private var iCapturedRecentTabsIndices : Set<WebPageTab>? = null

    private fun tabSwitchInProgress() = iRecentTabIndex!=-1

    private fun copyRecentTabsList()
    {
        // Fetch snapshot of our recent tab list
        iCapturedRecentTabsIndices = tabsManager.iRecentTabs.toSet()
        iRecentTabIndex = iCapturedRecentTabsIndices?.size?.minus(1) ?: -1
        //Timber.d("Recent indices snapshot: iCapturedRecentTabsIndices")
    }

    /**
     * Initiate Ctrl + Tab session if one is not already started.
     */
    private fun tabSwitchStart()
    {
        if (iCapturedRecentTabsIndices==null)
        {
            copyRecentTabsList()
        }
    }

    /**
     * Reset ctrl + tab session if one was started.
     * Typically used when creating or deleting tabs.
     */
    private fun tabSwitchReset()
    {
        if (iCapturedRecentTabsIndices!=null)
        {
            copyRecentTabsList()
        }
    }

    /**
     * Stop ctrl + tab session.
     * Typically when the ctrl key is released.
     */
    private fun tabSwitchStop()
    {
        iCapturedRecentTabsIndices?.let {
            // Replace our recent tabs list by putting our captured one back in place making sure the selected tab is going back on top
            // See: https://github.com/Slion/Fulguris/issues/56
            tabsManager.iRecentTabs = it.toMutableSet()
            val tab = tabsManager.iRecentTabs.elementAt(iRecentTabIndex)
            tabsManager.iRecentTabs.remove(tab)
            tabsManager.iRecentTabs.add(tab)
        }

        iRecentTabIndex = -1;
        iCapturedRecentTabsIndices = null;
        //Timber.d("CTRL+TAB: Reset")
    }

    /**
     * Apply pending tab switch
     */
    private fun tabSwitchApply(aGoingBack: Boolean) {
        iCapturedRecentTabsIndices?.let {
            if (iRecentTabIndex >= 0) {
                // We worked out which tab to switch to, just do it now
                tabsManager.tabChanged(tabsManager.indexOfTab(it.elementAt(iRecentTabIndex)), false, aGoingBack)
                //mainHandler.postDelayed({tabsManager.tabChanged(tabsManager.indexOfTab(it.elementAt(iRecentTabIndex)))}, 300)
            }
        }
    }

    /**
     * Switch back to previous tab
     */
    private fun tabSwitchBack() {
        iCapturedRecentTabsIndices?.let {
            iRecentTabIndex--
            if (iRecentTabIndex<0) iRecentTabIndex=it.size-1
        }
    }

    /**
     * Switch forward to previous tab
     */
    private fun tabSwitchForward() {
        iCapturedRecentTabsIndices?.let {
            iRecentTabIndex++
            if (iRecentTabIndex >= it.size) iRecentTabIndex = 0
        }
    }

    // Needed to workaround that WSA bug:
    // https://github.com/Slion/Fulguris/issues/484
    var iCtrlLeftDown: Boolean = false
    var iCtrlRightDown: Boolean = false

    /**
     * Manage our key events.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {

        //Timber.d("dispatchKeyEvent $event")

        // Android TV cursor gets first dibs on key events. In particular the media
        // play/pause toggle must be intercepted here, before it can reach a page's MediaSession
        // (e.g. a playing video), and D-pad presses drive the cursor rather than focus navigation.
        if (::iCursorController.isInitialized && iCursorController.dispatchKeyEvent(event)) {
            return true
        }

        // When the Compose search overlay is open, trap D-pad up/down/reverse-enter so the
        // visible rows (a LazyColumn list) keep their D-pad focus and never escape to the
        // web view behind them. ENTER (or DPAD_CENTER) selects the focused row; UP/DOWN move
        // the row focus index without letting the focus slip out of the overlay.
        if (event.action == KeyEvent.ACTION_DOWN && apexIosUiController?.isSearchOverlayOpen() == true) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    val direction = if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) -1 else 1
                    if (apexIosUiController?.moveSearchOverlaySelection(direction) == true) return true
                }
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (apexIosUiController?.confirmSearchOverlaySelection() == true) return true
                }
            }
        }

        // Hardware media keys drive the current page's video (short-press). Long-press play/pause
        // was already claimed above for the cursor toggle, and while the cursor is on
        // fast-forward/rewind are claimed for wheel scroll; whatever falls through here seeks/plays the video.
        if (handleMediaKey(event)) {
            return true
        }

        if (event.action == KeyEvent.ACTION_UP && (event.keyCode==KeyEvent.KEYCODE_CTRL_LEFT||event.keyCode==KeyEvent.KEYCODE_CTRL_RIGHT)) {

            // Keep track of CTRL states
            if (event.keyCode == KeyEvent.KEYCODE_CTRL_LEFT) iCtrlLeftDown = false
            if (event.keyCode == KeyEvent.KEYCODE_CTRL_RIGHT) iCtrlRightDown = false

            // Exiting CTRL+TAB mode
            tabSwitchStop()
        }

        // Keyboard shortcuts
        if (event.action == KeyEvent.ACTION_DOWN) {

            // Used this to debug control usage on emulator as both ctrl and alt just don't work on emulator
            //val isCtrlOnly  = if (Build.PRODUCT.contains("sdk")) { true } else KeyEvent.metaStateHasModifiers(event.metaState, KeyEvent.META_CTRL_ON)
            val isCtrlOnly  = KeyEvent.metaStateHasModifiers(event.metaState, KeyEvent.META_CTRL_ON)
            val isShiftOnly  = KeyEvent.metaStateHasModifiers(event.metaState, KeyEvent.META_SHIFT_ON)
            val isCtrlShiftOnly  = KeyEvent.metaStateHasModifiers(event.metaState, KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON)
            // TODO: Should we enforce that? I guess it should not break F(x)tec Pro� when using proper keyboard driver.
            val noMods  = KeyEvent.metaStateHasModifiers(event.metaState, 0)

            when (event.keyCode) {

                // Find next or previous in page
                KeyEvent.KEYCODE_F3 -> {
                    if (isShiftOnly) {
                        tabsManager.currentTab?.findPrevious()
                    } else if (isCtrlOnly) {
                        // Ctrl + F3 means use current selection to perform a search
                        // We fetch current selection from WebView using JavaScript
                        // TODO: Move JavaScript to WebViewEx
                        Timber.w("evaluateJavascript: text selection extraction")
                        currentTabView?.evaluateJavascript("(function(){return window.getSelection().toString()})()",
                                ValueCallback<String> {
                                    aSelection ->
                                    // Our selection is within double quotes
                                    if (aSelection.length >= 3) {
                                        // Remove our quotes
                                        val hint = aSelection.subSequence(1,aSelection.length-1).toString()
                                        // Set our search query
                                        tabsManager.currentTab?.searchQuery = hint
                                        // Trigger our search
                                        findInPage()
                                    }
                                })
                    } else {
                        tabsManager.currentTab?.findNext()
                    }
                    return true
                }
                // Toggle status bar visibility
                KeyEvent.KEYCODE_F10 -> {
                    setFullscreen(!statusBarHidden, false)
                    return true
                }
                // Toggle tool bar visibility
                KeyEvent.KEYCODE_F11 -> {
                    toggleToolBar()
                    return true
                }
                // Reload current tab
                KeyEvent.KEYCODE_F5 -> {
                    // Refresh current tab
                    tabsManager.currentTab?.reload()
                    return true
                }

                // Shortcut to focus text field
                KeyEvent.KEYCODE_F6 -> {
                    actionFocusTextField()
                    return true
                }

                // Move forward if WebView has focus
                KeyEvent.KEYCODE_FORWARD -> {
                    if (tabsManager.currentTab?.webView?.hasFocus() == true && tabsManager.currentTab?.canGoForward() == true) {
                        currentTabGoForward()
                        return true
                    }
                }

                // Keep track of CTRL states
                KeyEvent.KEYCODE_CTRL_LEFT -> iCtrlLeftDown = true
                KeyEvent.KEYCODE_CTRL_RIGHT -> iCtrlRightDown = true


                // This is actually being done in onBackPressed and doBackAction
                //KeyEvent.KEYCODE_BACK -> {
                //    if (tabsManager.currentTab?.webView?.hasFocus() == true && tabsManager.currentTab?.canGoBack() == true) {
                //        tabsManager.currentTab?.goBack()
                //        return true
                //    }
                //}
            }

            if (isCtrlOnly) {
                // Ctrl + tab number for direct tab access
                tabsManager.let {
                    if (KeyEvent.KEYCODE_0 <= event.keyCode && event.keyCode <= KeyEvent.KEYCODE_9) {
                        val nextIndex = if (event.keyCode > it.last() + KeyEvent.KEYCODE_1 || event.keyCode == KeyEvent.KEYCODE_0) {
                            // Go to the last tab for 0 or if not enough tabs
                            it.last()
                        } else {
                            // Otherwise access any of the first nine tabs
                            event.keyCode - KeyEvent.KEYCODE_1
                        }
                        tabsManager.tabChanged(nextIndex,false, false)
                        return true
                    }
                }
            }

            if (isCtrlShiftOnly) {
                // Ctrl + Shift + session number for direct session access
                tabsManager.let {
                    if (KeyEvent.KEYCODE_0 <= event.keyCode && event.keyCode <= KeyEvent.KEYCODE_9) {
                        val nextIndex = if (event.keyCode > sessionsManager.sessions().count() + KeyEvent.KEYCODE_1 || event.keyCode == KeyEvent.KEYCODE_0) {
                            // Go to the last session if not enough sessions or KEYCODE_0
                            sessionsManager.sessions().count()-1
                        } else {
                            // Otherwise access any of the first nine sessions
                            event.keyCode - KeyEvent.KEYCODE_1
                        }
                        tabsManager.switchToSession(sessionsManager.sessions()[nextIndex].name)
                        return true
                    }
                }
            }

            // CTRL+TAB for tab cycling logic
            if ((event.isCtrlPressed || iCtrlLeftDown || iCtrlRightDown) && event.keyCode == KeyEvent.KEYCODE_TAB) {

                // Entering CTRL+TAB mode
                tabSwitchStart()

                iCapturedRecentTabsIndices?.let{

                    // Reversing can be done with those three modifiers notably to make it easier with two thumbs on F(x)tec Pro1
                    if (event.isShiftPressed or event.isAltPressed or event.isFunctionPressed) {
                        // Go forward one tab
                        tabSwitchForward()
                        tabSwitchApply(false)
                    } else {
                        // Go back one tab
                        tabSwitchBack()
                        tabSwitchApply(true)
                    }

                    //Timber.d("Switching to $iRecentTabIndex : $iCapturedRecentTabsIndices")

                }

                //Timber.d("Tab: down discarded")
                return true
            }

            when {
                isCtrlOnly -> when (event.keyCode) {
                    KeyEvent.KEYCODE_F -> {
                        // Search in page
                        findInPage()
                        return true
                    }
                    KeyEvent.KEYCODE_T -> {
                        // Open new tab
                        if (isIncognito()) {
                            tabsManager.newTab(
                                incognitoPageInitializer,
                                true
                            )
                        } else{
                            tabsManager.newTab(
                                homePageInitializer,
                                true
                            )
                        }
                        tabSwitchReset()
                        return true
                    }
                    KeyEvent.KEYCODE_D -> {
                        // Duplicate tab
                        tabsManager.currentTab?.let {
                            tabsManager.newTab(FreezableBundleInitializer(TabModelFromBundle(it.saveState())),true)
                            tabSwitchReset()
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_F4,
                    KeyEvent.KEYCODE_W -> {
                        // Close current tab
                        tabsManager.let { tabsManager.deleteTab(it.indexOfCurrentTab()) }
                        tabSwitchReset()
                        return true
                    }
                    KeyEvent.KEYCODE_Q -> {
                        // Close browser
                        closeBrowser()
                        return true
                    }
                    // Mostly there because on F(x)tec Pro1 F5 switches off keyboard backlight
                    KeyEvent.KEYCODE_R -> {
                        // Refresh current tab
                        tabsManager.currentTab?.reload()
                        return true
                    }
                    // Show tab drawer displaying all pages
                    KeyEvent.KEYCODE_P -> {
                        toggleTabs()
                        return true
                    }
                    // Meritless shortcut matching Chrome's default
                    KeyEvent.KEYCODE_L -> {
                        actionFocusTextField()
                        return true
                    }
                    KeyEvent.KEYCODE_B -> {
                        executeAction(R.id.action_add_bookmark)
                        return true
                    }
                    // Text zoom in and out
                    // TODO: persist that setting per tab?
                    KeyEvent.KEYCODE_MINUS -> tabsManager.currentTab?.webView?.apply {
                        settings.textZoom = Math.max(settings.textZoom - 5, MIN_BROWSER_TEXT_SIZE)
                        application.toast(getText(R.string.size).toString() + ": " + settings.textZoom + "%")
                        return true
                    }
                    KeyEvent.KEYCODE_EQUALS -> tabsManager.currentTab?.webView?.apply {
                        settings.textZoom = Math.min(settings.textZoom + 5, MAX_BROWSER_TEXT_SIZE)
                        application.toast(getText(R.string.size).toString() + ": " + settings.textZoom + "%")
                        return true
                    }
                }

                isCtrlShiftOnly -> when (event.keyCode) {
                    KeyEvent.KEYCODE_T -> {
                        toggleTabs()
                        return true
                    }
                    KeyEvent.KEYCODE_S -> {
                        toggleSessions()
                        return true
                    }
                    KeyEvent.KEYCODE_B -> {
                        toggleBookmarks()
                        return true
                    }
                    // Text zoom in and out
                    // TODO: persist that setting per tab?
                    KeyEvent.KEYCODE_MINUS -> tabsManager.currentTab?.webView?.apply {
                        settings.textZoom = Math.max(settings.textZoom - 1, MIN_BROWSER_TEXT_SIZE)
                        application.toast(getText(R.string.size).toString() + ": " + settings.textZoom + "%")
                    }
                    KeyEvent.KEYCODE_EQUALS -> tabsManager.currentTab?.webView?.apply {
                        settings.textZoom = Math.min(settings.textZoom + 1, MAX_BROWSER_TEXT_SIZE)
                        application.toast(getText(R.string.size).toString() + ": " + settings.textZoom + "%")
                    }
                }

                event.keyCode == KeyEvent.KEYCODE_SEARCH -> {
                    // The address bar is the Compose bottom-bar pill, and it has no
                    // "navigation focus" state: the only editable surface is the search
                    // overlay's text field. SEARCH therefore opens that overlay and puts
                    // the caret in it — the same path as tapping the pill — so a hardware
                    // keyboard or a TV remote can actually type a URL. Requesting focus on
                    // the legacy SearchView did nothing: the native toolbar is hidden
                    // (createToolbar sets toolbarInclude.toolbar.isVisible = false).
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        apexIosUiController?.openSearch()
                    }
                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    /**
     * Route analog joystick / gamepad-stick motion to the cursor while the cursor is on.
     * When the cursor is off we defer to the default handling (return of super), which lets the
     * framework synthesize D-pad keys from joystick HAT motion for normal focus navigation.
     */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (::iCursorController.isInitialized && iCursorController.onGenericMotionEvent(event)) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    /**
     * Used to skip the undo tab close option for empty tabs we closed automatically
     */
    private var skipNextTabClosedSnackbar : Boolean = false

    /**
     * Set before entering PiP so that onPause can skip pausing the current tab.
     * Needed because onPause fires before isInPictureInPictureMode becomes true.
     */
    private var isPipRequested = false

    /**
     * Used to close empty tab after opening download link or launching app.
     */
    fun closeCurrentTabIfEmpty() {
        // Had to delay that otherwise we could get there too early on the url still contains the download link
        // URL is later on reset to null by WebView internal mechanics.
        mainHandler.postDelayed({
            // Should we also check if the page history is empty?
            if (currentTabView?.url.isNullOrBlank()) {
                skipNextTabClosedSnackbar = true
                tabsManager.deleteTab(tabsManager.indexOfCurrentTab())
            }
        }, 500);
    }


    /**
     *
     */
    override fun executeAction(@IdRes id: Int): Boolean {

        val currentView = tabsManager.currentTab
        val currentUrl = currentView?.url

        when (id) {
            android.R.id.home -> {
                if (showingBookmarks()) {
                    closePanelBookmarks()
                }
                return true
            }
            R.id.action_back -> {
                if (currentView?.canGoBack() == true) {
                    currentTabGoBack()
                }
                return true
            }
            R.id.action_forward -> {
                if (currentView?.canGoForward() == true) {
                    currentTabGoForward()
                }
                return true
            }
            R.id.action_add_to_homescreen -> {
                if (currentView != null
                        && currentView.url.isNotBlank()
                        && !currentView.url.isSpecialUrl()) {
                    HistoryEntry(currentView.url, currentView.title).also {
                        Utils.createShortcut(this, it, currentView.favicon)
                        Timber.d("Creating shortcut: ${it.title} ${it.url}")
                    }
                }
                return true
            }
            R.id.action_new_tab -> {
                if (isIncognito()) {
                    tabsManager.newTab(
                        incognitoPageInitializer,
                        true
                    )
                } else {
                    tabsManager.newTab(
                        homePageInitializer,
                        true
                    )
                }
                return true
            }
            R.id.action_reload -> {
                if (searchView.hasFocus()) {
                    // SL: Not sure why?
                    searchView.setText("")
                } else {
                    refreshOrStop()
                }
                return true
            }
            R.id.action_force_reload -> {
                // Force reload bypasses cache to get fresh content from server
                tabsManager.currentTab?.reload(aForce = true)
                return true
            }
            R.id.action_launch_app -> {
                // Launch external app with current URL
                tabsManager.currentTab?.url?.let { url ->
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    // Exclude this app from the chooser
                    intent.setPackage(null)

                    // Get list of apps that can handle this URL
                    val resolveInfos = packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                    val availableApps = resolveInfos.filter { it.activityInfo.packageName != packageName }

                    when (availableApps.size) {
                        0 -> {
                            // No apps available, defensive
                            snackbar(R.string.message_no_app_available)
                        }
                        1 -> {
                            // Only one app, launch it directly
                            intent.setPackage(availableApps[0].activityInfo.packageName)
                            startActivity(intent)
                        }
                        else -> {
                            // Multiple apps, show chooser
                            startActivity(android.content.Intent.createChooser(intent, getString(R.string.action_launch_app)))
                        }
                    }
                }
                return true
            }
            R.id.action_pip -> {
                enterPipMode()
                return true
            }
            R.id.action_toggle_cursor -> {
                toggleCursor()
                return true
            }
            R.id.action_incognito -> {
                startActivity(IncognitoActivity.createIntent(this))
                overridePendingTransition(R.anim.slide_up_in, R.anim.fade_out_scale)
                return true
            }
            R.id.action_share -> {
                shareUrl(currentUrl, currentView?.title)
                return true
            }
            R.id.action_bookmarks -> {
                openBookmarks()
                return true
            }
            R.id.action_exit -> {
                closeBrowser()
                return true
            }
            R.id.action_copy -> {
                if (currentUrl != null && !currentUrl.isSpecialUrl()) {
                    clipboardManager.copyToClipboard(currentUrl)
                    snackbar(R.string.message_link_copied)
                }
                return true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                return true
            }
            R.id.action_history -> {
                openHistory()
                return true
            }
            R.id.action_downloads -> {
                openDownloads()
                return true
            }
            R.id.action_add_bookmark -> {
                if (currentUrl != null && !currentUrl.isSpecialUrl()) {
                    addBookmark(currentView.title, currentUrl)
                }
                return true
            }
            R.id.action_find -> {
                findInPage()
                return true
            }

            R.id.action_translate -> {
                // Get our local
                val locale = apex.browser.locale.LocaleUtils.requestedLocale(userPreferences.locale)
                // For most languages Google just wants the two letters code
                // Using the full language tag such as fr-FR will actually prevent Google translate�
                // �to display the target language name even though the translation is actually working
                var languageCode = locale.language
                val languageTag = locale.toLanguageTag()
                // For chinese however, Google translate expects the full language tag
                if (languageCode == "zh") {
                    languageCode = languageTag
                }

                // TODO: Have a settings option to translate in new tab
                tabsManager.loadUrlInCurrentView("https://translate.google.com/translate?sl=auto&tl=$languageCode&u=$currentUrl")
                // TODO: support other translation providers?
                //tabsManager.loadUrlInCurrentView("https://www.translatetheweb.com/?from=&to=$locale&dl=$locale&a=$currentUrl")
                return true
            }

            R.id.action_print -> {
                currentTabView?.print()
                return true
            }
            R.id.action_reading_mode -> {
                if (currentUrl != null) {
                    ReadingActivity.launch(this, currentUrl, false)
                }
                return true
            }
            R.id.action_restore_page -> {
                tabsManager.recoverClosedTab()
                return true
            }
            R.id.action_restore_all_pages -> {
                tabsManager.recoverAllClosedTabs()
                return true
            }

            R.id.action_close_all_tabs -> {
                // TODO: consider just closing all tabs
                // TODO: Confirmation dialog
                //closeBrowser()
                //tabsManager.closeAllTabs()
                tabsManager.closeAllOtherTabs()
                return true
            }

            R.id.action_show_homepage -> {
                if (userPreferences.homepageInNewTab) {
                    if (isIncognito()) {
                        tabsManager.newTab(incognitoPageInitializer, true)
                    } else {
                        tabsManager.newTab(homePageInitializer, true)
                    }
                } else {
                    // Why not through presenter We need some serious refactoring at some point
                    tabsManager.currentTab?.loadHomePage()
                }
                closePanels()
                return true
            }

            R.id.action_toggle_desktop_mode -> {
                tabsManager.currentTab?.apply {
                    toggleDesktopUserAgent()
                    reload()
                }
                return true
            }

            R.id.action_toggle_dark_mode -> {
                tabsManager.currentTab?.apply {
                    toggleDarkMode()
                    // Calling setToolbarColor directly from here causes that old bug with WebView not resizing when hiding toolbar and not showing newly loaded WebView to resurface.
                    // Even doing a post does not fix it. However doing a long enough postDelayed does the trick.
                    mainHandler.postDelayed({ setToolbarColor() }, 100)
                }
                return true
            }

            R.id.action_block -> {

                abpUserRules.allowPage(Uri.parse(tabsManager.currentTab?.url), !iMenuCustom.iBinding.menuItemAdBlock.isChecked)
                tabsManager.currentTab?.reload()
                return true
            }

            R.id.action_sessions -> {
                // Show sessions menu
                showSessions()
                return true
            }

            else -> return false
        }
    }

    // By using a manager, adds a bookmark and notifies third parties about that
    private fun addBookmark(title: String, url: String) {
        val bookmark = Bookmark.Entry(url, title, 0, Bookmark.Folder.Root)
        bookmarksDialogBuilder.showAddBookmarkDialog(this, this, bookmark)
    }

    private fun deleteBookmark(title: String, url: String) {
        bookmarkManager.deleteBookmark(Bookmark.Entry(url, title, 0, Bookmark.Folder.Root))
                .subscribeOn(databaseScheduler)
                .observeOn(mainScheduler)
                .subscribe { boolean ->
                    if (boolean) {
                        handleBookmarksChange()
                    }
                }
    }


    /**
     * Do find in page actions
     */
    private fun doFindInPage() {
        iBinding.findInPageInclude.searchQuery.let {
            it.requestFocus()
            // Crazy workaround to get the virtual keyboard to show, Android FFS
            // See: https://stackoverflow.com/a/7784904/3969362
            mainHandler.postDelayed({
                // Emulate tap to open up soft keyboard if needed
                it.simulateTap()
                // That will trigger our search, see addTextChangedListener
                it.setText(tabsManager.currentTab?.searchQuery)
                // Move cursor to the end of our text
                it.setSelection(it.length())
            }, 100)
        }
    }

    /**
     * Two code path depending on whether our search view is already visible.
     * See: https://github.com/Slion/Fulguris/issues/402
     */
    private fun findInPage() {
        iBinding.findInPageInclude.apply {
            if (root.isVisible) {
                // View is already visible
                doFindInPage()
            } else {
                // Wait for view to be visible
                searchQuery.doOnLayout {
                    doFindInPage();
                }
                root.isVisible = true
            }
        }
    }

    /**
     * Tell if the current tab is loading.
     * Backed by [WebPageTab.isLoading], which is driven by the page lifecycle so that stale
     * or out-of-order WebView progress reports cannot make the stop button stick or flicker.
     */
    private fun isLoading() : Boolean = tabsManager.currentTab?.isLoading ?: false

    /**
     * Enable or disable pull-to-refresh according to user preferences and state
     */
    private fun setupPullToRefresh(configuration: Configuration) {
        if (!configPrefs.pullToRefresh) {
            // User does not want to use pull to refresh
            iTabViewContainerFront.isEnabled = false
            iBindingToolbarContent.buttonReload.visibility = View.VISIBLE
            return
        }

        // Disable pull to refresh if no vertical scroll as it bugs with frame internal scroll
        // See: https://github.com/Slion/Lightning-Browser/projects/1
        iTabViewContainerFront.isEnabled = currentTabView?.canScrollVertically()?:false
        updateReloadButton()
    }

    /**
     * Drive the reload/stop button from the current tab's real loading state.
     *
     * The glyph morphs rather than snapping (see [animateReloadIcon]), and the button fades
     * rather than popping. With pull-to-refresh on, an idle scrollable page hides this
     * button and the address field takes the freed width; a hard visibility flip made that
     * reflow read as the bar glitching.
     */
    private fun updateReloadButton() {
        val button = iBindingToolbarContent.buttonReload
        val loading = isLoading()
        val shouldShow = !iTabViewContainerFront.isEnabled || loading

        // The icon always tracks the real state, whatever the visibility ends up being.
        animateReloadIcon(if (loading) R.drawable.ic_action_delete else R.drawable.ic_action_refresh)

        // fadeBarControl keeps the shared bookkeeping and settles visibility from the latest
        // request, so a page whose scrollability flips mid-fade cannot strand the button at
        // alpha 0 while it still holds its slot in the row.
        fadeBarControl(button, shouldShow, kReloadVisibilityMs)
    }

    /**
     * Morph the reload/stop glyph: a quarter turn away from the viewer, the icon swap hidden
     * at 90 degrees, then a quarter turn back. Only the drawable changes, so the button's hit
     * area, ripple and colour filter are untouched, and the two halves total ~200 ms — a
     * state change the user reads as one motion.
     *
     * The previous attempt at this used a legacy [android.view.animation.Animation] and was
     * abandoned because the button became unresponsive. A view Animation keeps driving the
     * view's transform while the surrounding LinearLayout runs its own layout-change
     * animations, and the two fight. ViewPropertyAnimator is driven by the render thread, is
     * cancelled and restarted safely, and never intercepts touch dispatch.
     */
    private fun animateReloadIcon(@DrawableRes target: Int) {
        val button = iBindingToolbarContent.buttonReload
        if (iReloadIconRes == target) return
        // First paint, or the system has animations off: nothing to morph from, just set it.
        val first = iReloadIconRes == 0
        iReloadIconRes = target
        if (first || !animationsEnabled()) {
            button.animate().cancel()
            button.rotationY = 0f
            button.setImageResource(target)
            return
        }

        button.animate().cancel()
        button.animate()
            .rotationY(90f)
            .scaleX(0.85f)
            .scaleY(0.85f)
            .setDuration(kReloadMorphHalfMs)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                button.setImageResource(target)
                button.rotationY = -90f
                button.animate()
                    .rotationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(kReloadMorphHalfMs + 40)
                    .setInterpolator(SpringInterpolators.GENTLE)
                    .start()
            }
            .start()
    }

    /** Whether the system's animator duration scale allows animations at all. */
    private fun animationsEnabled(): Boolean =
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

    /**
     * Reset our tab bar if needed.
     * Notably used after configuration change.
     */
    private fun setupTabBar(configuration: Configuration): Boolean {
        // Check if our tab bar style changed
        if (verticalTabBar!=configPrefs.verticalTabBar
                || tabBarInDrawer!=configPrefs.tabBarInDrawer
                // Our bottom sheets dialog needs to be recreated with proper window decor state, with or without status bar that is.
                // Looks like that was also needed for the bottom sheets top padding to be in sync? Go figure�
                || userPreferences.useBottomSheets) {
            // We either coming or going to desktop like horizontal tab bar, tabs panel should be closed then
            mainHandler.post {closePanelTabs()}
            // Tab bar style changed recreate our tab bar then
            createTabsView()
            tabsView?.tabsInitialized()
            mainHandler.postDelayed({ tryScrollToCurrentTab() }, 1000)
            return true
        }

        return false
    }

    /**
     * Tells if web page color should be applied to tool and status bar
     */
    override fun isColorMode(): Boolean = false // userPreferences.colorModeEnabled

    override fun getTabModel(): TabsManager = tabsManager

    // TODO: That's not being used anymore
    override fun showCloseDialog(position: Int) {
        if (position < 0) {
            return
        }
        BrowserDialog.show(this, R.string.dialog_title_close_browser,
                DialogItem(title = R.string.close_tab) {
                    tabsManager.deleteTab(position)
                },
                DialogItem(title = R.string.close_other_tabs) {
                    tabsManager.closeAllOtherTabs()
                },
                DialogItem(title = R.string.close_all_tabs, onClick = this::closeBrowser)
        )
    }

    /**
     * From [WebBrowser].
     */
    override fun notifyTabViewRemoved(position: Int) {
        Timber.d("Notify Tab Removed: $position")
        tabsView?.tabRemoved(position)

        if (userPreferences.onTabCloseShowSnackbar && !skipNextTabClosedSnackbar) {
            // Notify user a tab was closed with an option to recover it
            makeSnackbar(
                    getString(R.string.notify_tab_closed), Snackbar.LENGTH_SHORT, if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM)
                    .setAction(R.string.button_undo) {
                        tabsManager.recoverClosedTab()
                    }.show()
        }
        skipNextTabClosedSnackbar = false
    }

    /**
     * From [WebBrowser].
     */
    override fun notifyTabViewAdded() {
        Timber.d("Notify Tab Added")
        tabsView?.tabAdded()
    }

    /**
     * From [WebBrowser].
     *
     */
    override fun notifyTabViewChanged(position: Int) {
        Timber.d("Notify Tab Changed: $position")
        tabsView?.tabChanged(position)
        setToolbarColor()
        setupPullToRefresh(resources.configuration)
    }

    /**
     * From [WebBrowser].
     */
    override fun notifyTabViewInitialized() {
        Timber.d("Notify Tabs Initialized")
        tabsView?.tabsInitialized()
    }

    /**
     * TODO: Defined both in [WebBrowser] and [WebBrowser]
     * Sort out that mess.
     */
    override fun updateSslState(sslState: SslState) {
        iBindingToolbarContent.addressBarInclude.searchSslStatus.setImageDrawable(createSslDrawableForState(sslState))

        if (!searchView.hasFocus()) {
            iBindingToolbarContent.addressBarInclude.searchSslStatus.updateVisibilityForContent()
        }
    }

    private fun ImageView.updateVisibilityForContent() {
        drawable?.let { visibility = VISIBLE } ?: run { visibility = GONE }
    }

    /**
     * Called when a standalone bottom sheet (e.g. the link long-press menu shown by
     * [apex.browser.dialog.LightningDialogBuilder.showLinkMenuSheet]) is dismissed.
     * A sheet steals window focus, which suspends the cursor; its own dismissal is the
     * reliable "closed" signal. Mirrors the iBottomSheet.observers hook in onCreate.
     */
    fun onSheetDismissed() {
        if (::iCursorController.isInitialized) iCursorController.resumeCursor()
    }

    /**
     *
     */
    override fun onPageStarted(aTab: WebPageTab) {
        // A new document replaced the one that may have entered homepage immersive mode
        // (e.g. the homepage pack editor was left or reloaded). Never keep the toolbar
        // suppressed for the page that follows it.
        if (iHomepageImmersiveTab === aTab) {
            iHomepageImmersiveTab = null
        }
        if (tabsManager.currentTab==aTab) {
            setTaskDescription()
            apexIosUiController?.onPageStarted()
            // A fresh page load is starting: cancel any pending auto-hide so the countdown
            // only runs once this new page is fully loaded.
            cancelHideToolBarTimeout()
        }

        // SL: Is this being called way too many times?
        doTabUpdate(aTab)
        // SL: Putting this here to update toolbar background color was a bad idea
        // That somehow freezes the WebView after switching between a few tabs on F(x)tec Pro1 at least (Android 9)
        //initializePreferences()

    }

    /**
     *
     */
    override fun onTabChangedUrl(aTab: WebPageTab) {
        Timber.d("onTabChangedUrl")

        if (tabsManager.currentTab==aTab) {
            setTaskDescription()
            updateNavigationButtons()
            updateToolBarText()
            // Assuming we don't need that for now
            // TODO: Clean-up properly
            //bookmarksView?.handleUpdatedUrl(url)
        }
    }

    /**
     *
     */
    override fun onTabChanged(aTab: WebPageTab) {
        Timber.d("onTabChanged")

        if (tabsManager.currentTab==aTab) {
            setTaskDescription()
            if (aTab.isLoading) {
                // Switched to a page that is still loading: keep the progress indicator honest
                // and wait for it to finish before counting.
                apexIosUiController?.onPageStarted()
                cancelHideToolBarTimeout()
            }
            // Deliberately no re-arm here: this callback also fires on plain tab-state changes
            // (onPageFinished, which can happen several times for one load, and theme-color
            // reports), and re-arming from it kept restarting the countdown on busy pages until
            // it never completed. Switching to an already-loaded tab is covered by the web view
            // gaining focus in setTabView, which re-arms the countdown.
        }

        // SL: Is this being called way too many times?
        doTabUpdate(aTab)
        // SL: Putting this here to update toolbar background color was a bad idea
        // That somehow freezes the WebView after switching between a few tabs on F(x)tec Pro1 at least (Android 9)
        //initializePreferences()

        // Should only run when the activity is first started with an intent
        // Only then can we create tab from external app on startup otherwise it is opened before we switch to the current tab
        intent?.let {
            // Make sure we don't go recursive by clearing our intent before calling doOnNewIntent
            intent = null
            // Check for fullscreen shortcut flag before the intent reference is lost
            val isFullscreenShortcut = it.getBooleanExtra(apex.browser.utils.Utils.EXTRA_FULLSCREEN_SHORTCUT, false)
            // Without post the intent tab was still opened below the current tab on start-up and the recycler list view was showing two current tabs
            // It would work fine without delay but adding the delay makes sure user gets a glimpse at the tab animation
            mainHandler.postDelayed( {
                doOnNewIntent(it, isIncognito())
                // Enter app mode if launched from a home-screen shortcut
                if (isFullscreenShortcut) {
                    mainHandler.postDelayed({ enterAppMode() }, 300)
                }
            // Even with half second extra delay animation would not trigger on HONOR Magic V2 so we settled for 1 second
            // Largish delay is fine here as this is only the edge case where a tab is opened from external app while Apex is not running
            }, if (userPreferences.onTabChangeShowAnimation) userPreferences.onTabChangeAnimationDuration.toLong()+1000 else 0)
        }
    }

    /**
     *
     */
    override fun onTabChangedIcon(aTab: WebPageTab) {
        if (tabsManager.currentTab==aTab) {
            setTaskDescription()
        }

        // TODO: optimize for icon only update
        doTabUpdate(aTab)
    }

    /**
     *
     */
    override fun onTabChangedTitle(aTab: WebPageTab) {
        if (tabsManager.currentTab==aTab) {
            setTaskDescription()
            updateToolBarText()
        }

        // TODO: optimize for title only update
        doTabUpdate(aTab)
    }


    /**
     *
     */
    private fun doTabUpdate(aTab: WebPageTab) {
        notifyTabViewChanged(tabsManager.indexOfTab(aTab))
    }


    private var iTappedTab : WebPageTab? = null

    /**
     *
     */
    override fun onSingleTapUp(aTab: WebPageTab) {
        if (aTab!=tabsManager.currentTab) {
            return
        }

        // TODO: Discard anchor links hit? Like the one from BBC menu drawer.
        aTab.webView?.hitTestResult?.let {
            Timber.i("onSingleTapUp: ${it.type}")
            if (it.type==SRC_ANCHOR_TYPE || it.type==SRC_IMAGE_ANCHOR_TYPE) {
                // Remember the tapped tab and we will start animation if that results in a page load from onProgressChanged with short delay
                // GitHub page navigation notably needed more 600ms from tap progress notification
                iTappedTab = aTab
                mainHandler.postDelayed({
                    iTappedTab = null
                },1000)
                // Animate our tab
//                if (iTabAnimator==null && userPreferences.onPageStartedShowAnimation && aTab.isLoading) {
//                    animateTabFlipLeft(iTabViewContainerFront)
//                }
            }
        }
    }

    /**
     * Update state of page navigation buttons both in toolbar and in menu.
     * TODO: This is called too often for my liking.
     * Funny enough it's called through [WebBrowserActivity.setToolbarColor].
     * Just calling it from [WebBrowserActivity.onTabChangedUrl] will fail to update correctly.
     * Notably when going through YouTube.com page history.
     */
    private fun updateNavigationButtons() {
        //Timber.d("updateNavigationButtons")
        // Manage back and forward buttons state on our main toolbar
        tabsManager.currentTab?.apply {
            // We set the buttons' color ourselves, so the disabled state is shown by
            // fading them — and that fade is animated (see setNavButtonEnabled): a hard
            // alpha flip reads as the button blinking whenever a page reports its
            // navigation state.
            setNavButtonEnabled(iBindingToolbarContent.buttonActionBack, canGoBack())
            setNavButtonEnabled(iBindingToolbarContent.buttonActionForward, canGoForward())

            // Also update states of menu toolbar
            iMenuCustom.iBinding.menuShortcutBack.isEnabled = canGoBack()
            iMenuCustom.iBinding.menuShortcutForward.isEnabled = canGoForward()
        }
    }

    /**
     * Enable/disable a navigation-row button, cross-fading its alpha to the state's level.
     * Repeated calls with the button already at its target (the common case — this runs on
     * every page/theme update) do nothing, so no animation is ever restarted needlessly.
     */
    private fun setNavButtonEnabled(button: View, enabled: Boolean) {
        button.isEnabled = enabled
        val target = if (enabled) 1f else 0.25f
        if (button.alpha == target) return
        if (!animationsEnabled()) {
            button.alpha = target
            return
        }
        button.animate()
            .alpha(target)
            .setDuration(kNavButtonStateMs)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /**
     *
     */
    fun vibrate() {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (vibrator.hasVibrator()) { // Vibrator availability checking
            /*if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(EFFECT_DOUBLE_CLICK))
                //
            } else*/ if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(50,50,50), intArrayOf(10,0,10), -1))
                //vibrator.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
            }
            else {
                vibrator.vibrate(200) // Vibrate method for below API Level 26
            }
        }
    }

    /**
     *
     */
    private fun swapTabViewsFrontToBack() {
        // Actually move our back frame below our front frame
        iTabViewContainerBack.removeFromParent()?.addView(iTabViewContainerBack,0)
    }


    var iSkipNextSearchQueryUpdate = false

    /**
     * From [WebBrowser].
     * This function is central to browser tab switching.
     * It swaps our previous WebView with our new WebView.
     *
     * [aView] Input is in fact a [WebViewEx].
     */
    override fun setTabView(aView: View, aWasTabAdded: Boolean, aPreviousTabClosed: Boolean, aGoingBack: Boolean) {
        Timber.i("setTabView")
        if (lastTabView == aView) {
            Timber.d("setTabView: tab already set")
            return
        }

        aView.removeFromParent() // Just to be safe

        // Skip tab animation if user does not want it�
        val skipAnimation = !userPreferences.onTabChangeShowAnimation
                // �or if we already have a tab animation running
                || iTabAnimator!=null

        // If we have not swapped our views yet
        if (skipAnimation) {
            // Just perform our layout changes in our front view container then
            // We need to specify the layout params otherwise WebView fails in the strangest way.
            // In fact Web pages using popup and side menu will be broken as those elements background won't render, it'd look just transparent.
            // Issue could be reproduced on firebase console side menu and some BBC consent pop-up
            iTabViewContainerFront.addView(aView,0, MATCH_PARENT)
            lastTabView?.removeFromParent()
            iTabViewContainerFront.resetTarget() // Needed to make it work together with swipe to refresh
            aView.requestFocus()
        } else {
            // Remove place holder
            iPlaceHolder?.removeFromParent()
            // Prepare our back view container then
            iTabViewContainerBack.resetTarget() // Needed to make it work together with swipe to refresh
            // Same as above, make sure you specify layout params when adding you web view
            iTabViewContainerBack.addView(aView, MATCH_PARENT)
            aView.requestFocus()
        }

        // Remove existing focus change observer before we change our tab
        lastTabView?.onFocusChangeListener = null
        // Change our tab
        lastTabView = aView
        // The homepage immersive request belongs to its tab: moving to another tab must
        // release the hidden tool bar, and coming back must restore it. Without this the
        // flag either leaked onto a normal tab or the toolbar stayed hidden on it.
        iHomepageImmersiveTab?.let { immersiveTab ->
            if (tabsManager.currentTab === immersiveTab) {
                if (isToolBarVisible()) {
                    cancelHideToolBarTimeout()
                    doHideToolBar()
                }
            } else if (!isToolBarVisible()) {
                showActionBar()
            }
        }
        aView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            apexIosUiController?.onScroll(scrollY, oldScrollY)
        }
        // Close virtual keyboard if the web view looses focus (e.g. the search field is being
        // edited) and rearm the "Hide tool bar after" countdown when it gains it back.
        currentTabView?.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                if (tabsManager.currentTab?.isLoading != true) {
                    scheduleHideToolBarTimeout()
                }
            } else {
                inputMethodManager.hideSoftInputFromWindow(iBinding.uiLayout.windowToken, 0)
            }
        }
        // Now everything is ready below our image snapshot of current view
        // Last perform our transitions
        if (!skipAnimation) {
            // Swap our variables but not the views yet
            val front = iTabViewContainerBack
            iTabViewContainerBack = iTabViewContainerFront
            iTabViewContainerFront = front
            //
            if (aWasTabAdded) {
                animateTabInScaleUp(iTabViewContainerFront)
            } else if (aPreviousTabClosed) {
                animateTabOutScaleDown(iTabViewContainerBack)
                if (userPreferences.onTabCloseVibrate) {
                    vibrate()
                }
            }
            else {
                //iBinding.imageBelow.isVisible = false // Won't be needed in this case
                if (aGoingBack) {
                    animateTabOutRight(iTabViewContainerBack)
                    animateTabInRight(iTabViewContainerFront)
                } else {
                    animateTabOutLeft(iTabViewContainerBack)
                    animateTabInLeft(iTabViewContainerFront)
                }
            }
        }
        showActionBar()
        // Make sure current tab is visible in tab list
        tryScrollToCurrentTab()
        //mainHandler.postDelayed({ tryScrollToCurrentTab() }, 0)

        // Current tab was already set by the time we get here
        tabsManager.currentTab?.let {
            // Update our find in page UI as needed
            iSkipNextSearchQueryUpdate = true // Make sure we don't redo a search as our UI text is changed
            iBinding.findInPageInclude.searchQuery.setText(it.searchQuery)
            // Set find in page UI visibility
            iBinding.findInPageInclude.root.isVisible = it.searchActive
        }

        updateToolBarText()

        // setTabView swaps our containers without re-evaluating them: the pull-to-refresh
        // enabled state (and thus the reload button) would otherwise still reflect the
        // previous tab's scrollability. Re-evaluate now, and again once the tab
        // transition animation has settled and the new web view has been laid out.
        setupPullToRefresh(resources.configuration)
        mainHandler.postDelayed({ setupPullToRefresh(resources.configuration) }, 600)
    }

    /**
     * Tab transitions animate one view at a time.
     *
     * This used to be `assertNull(iTabAnimator)` from JUnit — a *test* library that was declared
     * as `implementation`, so it shipped inside the APK and threw AssertionFailedError in release
     * builds. Two overlapping tab switches (or a fast double tap) therefore crashed the browser.
     * Finishing the previous animation instead is both safe and what the caller wanted.
     */
    private fun ensureNoTabAnimation() {
        val running = iTabAnimator
        iTabAnimator = null
        running?.cancel()
    }

    /**
     * That's intended to show the user a new tab was created.
     * Premium spring animation: scales up from 0.88 with gentle overshoot.
     */
    private fun animateTabInScaleUp(aTab: View?) {
        ensureNoTabAnimation()
        aTab?.let{
            it.scaleX = 0.88f
            it.scaleY = 0.88f
            it.alpha = 0.6f
            it.removeFromParent()?.addView(it,1)
            iTabAnimator = it.animate()
                    .scaleY(1f)
                    .scaleX(1f)
                    .alpha(1f)
                    .setDuration(userPreferences.onTabChangeAnimationDuration.toLong().coerceAtLeast(200))
                    .setInterpolator(SpringInterpolators.GENTLE)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            aTab.post {
                                it.scaleX = 1f
                                it.scaleY = 1f
                                it.alpha = 1f
                                iTabViewContainerBack.findViewById<WebViewEx>(R.id.web_view)?.apply{
                                     removeFromParent()?.addView(iPlaceHolder)
                                }
                                iTabAnimator = null
                            }
                        }
                    })
        }
    }

    /**
     * Intended to show user a tab was closed.
     * Premium spring animation: scales down with fade and snappy settle.
     */
    private fun animateTabOutScaleDown(aTab: View?) {
        ensureNoTabAnimation()
        aTab?.let{
            iTabAnimator = it.animate()
                    .scaleY(0.92f)
                    .scaleX(0.92f)
                    .alpha(0f)
                    .setDuration(userPreferences.onTabChangeAnimationDuration.toLong().coerceAtLeast(180))
                    .setInterpolator(SpringInterpolators.SNAPPY)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            aTab.post {
                                swapTabViewsFrontToBack()
                                iTabViewContainerBack.findViewById<WebViewEx>(R.id.web_view)?.apply{
                                    removeFromParent()?.addView(iPlaceHolder)
                                    destroyIfNeeded()
                                }
                                it.scaleX = 1.0f
                                it.scaleY = 1.0f
                                it.alpha = 1f
                                iTabAnimator = null
                            }
                        }
                    })
        }
    }


    /**
     * Intended to show user a tab was sent to the background.
     * Premium slide-out with spring physics and subtle alpha fade.
     */
    private fun animateTabOutRight(aTab: View?) {
        ensureNoTabAnimation()
        aTab?.let{
            iTabAnimator = it.animate()
                        .translationX(it.width.toFloat() * 0.35f)
                        .alpha(0.5f)
                        .setDuration(userPreferences.onTabChangeAnimationDuration.toLong().coerceAtLeast(220))
                        .setInterpolator(SpringInterpolators.SNAPPY)
                        .setListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                aTab.post {
                                    swapTabViewsFrontToBack()
                                    it.findViewById<WebViewEx>(R.id.web_view)?.apply {
                                        removeFromParent()?.addView(iPlaceHolder)
                                    }
                                    it.translationX = 0f
                                    it.alpha = 1f
                                    iTabAnimator = null
                                }
                            }
                        })
        }
    }

    /**
     * Intended to show user a tab was sent to the background.
     * Premium slide-out with spring physics and subtle alpha fade.
     */
    private fun animateTabOutLeft(aTab: View?) {
        ensureNoTabAnimation()
        aTab?.let{
            iTabAnimator = it.animate()
                    .translationX(-it.width.toFloat() * 0.35f)
                    .alpha(0.5f)
                    .setDuration(userPreferences.onTabChangeAnimationDuration.toLong().coerceAtLeast(220))
                    .setInterpolator(SpringInterpolators.SNAPPY)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            aTab.post{
                                swapTabViewsFrontToBack()
                                it.findViewById<WebViewEx>(R.id.web_view)?.apply{
                                    removeFromParent()?.addView(iPlaceHolder)
                                }
                                it.translationX = 0f
                                it.alpha = 1f
                                iTabAnimator = null
                            }
                        }
                    })
        }
    }

    /**
     * Animate an incoming tab from the left to the right.
     * Premium spring slide-in with gentle overshoot.
     */
    private fun animateTabInRight(aTab: View?) {
        aTab?.let{
            it.translationX = -it.width.toFloat() * 0.25f
            it.alpha = 0.7f
            it.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(userPreferences.onTabChangeAnimationDuration.toLong().coerceAtLeast(240))
                    .setInterpolator(SpringInterpolators.GENTLE)
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            it.translationX = 0f
                            it.alpha = 1f
                        }
                    })
        }
    }

    /**
     * Animate an incoming tab from the right to the left.
     * Premium spring slide-in with gentle overshoot.
     */
    private fun animateTabInLeft(aTab: View?) {
        aTab?.let{
            it.translationX = it.width.toFloat() * 0.25f
            it.alpha = 0.7f
            it.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(userPreferences.onTabChangeAnimationDuration.toLong().coerceAtLeast(240))
                .setInterpolator(SpringInterpolators.GENTLE)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        it.translationX = 0f
                        it.alpha = 1f
                    }
                })
        }
    }


    /**
     * Used when going forward in tab history
     */
    private fun animateTabFlipLeft(aTab: View?) {
        ensureNoTabAnimation()
        aTab?.let{
            // Adjust camera distance to avoid clipping
            val scale = resources.displayMetrics.density
            it.cameraDistance = it.width * scale * 2
            iTabAnimator = it.animate()
                    .rotationY(360f)
                    .setDuration(userPreferences.onTabBackAnimationDuration.toLong())
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            it.rotationY = 0f
                        //
                        iTabAnimator = null;
                        }
                    })
        }
    }

    /**
     * Used when going back in tab history
     */
    private fun animateTabFlipRight(aTab: View?) {
        ensureNoTabAnimation()

        aTab?.let{
            // Adjust camera distance to avoid clipping
            val scale = resources.displayMetrics.density
            it.cameraDistance = it.width * scale * 2

            iTabAnimator = it.animate()
                    .rotationY(-360f)
                    .setDuration(userPreferences.onTabBackAnimationDuration.toLong())
                    .setListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            it.rotationY = 0f
                        //
                        iTabAnimator = null;
                        }
                    })
        }
    }


    /**
     * Used when going forward in page history
     */
    fun animateTabFlipLeft() {
        if (iTabAnimator==null && userPreferences.onTabBackShowAnimation) {
            animateTabFlipLeft(iTabViewContainerFront)
        }
    }

    /**
     * Used when going backward in page history
     */
    fun animateTabFlipRight() {
        if (iTabAnimator==null && userPreferences.onTabBackShowAnimation) {
            animateTabFlipRight(iTabViewContainerFront)
        }
    }

    /** URL of the media the current page is playing, when it can be saved. */
    private var iMediaDownloadUrl: String? = null
    private var iMediaDownloadMime: String = "video/mp4"

    /**
     * Reveal the download icon in the toolbar.
     *
     * The action lives in the toolbar rather than in a floating pill: it sits with the other
     * page controls, only appears when there is actually something to save, and disappears on
     * navigation so it never becomes dead chrome.
     */
    override fun onMediaDownloadAvailable(url: String, mimeType: String) {
        iMediaDownloadUrl = url
        iMediaDownloadMime = mimeType

        // Feed the iOS Compose toolbar
        apexIosUiController?.let { c ->
            c.downloadActiveState.value = true
            c.downloadProgressState.value = 0f
            c.downloadFileNameState.value = run {
                try {
                    val fn = android.net.Uri.parse(url).path?.substringAfterLast('/')
                    if (!fn.isNullOrBlank()) fn else url
                } catch (_: Exception) { url }
            }
        }

        // Legacy XML toolbar (non-iOS mode)
        if (!::iBindingToolbarContent.isInitialized) {
            return
        }
        iBindingToolbarContent.buttonDownload.isVisible = true
        iBindingToolbarContent.buttonDownload.setOnClickListener {
            val mediaUrl = iMediaDownloadUrl
            if (mediaUrl != null) {
                iBindingToolbarContent.buttonDownload.isVisible = false
                tabsManager.currentTab?.startDetectedDownload(mediaUrl, iMediaDownloadMime)
            }
        }
    }

    override fun onMediaDownloadUnavailable() {
        iMediaDownloadUrl = null
        apexIosUiController?.let { c ->
            c.downloadActiveState.value = false
            c.downloadProgressState.value = 0f
        }
        if (::iBindingToolbarContent.isInitialized) {
            iBindingToolbarContent.buttonDownload.isVisible = false
        }
    }

    /** Called from the iOS Compose toolbar when the user taps the media-save button. */
    fun startDetectedMediaDownload() {
        val url = iMediaDownloadUrl ?: return
        apexIosUiController?.downloadProgressState?.value = 0.02f
        tabsManager.currentTab?.startDetectedDownload(url, iMediaDownloadMime)
    }

    override fun showBlockedLocalFileDialog(onPositiveClick: Function0<Unit>) {
        MaterialAlertDialogBuilder(this)
                .setCancelable(true)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_blocked_local)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_open) { _, _ -> onPositiveClick.invoke() }
                .launch()
    }

    override fun showSnackbar(@StringRes resource: Int) = snackbar(resource, if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM)

    fun showSnackbar(aMessage: String) = snackbar(aMessage, if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM)

    override fun tabCloseClicked(position: Int) {
        tabsManager.deleteTab(position)
    }

    override fun tabClicked(position: Int) {
        // Switch tab
        tabsManager.tabChanged(position,false, false)
        // Keep the drawer open while the tab change animation in running
        // Has the added advantage that closing of the drawer itself should be smoother as the webview had a bit of time to load
        mainHandler.postDelayed({ closePanels() }, 350)
    }

    // This is the callback from 'new tab' button on page drawer
    override fun newTabButtonClicked() {
        // First close drawer
        closePanels()
        // Then slightly delay page loading to give enough time for the drawer to close without stutter
        mainHandler.postDelayed({
            if (isIncognito()) {
                tabsManager.newTab(
                    incognitoPageInitializer,
                    true
                )
            } else {
                tabsManager.newTab(
                    homePageInitializer,
                    true
                )
            }
        }, 300)
    }

    override fun newTabButtonLongClicked() {
        tabsManager.recoverClosedTab()
    }

    override fun bookmarkButtonClicked() {
        val currentTab = tabsManager.currentTab
        val url = currentTab?.url
        val title = currentTab?.title
        if (url == null || title == null) {
            return
        }

        if (!url.isSpecialUrl()) {
            bookmarkManager.isBookmark(url)
                    .subscribeOn(databaseScheduler)
                    .observeOn(mainScheduler)
                    .subscribe { boolean ->
                        if (boolean) {
                            deleteBookmark(title, url)
                        } else {
                            addBookmark(title, url)
                        }
                    }
        }
    }

    override fun bookmarkItemClicked(entry: Bookmark.Entry) {
        if (userPreferences.bookmarkInNewTab) {
            tabsManager.newTab(UrlInitializer(entry.url), true)
        } else {
            tabsManager.loadUrlInCurrentView(entry.url)
        }
        // keep any jank from happening when the drawer is closed after the URL starts to load
        mainHandler.postDelayed({ closePanels() }, 150)
    }

    /**
     * Is that supposed to reload our history page if it changes?
     * Are we rebuilding our history page every time our history is changing?
     * Meaning every time we load a web page?
     * Thankfully not, apparently.
     */
    override fun handleHistoryChange() {
        historyPageFactory
                .buildPage()
                .subscribeOn(databaseScheduler)
                .observeOn(mainScheduler)
                .subscribeBy(onSuccess = { tabsManager.currentTab?.reload() })
    }

    protected fun handleNewIntent(aIntent: Intent) {
        doOnNewIntent(aIntent)
        // If this intent was fired from a home-screen shortcut, enter app mode
        if (aIntent.getBooleanExtra(apex.browser.utils.Utils.EXTRA_FULLSCREEN_SHORTCUT, false)) {
            // Short delay so the tab/webview is ready before we collapse the chrome
            mainHandler.postDelayed({ enterAppMode() }, 300)
        }
    }

    /**
     * Enter standalone "app mode": hides the toolbar and status bar so the
     * web page fills the entire screen, like a native app.  Used when
     * launching a URL from a pinned home-screen shortcut.
     *
     * The user can press Back to navigate and eventually exit, and the
     * existing swipe / scroll re-show logic will bring the toolbar back
     * when needed.
     */
    fun enterAppMode() {
        isFullScreen = true
        doHideToolBar()
        setFullscreen(enabled = true, immersive = false)
        currentTabView?.requestFocus()
    }

    protected fun performExitCleanUp() {
        exitCleanup.cleanUp(tabsManager.currentTab?.webView, this)
    }

    /**
     * Called notably when the device orientation was changed.
     *
     * See: [Activity.onConfigurationChanged]
     */
    override fun onConfigurationChanged(aNewConfig: Configuration) {
        Timber.d("onConfigurationChanged - $configId")
        updateConfigurationSharedPreferences()

        super.onConfigurationChanged(aNewConfig)

        updateConfiguration()

        iMenuCustom.dismiss() // As it won't update somehow
        // Make sure our drawers adjust accordingly
        iBinding.drawerLayout.requestLayout()

    }

    /**
     * The floating pill defines its own height now — two 48dp rows plus the card's own
     * padding (see toolbar_content.xml) — so the holder is wrap_content in every
     * orientation. The per-orientation fixed heights are gone with the single-row bar.
     *
     * What still has to happen on every configuration pass is re-deriving the web
     * content's inset from the bar's actual height, so the last line of a page is never
     * trapped behind the (now taller) bar.
     */
    private fun initializeToolbarHeight(configuration: Configuration) =
            iBinding.uiLayout.doOnLayout {
                iBinding.toolbarInclude.toolbar.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                iBinding.toolbarInclude.toolbar.minimumHeight = 0
                iBinding.toolbarInclude.toolbar.requestLayout()
                updateToolbarContentInset()
            }

    /**
     * Inset the web content by the floating bar's real height so the pill floats over the
     * page without permanently hiding its end. The page stays scrollable behind the bar —
     * this only reserves the space the two-row bar occupies, in whichever direction the
     * user keeps their toolbar.
     *
     * Called whenever the bar's height, visibility or placement can change: after layout
     * (initializeToolbarHeight), on show/hide (showActionBar / doHideToolBar). A hidden bar
     * reserves nothing, so the auto-hide timeout and homepage immersive mode give the page
     * its full screen back.
     */
    internal fun updateToolbarContentInset() {
        if (!::iTabViewContainerFront.isInitialized) return
        val composeHeight = iBinding.toolbarInclude.toolbarComposeView.height
        val toolbarHeight = if (isToolBarVisible()) {
            if (composeHeight > 0) composeHeight else iBinding.toolbarInclude.root.height
        } else 0
        val atBottom = configPrefs.toolbarsBottom
        val top = if (atBottom) 0 else toolbarHeight
        // Reserve space for the docked bottom toolbar so websites with bottom menus, navigation
        // or bottom content (YouTube, Google, etc.) are never covered or blocked.
        val bottom = if (atBottom && isToolBarVisible()) toolbarHeight else 0
        for (container in listOf(iTabViewContainerFront, iTabViewContainerBack)) {
            container.setPadding(0, top, 0, bottom)
        }
    }

    /**
     * Enter Picture-in-Picture mode for the current tab.
     * Video playback continues even when switching tabs or backgrounding the app.
     * Requires API 26 (Android 8.0) or higher.
     */
    private fun enterPipMode() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                isPipRequested = true
                val builder = android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(pipAspectRatio())
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    builder.setAutoEnterEnabled(true)
                    builder.setSeamlessResizeEnabled(true)
                }
                val params = builder.build()
                setPictureInPictureParams(params)
                // Ask the page to pin the playing video over the whole viewport. Without this the
                // floating window shows a shrunken copy of the entire web page — toolbar, sidebar,
                // comments — with the video as a small rectangle inside it.
                currentTabView?.evaluateJavascript(
                    "window.__apexPipEnter && window.__apexPipEnter();",
                    null
                )
                enterPictureInPictureMode(params)
            } catch (e: IllegalStateException) {
                isPipRequested = false
                Timber.e(e, "Failed to enter PiP mode")
                snackbar(R.string.message_pip_not_supported)
            }
        }
    }



    /**
     * Shape of the PiP window: the playing video's own ratio when the page reported one,
     * 16:9 otherwise. A fixed 16:9 letterboxed every vertical video.
     */
    private fun pipAspectRatio(): android.util.Rational {
        val width = currentTabView?.videoWidth ?: 0
        val height = currentTabView?.videoHeight ?: 0
        return if (width > 0 && height > 0) {
            android.util.Rational(width, height)
        } else {
            android.util.Rational(16, 9)
        }
    }

    /**
     *
     */
    override fun closeBrowser() {
        currentTabView?.removeFromParent()

        performExitCleanUp()
        finishAndRemoveTask()
    }

    override fun onPause() {
        super.onPause()
        Timber.d("onPause")

        // In PiP mode, only pause non-current tabs so video keeps playing.
        // Same when the page is playing media: pausing the WebView stops the audio, so the current
        // tab is left running and a foreground service keeps the process alive (see onStop).
        val inPip = isPipRequested ||
            (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N && isInPictureInPictureMode)
        val mediaPlaying = currentTabView?.isMediaPlaying == true
        if (inPip || mediaPlaying) {
            tabsManager.pauseAllExceptCurrent()
        } else {
            tabsManager.pauseAll()
        }

        if (mediaPlaying && !inPip) {
            apex.browser.media.MediaPlaybackService.start(this)
        }

        // Dismiss any popup menu
        iMenuCustom.dismiss()
        iMenuSessions.dismiss()

        if (isIncognito() && isFinishing) {
            overridePendingTransition(R.anim.fade_in_scale, R.anim.slide_down_out)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isPipRequested = false
        // There is deliberately nothing to hide or restore on the way in or out: the system
        // renders only the PiP window, and the legacy floating pill (`toolbar`) has shipped with
        // android:visibility="gone" since the Compose toolbar took over (see toolbar.xml) —
        // nothing ever shows it. The previous code set it invisible in *both* branches, which
        // looked like a copy-paste bug but was a no-op on an already-gone view.
        if (!isInPictureInPictureMode) {
            // Undo the PiP theatre styling: put the video back where the page had it.
            currentTabView?.evaluateJavascript(
                "window.__apexPipExit && window.__apexPipExit();",
                null
            )
            // Clear auto-enter so pressing Home doesn't re-enter PiP
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                try {
                    setPictureInPictureParams(
                        android.app.PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build()
                    )
                } catch (e: Exception) {
                    Timber.d(e, "Failed to clear PiP auto-enter params")
                }
            }
        }
    }

    /**
     * Called when the user presses Home or switches to another app.
     * Auto-enter PiP if a fullscreen video is currently playing (Netflix-style behavior).
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        // A video in HTML5 fullscreen: always float it.
        if (customView != null) {
            enterPipMode()
            return
        }
        // A video playing *inline*: float that too. Previously the user had to tap the site's own
        // fullscreen button first, otherwise pressing Home stopped playback. Audio-only playback
        // is deliberately excluded — a PiP window around a radio stream is an empty box.
        if (currentTabView?.isVideoPlaying == true) {
            enterPipMode()
        }
    }

    override fun onBackPressed() {
        doBackAction()
    }

    /**
     * Go back in current tab history.
     * Perform animation as specified in settings.
     */
    private fun currentTabGoBack() {
        tabsManager.currentTab?.let {
            it.goBack()
            // If no animation running yet
            if (iTabAnimator==null &&
                    // and user wants animation
                    userPreferences.onTabBackShowAnimation) {
                animateTabFlipRight(iTabViewContainerFront)
            }
        }
    }

    /**
     * Go forward in current tab history.
     * Perform animation as specified in settings.
     */
    private fun currentTabGoForward() {
        tabsManager.currentTab?.let {
            it.goForward()
            // If no animation running yet
            if (iTabAnimator==null
                    // and user wants animation
                    && userPreferences.onTabBackShowAnimation) {
                animateTabFlipLeft(iTabViewContainerFront)
            }
        }
    }

    /**
     *
     */
    private fun doBackAction() {
        val currentTab = tabsManager.currentTab
        if (iJustClosedMenu) {
            return
        }

        if (apexIosUiController?.handleBackPressed() == true) {
            return
        }

        // The full-screen search overlay owns the first two BACK presses while it is
        // up (hide keyboard, then cancel) — the same two-stage model as the field.
        if (handleSearchOverlayBack()) {
            return
        }

        if (showingTabs()) {
            closePanelTabs()
        } else if (showingBookmarks()) {
            bookmarksView?.navigateBack()
        } else {
            if (currentTab != null) {
                Timber.d("onBackPressed")
                if (searchView.hasFocus()) {
                    currentTab.requestFocus()
                } else if (currentTab.canGoBack()) {
                    if (!currentTab.isShown) {
                        onHideCustomView()
                    } else {
                        if (isToolBarVisible()) {
                            currentTabGoBack()
                        } else {
                            showActionBar()
                        }
                    }
                } else {
                    if (customView != null || customViewCallback != null) {
                        onHideCustomView()
                    } else {
                        if (isToolBarVisible()) {
                            tabsManager.deleteTab(tabsManager.positionOf(currentTab))
                        } else {
                            showActionBar()
                        }
                    }
                }
            } else {
                Timber.d("This shouldn't happen ever")
                super.onBackPressed()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        iInputManager?.unregisterInputDeviceListener(iInputDeviceListener)
        iInputManager = null
        if (BuildConfig.DEBUG) {
            try { unregisterReceiver(iCursorTeleportReceiver) } catch (_: Exception) { }
        }
        // When in PiP and user dismisses the PiP window, onStop is called.
        // Make sure we pause the current tab then — unless the page is playing media, in which
        // case pausing it would kill the very audio the foreground service exists to protect.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
            !isInPictureInPictureMode &&
            currentTabView?.isMediaPlaying != true) {
            tabsManager.currentTab?.onPause()
        }
    }

    /**
     * Amazingly this is not called when closing our app from Task list.
     * See: https://developer.android.com/reference/android/app/Activity.html#onDestroy()
     *
     * NOTE: Moreover when restarting this activity this is called after the onCreate of the new activity.
     */
    override fun onDestroy() {
        Timber.d("onDestroy")

        // Detach the search overlay: cancel its pending suggestion/favicon requests
        // and drop the view so the activity's tree can be collected.
        searchView.isSuggestionPopupSuppressed = false
        iSearchOverlay?.release()
        iSearchOverlay = null

        // Remove our IME watcher so it never outlives this view tree.
        iImeLayoutListener?.let { listener ->
            iBinding.root.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            iImeLayoutListener = null
        }

        // Break cycling references that would trip GC
        // Must be needed since View holds a reference to this as a context
        // Though I'm pretty sure this activity is locked in some other ways, probably a lost cause at this stage...
        iPlaceHolder = null
        //
        queue.cancelAll(TAG)

        incognitoNotification?.hide()

        // Stop the download progress poller before nuking all pending messages.
        iDownloadProgress?.release()
        iDownloadProgress = null

        mainHandler.removeCallbacksAndMessages(null)

        // Presenter and tab manager, which are tightly coupled, are owned by the application now.
        // Therefore we should not clean and destroy them here as they will survive that activity.
        // Instead we just unhook our tab.
        // Actually even that is a bad idea since it could already be in used by another instance of that activity.
        //removeTabView()
        // That would do, not strictly needed though
        lastTabView = null

        if (::iCursorController.isInitialized) iCursorController.release()

        //
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        // Track gamepad connect/disconnect so the Cursor menu item can appear/disappear live.
        iInputManager = (getSystemService(Context.INPUT_SERVICE) as? InputManager)?.also {
            it.registerInputDeviceListener(iInputDeviceListener, mainHandler)
        }
        if (BuildConfig.DEBUG) {
            // Exported so the automated tests can drive it with `adb shell am broadcast` (the
            // shell uid can't reach a NOT_EXPORTED receiver on API 34+). Debug-only, never shipped.
            ContextCompat.registerReceiver(
                this, iCursorTeleportReceiver,
                IntentFilter("$packageName.action.cursor_test_teleport"),
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        Timber.d("onRestoreInstanceState")
        super.onRestoreInstanceState(savedInstanceState)
        tabsManager.shutdown()
    }

    /**
     *
     */
    override fun onResume() {
        updateConfigurationSharedPreferences()
        super.onResume()
        Timber.d("onResume")
        // The user is back in the app: the "still playing in the background" notification is no
        // longer needed. Playback itself is untouched — only the process guard goes away.
        apex.browser.media.MediaPlaybackService.stop(this)
        // Check if some settings changes require application restart
        if (swapBookmarksAndTabs != userPreferences.bookmarksAndTabsSwapped
                || analytics != userPreferences.analytics
                || crashReport != userPreferences.crashReport
                || showCloseTabButton != userPreferences.showCloseTabButton
        ) {
            restart()
        }

        // Lock our drawers when not in use, I wonder if this logic should be applied elsewhere
        // TODO: Tab drawer should be locked when not in use, but not the bookmarks drawer
        // TODO: Consider !configPrefs.verticalTabBar and !configPrefs.tabBarInDrawer
        if (userPreferences.lockedDrawers
                // We need to lock our drawers when using bottom sheets
                // See: https://github.com/Slion/Fulguris/issues/192
                || userPreferences.useBottomSheets
        ) {
            lockDrawers()
        }
        else {
            unlockDrawers()
        }

        if (userPreferences.bookmarksChanged)
        {
            handleBookmarksChange()
            userPreferences.bookmarksChanged = false
        }

        suggestionsAdapter?.let {
            it.refreshPreferences()
            it.refreshBookmarks()
        }

        tabsManager.resumeAll()
        initializePreferences()

        // The hide countdown is cancelled when the app stops; start it again on return so a
        // visible tool bar auto-hides once more. (The web view keeps its focus through the
        // stop/start cycle, so its focus listener does not fire again.)
        if (tabsManager.currentTab?.isLoading != true && currentTabView?.hasFocus() == true) {
            scheduleHideToolBarTimeout()
        }

        updateConfiguration()

        // We think that's needed in case there was a rotation while in the background
        iBinding.drawerLayout.requestLayout()

        // First run (onboarding clears the flag), or the user asked for it again from
        // Settings — which is why this lives in onResume and not in onCreate.
        if (!userPreferences.quickTourShown && apexIosUiController?.isQuickTourVisible() != true) {
            // Give the bar a frame to lay out so the tour has something to point at.
            iBinding.tourComposeView.postDelayed({
                if (!isFinishing && !userPreferences.quickTourShown) {
                    apexIosUiController?.showQuickTour()
                }
            }, 650L)
        }

        //currentTabView?.removeFromParent()?.addView(currentTabView)

        //intent?.let {Timber.d(it.toString())}
    }

    /**
     * We used that to solve issues with drawers sometimes breaking layout when empty after rotations.
     * Notably an issue when using bottom sheet.
     */
    private fun setupDrawers() {
        if (userPreferences.useBottomSheets) {
            // We don't need drawers when using bottom sheets
            iBinding.leftDrawer.removeFromParent()
            iBinding.rightDrawer.removeFromParent()
        } else {
            // We may need drawers then, though it could be that the tab drawer is still not used
            // Notably when using embedded tab bar, vertical or horizontal
            if (iBinding.leftDrawer.parent==null) {
                iBinding.drawerLayout.addView(iBinding.leftDrawer)
            }
            if (iBinding.rightDrawer.parent==null) {
                iBinding.drawerLayout.addView(iBinding.rightDrawer)
            }
        }
    }

    /**
     * We need to make sure bookmarks are shown at the right place
     * Potentially moving them from the bottom sheets back to the drawers
     */
    private fun setupBookmarksView() {
        if (userPreferences.useBottomSheets) {
            createBookmarksDialog()
        } else {
            bookmarksView?.removeFromParent()
            getBookmarksContainer().addView(bookmarksView)
        }

    }


    /**
     * searches the web for the query fixing any and all problems with the input
     * checks if it is a search, url, etc.
     */
    fun searchTheWeb(query: String, engine: BaseSearchEngine? = null) {
        val currentTab = tabsManager.currentTab
        if (query.isEmpty()) {
            return
        }

        // The text is still the current page URL (the field was seeded with it and
        // never edited): reload instead of searching the URL as text (spec §4).
        val trimmed = query.trim()
        val currentUrl = currentUrl()
        // Only an implicit search (nothing explicitly picked) may fall back to a
        // reload. An explicitly picked engine means the user just changed it and
        // expects the query to run on it — otherwise changing the engine looked like
        // it did nothing and kept using the previous site.
        if (engine == null && currentTab != null && !currentUrl.isSpecialUrl() &&
            (trimmed == currentUrl || trimmed == AddressInput.displayFor(currentUrl))
        ) {
            hideSearchOverlay()
            currentTab.reload()
            return
        }

        // Navigating always tears the search overlay down, whoever triggered it
        // (the overlay's own field, the toolbar field, a menu action, an intent).
        hideSearchOverlay()
        val searchUrl = "${engine?.queryUrl ?: searchText}$QUERY_PLACE_HOLDER"

        val (url, isSearch) = smartUrlFilter(trimmed, true, searchUrl)

        // Only real queries go into recent searches — never URLs and never a
        // stealth/incognito session (spec §8).
        if (isSearch && !isIncognito()) {
            recentSearches.add(trimmed)
        }

        // JavaScript URLs should always execute in current tab, not open in new tab
        val isJavaScript = url.startsWith("javascript:", ignoreCase = true)

        android.util.Log.d("ApexSearch", "searchTheWeb q='$query' isSearch=$isSearch searchInNewTab=${userPreferences.searchInNewTab} urlInNewTab=${userPreferences.urlInNewTab}")

        if ((userPreferences.searchInNewTab && isSearch) or (userPreferences.urlInNewTab && !isSearch && !isJavaScript)) {
            // Create a new tab according to user preference
            // TODO: URI resolution should not be here really
            // That's also done in [WebPageTab].loadURL
            // One place decides which initializer an internal URL needs, so a new
            // internal page cannot be silently missed here (apex://downloads was).
            val initializer = if (url.isSpecialUrl()) {
                tabsManager.tabInitializerForSpecialUrl(url)
            } else {
                UrlInitializer(url)
            }
            tabsManager.newTab(initializer, true)
        }
        else if (currentTab != null) {
            // User don't want us the create a new tab
            currentTab.stopLoading()
            tabsManager.loadUrlInCurrentView(url)
        }
    }

    /**
     *
     */
    private fun setStatusBarColor(color: Int, darkIcons: Boolean) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // You don't want this as it somehow prevents smooth transition of tool bar when opening drawer
            //window.statusBarColor = R.color.transparent
        }
        backgroundDrawable.color = color
        window.setBackgroundDrawable(backgroundDrawable)
        // That if statement is preventing us to change the icons color while a drawer is showing
        // That's typically the case when user open a drawer before the HTML meta theme color was delivered

        //if (!tabsDialog.isShowing && !bookmarksDialog.isShowing)
        if (drawerClosing || !drawerOpened) // Do not update icons color if drawer is opened
        {
            // Make sure the status bar icons are still readable
            window.setStatusBarIconsColor(darkIcons && !userPreferences.useBlackStatusBar)
        }
    }

    /**
     * Apply the Hatch floating pill's own chrome: zine-themed card surface, border and ink
     * (or the design's fixed white paper card when no zine theme is known).
     * Called from [applyToolbarColor] so page/facet coloring always re-asserts the pill look,
     * and from [onHomepageThemeChanged] when the homepage picks another theme.
     */
    private fun applyHatchPillChrome() {
        val palette = hatchPillPalette
        val blend = hatchPillBlend
        val themePalette = pillPaletteFromTheme()
        val ink = (blend?.get(1) as? Int)
            ?: palette?.ink
            ?: themePalette.ink
        val surface = (blend?.get(0) as? Int)
            ?: palette?.surface
            ?: themePalette.surface
        val border = (blend?.get(2) as? Int)
            ?: palette?.border
            ?: themePalette.border
        // The cream circle chips keep BLACK ink in every theme (design element, like the
        // mock) — themed ink is light on dark zines and would wash out on cream.
        val circleInk = ContextCompat.getColor(this, R.color.hatch_ink)
        searchView.setTextColor(ink)
        searchView.setHintTextColor(
            // During a blend derive the hint from the live ink (53% alpha) — matches each
            // theme's muted tone; when idle use the palette's own muted color.
            (blend?.get(1) as? Int)?.let { live -> (live and 0x00FFFFFF) or 0x88000000.toInt() }
                ?: palette?.inkMuted
                ?: themePalette.inkMuted
        )
        // The bar is a real surface again — never transparent. Themed ink over whatever
        // page happened to be behind the bar was unreadable the moment that page was
        // light (the URL is themed from the zine palette, the page is not), and a bare
        // row of floating glyphs never read as a designed object either. Surface, hairline
        // and ink all come from the same palette, so contrast is guaranteed by construction.
        iBindingToolbarContent.floatingToolbarCard.setCardBackgroundColor(surface)
        iBindingToolbarContent.floatingToolbarCard.strokeWidth =
            resources.getDimensionPixelSize(R.dimen.settings_stroke_width)
        iBindingToolbarContent.floatingToolbarCard.setStrokeColor(border)
        // The address field sits on that surface and follows the same palette, so the
        // focused and unfocused field states stay on-theme in all four app themes and in
        // every zine. Building it here keeps one source of truth for the bar's colours.
        applyAddressFieldChrome(surface, ink)
        // Change tab counter color (cream circle: black ink always)
        iBindingToolbarContent.tabsButton.apply {
            textColor = circleInk
            invalidate();
        }
        // Change tool bar home button color, needed when using desktop style tabs
        iBindingToolbarContent.homeButton.setColorFilter(ink)
        iBindingToolbarContent.buttonActionBack.setColorFilter(ink)
        iBindingToolbarContent.buttonActionForward.setColorFilter(ink)
        // SSL status icon color
        iBindingToolbarContent.addressBarInclude.searchSslStatus.setColorFilter(ink)
        // Reload sits directly on the pill and takes the palette ink. The tab count and the
        // bolt keep their cream circles (fixed ink) — they are the bar's two chips in every
        // theme, so their glyphs must not follow the (possibly dark) pill surface.
        iBindingToolbarContent.buttonReload.setColorFilter(ink)
        // Controls that sit directly ON the pill (rather than on a cream chip) must take the
        // palette ink. They used to be pinned to the fixed hatch_ink, which is only correct
        // on a light pill: on a dark zine pill "Cancel" and the clear glyph were rendered
        // near-black on near-black — the same contrast failure the URL text had.
        iBindingToolbarContent.searchCancel.setTextColor(ink)
        iBindingToolbarContent.addressBarInclude.searchClear.setColorFilter(ink)

        // Press feedback: the one helper, applied so the controls answer a touch
        // identically. It layers on top of each view's own ripple and is skipped
        // entirely when the system disables animations.
        //
        // Only for controls that do NOT own a touch listener. setOnTouchListener holds a
        // single listener, so calling pressScale() on a view with a bespoke one silently
        // replaces it — that used to kill the tabs button's long-press release (leaving
        // iTabsButtonLongPressed stuck true, which permanently stops the FABs from
        // auto-hiding) and the More button's swipe-down-to-open-menu gesture. Those two
        // get their feedback from inside their own listeners instead.
        iBindingToolbarContent.buttonReload.pressScale()
        iBindingToolbarContent.searchCancel.pressScale()
    }

    /**
     * Cross-fade the floating pill's zine tint to [target]: card surface, 1dp border and ink
     * are blended per frame with an [ArgbEvaluator] (250ms, decelerate) so the pill melts into
     * the new theme instead of snapping. A theme change mid-animation retargets smoothly from
     * the currently displayed colors. Ink/text recolors ride the same blend so the URL field
     * stays readable throughout.
     */
    private fun animateHatchPillTintTo(target: HatchPillPalette) {
        val live = hatchPillBlend
        val current = hatchPillPalette ?: HatchPillPalette(
            ContextCompat.getColor(this, R.color.hatch_paper),
            ContextCompat.getColor(this, R.color.hatch_ink),
            ContextCompat.getColor(this, R.color.hatch_text_muted),
            ContextCompat.getColor(this, R.color.hatch_ink)
        )
        if (current == target && live == null) return
        hatchPillPalette = target

        // Start from whatever is on screen right now (a running blend, else the palette)
        val from = if (live != null) {
            intArrayOf(live[0] as Int, live[1] as Int, live[2] as Int)
        } else {
            intArrayOf(current.surface, current.ink, current.border)
        }
        val to = intArrayOf(target.surface, target.ink, target.border)
        hatchPillBlend = arrayOf(from[0], from[1], from[2])

        // Detach a running animator before cancelling so its end handler doesn't finalize
        // the blend (that would flash the target for one frame before we resume from it).
        hatchPillTintAnimator?.also { running ->
            hatchPillTintAnimator = null
            running.cancel()
        }
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = hatchPillTintAnimMs
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                if (hatchPillTintAnimator !== anim) return@addUpdateListener
                val values = hatchPillBlend ?: return@addUpdateListener
                for (i in 0..2) {
                    values[i] = hatchPillTintEvaluator.evaluate(anim.animatedFraction, from[i], to[i]) as Int
                }
                // Observability for device tests: per-frame blended (surface, ink, border).
                // android.util.Log directly — Timber may not be planted in debug builds.
                android.util.Log.d("HatchPillTint", String.format("fraction=%.2f surface=%06X ink=%06X border=%06X",
                    anim.animatedFraction, values[0], values[1], values[2]))
                applyHatchPillChrome()
            }
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                // A superseding animation owns the blend now; only the winner finalizes.
                if (hatchPillTintAnimator === animator) {
                    hatchPillTintAnimator = null
                    hatchPillBlend = null
                    applyHatchPillChrome()
                }
            }
        })
        hatchPillTintAnimator = animator
        animator.start()
    }

    /**
     * [WebBrowser] implementation: the homepage reported the zine theme it is showing
     * (fires on page load and on every theme pick in the Change Theme sheet). Persist it
     * and re-tint the floating pill to subtly match, with a smooth cross-fade.
     */
    override fun onHomepageThemeChanged(theme: String) {
        val palette = hatchPillPalettes[theme]
        if (theme == userPreferences.homepageZineTheme && palette == null) return
        Timber.d("Homepage zine theme: %s", theme)
        userPreferences.homepageZineTheme = theme
        // Make the whole native chrome follow the zine: dark zines (Midnight/Ember) run the
        // app in DARK theme, light zines in LIGHT. ThemedBrowserActivity.onResume restarts
        // the activity when useTheme differs, so this applies on the next resume — and
        // changing the pref only when the mapped theme actually differs avoids a restart
        // loop while the homepage keeps re-reporting the same theme on every load.
        val mapped = AppTheme.fromZineTheme(theme)
        val themeChanged = userPreferences.useTheme != mapped
        if (themeChanged) {
            Timber.d("Zine theme maps to app theme %s", mapped)
            userPreferences.useTheme = mapped
        }
        mainHandler.post {
            if (isDestroyed || isFinishing) return@post
            if (palette != null) {
                animateHatchPillTintTo(palette)
            } else {
                // Unknown theme name: fall back to the design's fixed white card, instantly.
                hatchPillTintAnimator?.cancel()
                hatchPillTintAnimator = null
                hatchPillBlend = null
                hatchPillPalette = null
                applyHatchPillChrome()
            }
            // The whole chrome follows the zine. setDefaultNightMode flips the uiMode
            // configuration — that is what makes values-night resources (tab drawer
            // palette) resolve dark — AND recreates the activity so the theme-attribute
            // UI (menus, dialogs) picks up the mapped style. Synced OUTSIDE the
            // themeChanged guard: it is a no-op when already correct, but useTheme can
            // already match while the configuration is still light (e.g. persisted
            // DARK from a previous session on a system in day mode).
            val nightMode = if (mapped == AppTheme.DARK) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            }
            if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
                Timber.d("Setting default night mode %d for zine theme", nightMode)
                AppCompatDelegate.setDefaultNightMode(nightMode)
            } else if (themeChanged) {
                // Configuration already right; recreate for the changed activity style
                mainHandler.postDelayed({
                    if (!isDestroyed && !isFinishing) restart()
                }, 800)
            }
        }
    }

    private fun applyToolbarColor(color: Int) {
        //Workout a foreground color that will be working with our background color
        currentToolBarTextColor = foregroundColorFromBackgroundColor(color)
        // Hatch floating pill: subtly tinted to the homepage's zine theme when known
        // (see onHomepageThemeChanged). Runtime page/facet coloring must not repaint the
        // URL field or pill icons — they always use the pill's own themed ink.
        applyHatchPillChrome()

        // Needed to delay that as otherwise disabled alpha state didn't get applied
        mainHandler.postDelayed({ updateNavigationButtons() }, 500)

        // Change reload icon color
        //setMenuItemColor(R.id.action_reload, currentToolBarTextColor)

        // Pull to refresh spinner color also follow current theme
        iTabViewContainerFront.setProgressBackgroundColorSchemeColor(color)
        iTabViewContainerFront.setColorSchemeColors(currentToolBarTextColor)

        // Container backgrounds remain neutral theme background so website colors (Netflix red, anime site blue)
        // never bleed behind the webview or bottom floating toolbar.
        val neutralBg = ThemeUtils.getColor(this, android.R.attr.colorBackground)
        iBinding.uiLayout.setBackgroundColor(neutralBg)
        iTabViewContainerFront.setBackgroundColor(neutralBg)
        iTabViewContainerBack.setBackgroundColor(neutralBg)


        currentTabView?.let {
            // Now also set WebView background color otherwise it is just white and we don't want that.
            // This one is going to be a problem as it will break some websites such as bbc.com.
            // Make sure we reset our background color after page load, thanks bbc.com and bbc.com/news for not defining background color.
            if (iBinding.toolbarInclude.progressView.progress >= 100
                    // Don't reset background color back to white on empty urls, that prevents displaying large empty white pages and blinding users in dark mode.
                    // When opening some download links a tab is spawned first with the download URL and later that URL is set back to null.
                    // Luckily our delayed call and the absence of invalidate prevents a flicker to white screen.
                    && !it.url.isNullOrBlank()) {
                // We delay that to avoid some web sites including default startup page to flash white on app startup
                mainHandler.removeCallbacks(resetBackgroundColorRunnable)
                resetBackgroundColorRunnable = Runnable {
                    it.setBackgroundColor(Color.WHITE)
                    // We do not want to apply that color on the spot though.
                    // It does not make sense anyway since it is a delayed call.
                    // It also still causes a flicker notably when a tab is spawned by a download link.
                    //webViewEx.invalidate()
                }
                mainHandler.postDelayed(resetBackgroundColorRunnable, 750);
            } else {
                mainHandler.removeCallbacks(resetBackgroundColorRunnable)
                it.setBackgroundColor(color)
                // Make sure that color is applied on the spot for earlier color change when loading tabs
                it.invalidate()
            }
        }

        // The toolbar wrapper keeps NO background. Painting it put an opaque band behind
        // and beside the floating pill, which defeated the whole point of the bar floating
        // over the page — the pill card owns the bar's surface (see applyHatchPillChrome).
        //
        // The load line is the bar's own accent, not a page colour: it sits on the pill's
        // top edge, so it has to contrast with the pill, and it must not change shade every
        // time a site reports a different theme colour.
        iBinding.toolbarInclude.progressView.mProgressColor =
            ThemeUtils.getColor(this, R.attr.settingsTileIcon).takeIf { it != 0 }
                ?: ContextCompat.getColor(this, R.color.tab_primary)
        iBinding.toolbarInclude.progressView.setBackgroundColor(Color.TRANSPARENT)

        // The address field's colours are owned by applyHatchPillChrome() above. They must
        // follow the bar's palette; deriving them from the page's theme colour is what made
        // the field fade into the background on sites with an extreme theme colour.

        // Then the color of the status bar itself
        setStatusBarColor(color, currentToolBarTextColor == Color.BLACK)

        // Remove that if ever we re-enable color animation below
        currentUiColor = color
        // Needed for current tab color update in desktop style tabs
        tabsView?.tabChanged(tabsManager.indexOfCurrentTab())

        /*
        // Define our color animation
        val animation = object : Animation() {
            override fun applyTransformation(interpolatedTime: Float, t: Transformation) {
                val animatedColor = DrawableUtils.mixColor(interpolatedTime, currentUiColor, color)
                if (shouldShowTabsInDrawer) {
                    backgroundDrawable.color = animatedColor
                    mainHandler.post { window.setBackgroundDrawable(backgroundDrawable) }
                } else {
                    tabBackground?.tint(animatedColor)
                }
                currentUiColor = animatedColor
                toolbar_layout.setBackgroundColor(animatedColor)
                searchBackground?.background?.tint(
                        // Set search background a little lighter
                        // SL: See also Utils.mixTwoColors, why do we have those two functions?
                        getSearchBarColor(animatedColor)
                )
            }
        }
        animation.duration = 300
        toolbar_layout.startAnimation(animation)

         */

    }


    /**
     * Overrides [WebBrowser.changeToolbarBackground]
     *
     * Animates the color of the toolbar from one color to another. Optionally animates
     * the color of the tab background, for use when the tabs are displayed on the top
     * of the screen.
     *
     * @param favicon the Bitmap to extract the color from
     * @param color HTML meta theme color. Color.TRANSPARENT if not available.
     * @param tabBackground the optional LinearLayout to color
     */
    override fun changeToolbarBackground(favicon: Bitmap?, color: Int, tabBackground: Drawable?) {

        val defaultColor = primaryColor

        if (!isColorMode()) {
            // Put back the theme color then
            applyToolbarColor(defaultColor)
        }
        else if (color != Color.TRANSPARENT
                // Do not apply meta color if forced dark mode
                && tabsManager.currentTab?.darkMode != true)
        {
            // We have a meta theme color specified in our page HTML, use it
            applyToolbarColor(color)
        }
        else if (favicon==null
                // Use default color if forced dark mode
                || tabsManager.currentTab?.darkMode == true
                // Validate bitmap before using it with Palette
                || favicon.isInvalid())
        {
            // No HTML meta theme color and no favicon (or invalid bitmap), use app theme color then
            applyToolbarColor(defaultColor);
        }
        else {
            Palette.from(favicon).generate { palette ->
                // OR with opaque black to remove transparency glitches
                val color = Color.BLACK or (palette?.getVibrantColor(defaultColor) ?: defaultColor)
                applyToolbarColor(color);
            }
        }
    }


    /**
     * Pill palette derived from the app theme, used whenever no homepage zine theme is
     * known (an unknown theme name, or a session that never reported one).
     *
     * This replaced a hardcoded white-paper fallback — the exact "hardcoded colour that
     * breaks dark mode" case. Dark and Black now get the graphite card surface with light
     * ink, Light and White the card surface with dark ink, so the bar is intentional in
     * every theme even before any zine is known.
     */
    private fun pillPaletteFromTheme(): HatchPillPalette = HatchPillPalette(
        surface = ThemeUtils.getColor(this, R.attr.settingsCard),
        ink = ThemeUtils.getColor(this, R.attr.settingsTitleColor),
        inkMuted = ThemeUtils.getColor(this, R.attr.settingsSummaryColor),
        border = ThemeUtils.getColor(this, R.attr.settingsStroke)
    )

    /**
     * The address field's surface: two states on the pill's own palette, cross-faded by the
     * StateListDrawable's enter/exit durations.
     *
     * - resting: the pill surface nudged 6% toward the ink with a 1dp hairline, so the field
     *   reads as recessed into the bar. The radius is the 14dp row radius — deliberately far
     *   below the bar's 24dp so this never becomes a pill floating inside a pill.
     * - focused: a 12% wash toward the theme accent plus a 1.5dp accent ring.
     *
     * That cross-fade IS the focus animation: nothing moves, nothing resizes, no layout pass
     * runs, so opening the keyboard cannot shift the bar or the surrounding views.
     */
    private fun applyAddressFieldChrome(surface: Int, ink: Int) {
        // applyToolbarColor() runs on every page theme-colour report and usually carries the
        // same colours, so skip rebuilding the drawables when nothing changed. During a zine
        // blend the surface does change per frame, and then we do want to rebuild.
        val wanted = surface to ink
        if (iAddressFieldPalette == wanted) return
        iAddressFieldPalette = wanted

        val accent = ThemeUtils.getColor(this, R.attr.settingsTileIcon)
            .takeIf { it != 0 }
            ?: ContextCompat.getColor(this, R.color.tab_primary)
        val radius = resources.getDimension(R.dimen.settings_radius_row)
        val hairline = resources.getDimensionPixelSize(R.dimen.settings_stroke_width)
        val focusRing = (hairline * 1.5f).toInt().coerceAtLeast(hairline + 1)

        fun field(fill: Int, stroke: Int, strokeWidth: Int): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radius
                setColor(fill)
                setStroke(strokeWidth, stroke)
            }

        val states = StateListDrawable().apply {
            // Setters only: DrawableContainer exposes no getters, so these are not Kotlin
            // properties. The durations mirror bg_search_field_focus.xml.
            setEnterFadeDuration(kAddressFocusFadeInMs)
            setExitFadeDuration(kAddressFocusFadeOutMs)
            // Focused: a wash one step stronger plus the accent ring — this is the field's
            // one loud state, so the ring may be the only full-strength accent in the bar.
            addState(
                intArrayOf(android.R.attr.state_focused),
                field(DrawableUtils.mixColor(0.12f, surface, accent), accent, focusRing)
            )
            // Resting: a quiet wash with NO outline. The field used to carry a hairline in
            // its resting state too, which drew a second rounded rectangle inside the pill
            // (pill, then field, then stroke) — three nested outlines around one URL, and
            // the field never stopped looking focused. The wash alone separates it.
            addState(
                intArrayOf(),
                field(DrawableUtils.mixColor(0.07f, surface, ink), 0, 0)
            )
        }
        // AddressBarLayout publishes its children's focus through addStatesFromChildren,
        // which is what makes state_focused reach this drawable.
        iBindingToolbarContent.addressBarInclude.root.background = states
    }




    @ColorInt
    override fun getUiColor(): Int = currentUiColor

    /**
     * Update toolbar text according to current states and user preferences
     */
    fun updateToolBarText() {

        if (!searchView.hasFocus()) {

            val tab = tabsManager.currentTab
            val text = if (tab == null || tab.url.isSpecialUrl()) {
                getHeaderInfoText(userPreferences.toolbarLabel)
            } else {
                // Web page: show just the site name, consistent with showLabel().
                Utils.getDisplayDomainName(tab.url)
            }
            Timber.i("updateToolBarText: $text")

            // Set our text but don't perform filtering
            // We don't need filtering as this is just a text update from our engine rather than user performing text input and expecting search results
            // Filter deactivation was introduce to prevent https://github.com/Slion/Fulguris/issues/557
            searchView.setText(text,false)
            apexIosUiController?.onTabChanged(tabsManager.currentTab?.url, tabsManager.allTabs.size)
        }
    }

    /**
     *
     */
    private fun setTaskDescription() {

        // No changing task description in incognito mode
        if (isIncognito()) {
            return
        }

        tabsManager.currentTab?.let { tab ->
            if (userPreferences.taskIcon) {
                //val color = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, Color.BLACK)
                val color = ContextCompat.getColor(this, R.color.ic_launcher_background)
                setTaskDescription(ActivityManager.TaskDescription(getHeaderInfoText(userPreferences.taskLabel),tab.favicon,color))
            } else {
                setTaskDescription(ActivityManager.TaskDescription(getHeaderInfoText(userPreferences.taskLabel)))
            }
        } ?: setTaskDescription(ActivityManager.TaskDescription(getString(R.string.app_name)))
    }

    /**
     * Provide the text corresponding to the given [aInfo].
     */
    private fun getHeaderInfoText(aInfo: HeaderInfo) : String {
        val tab = tabsManager.currentTab ?: return ToolbarLabel.fallback(this)
        return ToolbarLabel.resolve(
            context = this,
            info = aInfo,
            url = tab.url,
            title = tab.title,
            isLoading = isLoading(),
            isHomePage = { homePageFactory.isHomePageUrl(tab.url) },
            sessionName = { sessionsManager.currentSessionName() }
        )
    }


    override fun updateTabNumber(number: Int) {
        val chip = iBindingToolbarContent.tabsButton
        // The count is pushed here on every tab-manager sync (including tab switches that
        // leave the count unchanged), so only a real change earns the pop — it marks an
        // event (a tab was opened or closed), not a state refresh. The first update after
        // launch (iLastTabCount == -1) is a state sync, not an event: no pop.
        val changed = iLastTabCount >= 0 && iLastTabCount != number
        iLastTabCount = number
        chip.updateCount(number)
        apexIosUiController?.onTabChanged(tabsManager.currentTab?.url, number)
        if (!changed || !animationsEnabled()) return
        chip.animate().cancel()
        chip.scaleX = 1.08f
        chip.scaleY = 1.08f
        chip.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(kTabCountPopMs)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /**
     *
     */
    override fun onProgressChanged(aTab: WebPageTab, aProgress: Int) {

        if (aTab!=tabsManager.currentTab) {
            return
        }

        // Make sure we play forward animation when user tapped a link
        if (iTappedTab == aTab && iTabAnimator==null && userPreferences.onPageStartedShowAnimation) {
            animateTabFlipLeft(iTabViewContainerFront)
            iTappedTab = null
        }

        // Advance the progress bar while the page is loading; always let a 100% report
        // through so the bar can finish and auto-hide. Stale out-of-order sub-100 events
        // that arrive after completion are ignored (aTab.isLoading is already false).
        if (aTab.isLoading || aProgress >= 100) {
            iBinding.toolbarInclude.progressView.progress = aProgress
            apexIosUiController?.onPageProgressChanged(aProgress)
            if (aProgress >= 100) apexIosUiController?.onPageFinished()
        }
        // The first time we reach 100% the page is considered loaded. A progress event
        // never re-marks the page as loading (only a fresh navigation does via
        // onPageStarted / the load* / go* methods), so a late subframe dipping below 100
        // after completion cannot bring the stop button back, and a page whose
        // onPageFinished is skipped or missed still clears here rather than sticking.
        if (aProgress >= 100) {
            // Only arm on the loading -> loaded edge: progress>=100 events keep arriving for
            // subframes and other reasons long after the page is loaded (busy pages emit them
            // more often than the timeout itself), and re-arming on each one would keep
            // restarting the countdown until it never completed.
            val wasLoading = aTab.isLoading
            aTab.isLoading = false
            if (wasLoading) {
                // The current page is fully loaded: start the "Hide tool bar after" countdown.
                // This must replace any countdown still pending from a previous page (e.g. one
                // armed by the page restored at launch when the user opens a new tab: that tab's
                // onPageStarted does not always see itself as current yet, so it cannot cancel
                // it). Otherwise the stale countdown fires right after this page loads and the
                // tool bar hides only seconds after the load instead of after the timeout.
                scheduleHideToolBarTimeout()
            }
        }
        setIsLoading(aProgress < 100)

        // Since toolbar text depends on loading status we need to update it it changed
        if (!isLoading()) {
            updateToolBarText()
        }
    }

    /**
     * Called from [WebViewEx.BlobDownloadBridge.onProgress] when BlobHook.js reports
     * progress on a large Response.blob() download (e.g. GitHub file downloads).
     * Reuses the existing page-load progress bar to give visual feedback.
     */
    fun onBlobDownloadProgress(percent: Int) {
        iBinding.toolbarInclude.progressView.progress = percent
    }

    /**
     *
     */
    protected fun addItemToHistory(title: String?, url: String) {
        if (url.isSpecialUrl()) {
            return
        }

        // Never save blank or error pages (spec §8): they are noise in history.
        if (url == "about:blank" || url.startsWith("about:")) {
            return
        }
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isEmpty() ||
            cleanTitle == getString(R.string.request_blocked) ||
            cleanTitle.equals("Request blocked", ignoreCase = true) ||
            cleanTitle.equals("Webpage not available", ignoreCase = true) ||
            cleanTitle.equals("Page not found", ignoreCase = true)
        ) {
            return
        }

        historyModel.visitHistoryEntry(url, cleanTitle)
                .subscribeOn(databaseScheduler)
                .subscribe()
    }

    /**
     * method to generate search suggestions for the AutoCompleteTextView from
     * previously searched URLs
     */
    private fun initializeSearchSuggestions(getUrl: AutoCompleteTextView) {
        suggestionsAdapter = SuggestionsAdapter(this, isIncognito())
        suggestionsAdapter?.onSuggestionInsertClick = {
            if (it is SearchSuggestion) {
                getUrl.setText(it.title)
                getUrl.setSelection(it.title.length)
            } else {
                getUrl.setText(it.url)
                getUrl.setSelection(it.url.length)
            }
        }
        getUrl.onItemClickListener = OnItemClickListener { _, _, position, _ ->
            doSearchSuggestionAction(getUrl, position)
        }
        getUrl.setAdapter(suggestionsAdapter)
    }

    /**
     *
     */
    private fun doSearchSuggestionAction(getUrl: AutoCompleteTextView, position: Int) {
        Timber.v("doSearchSuggestionAction")
        val url = when (val selection = suggestionsAdapter?.getItem(position) as WebPage) {
            is HistoryEntry,
            is Bookmark.Entry -> selection.url
            is SearchSuggestion -> selection.title
            else -> null
        } ?: return
        getUrl.setText(url)
        searchTheWeb(url)
        inputMethodManager.hideSoftInputFromWindow(getUrl.windowToken, 0)
        tabsManager.currentTab?.requestFocus()
    }

    /**
     * function that opens the HTML history page in the browser
     */
    private fun openHistory() {
        tabsManager.newTab(
                historyPageInitializer,
                true
        )
    }

    /**
     * Display downloads in the iOS-style Compose bottom sheet.
     */
    fun openDownloads() {
        // Show the iOS Compose sheet via the UI controller.
        // Don't touch iBottomSheet here: dismiss() throws when the Material sheet was
        // never shown (it has no parent fragment manager yet), and downloads no longer
        // use that sheet.
        apexIosUiController?.showDownloadsSheetState?.value = true
    }

    // ── Downloads sheet callbacks ──────────────────────────────────
    // These are called from the Compose DownloadsSheet via ApexIosUiController.
    // They operate directly on the system DownloadManager and use the
    // iOS-style alert dialogs for confirmation prompts.

    /** Whether the activity is in dark theme, for iOS dialog styling. */
    private fun isDarkThemeForIos(): Boolean {
        return userPreferences.useTheme == AppTheme.DARK ||
                userPreferences.useTheme == AppTheme.BLACK
    }

    /** Open the system downloads folder in a file explorer intent. */
    fun openDownloadsFolder() {
        val intent = Utils.getIntentForDownloads(this, userPreferences.downloadDirectory)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Timber.e(e, "Failed to open downloads folder")
        }
    }

    /** Show iOS confirmation alert then clean up failed/orphaned downloads. */
    fun cleanUpDownloads() {
        apex.browser.ui.ios.dialog.showIosDownloadAlert(
            activity = this,
            darkTheme = isDarkThemeForIos(),
            title = getString(R.string.dialog_title_clean_downloads),
            message = getString(R.string.dialog_message_clean_downloads),
            primaryLabel = getString(R.string.action_clean),
            onPrimary = {
                val query = DownloadManager.Query()
                iSystemDownloadManager.query(query).use { cursor ->
                    val idsToRemove = mutableListOf<Long>()
                    if (cursor.moveToFirst()) {
                        do {
                            val id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            val localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                            val isFailed = status == DownloadManager.STATUS_FAILED
                            val isOrphaned = status == DownloadManager.STATUS_SUCCESSFUL &&
                                !DownloadUtils.exists(this@WebBrowserActivity, localUri)
                            if (isFailed || isOrphaned) idsToRemove.add(id)
                        } while (cursor.moveToNext())
                    }
                    idsToRemove.forEach { iSystemDownloadManager.remove(it) }
                }
            },
            cancelLabel = getString(android.R.string.cancel)
        )
    }

    /** Show iOS confirmation alert then remove all entries (keep files). */
    fun removeAllDownloads() {
        apex.browser.ui.ios.dialog.showIosDownloadAlert(
            activity = this,
            darkTheme = isDarkThemeForIos(),
            title = getString(R.string.dialog_title_remove_all_downloads),
            message = getString(R.string.dialog_message_remove_all_downloads),
            primaryLabel = getString(R.string.action_remove),
            onPrimary = {
                val query = DownloadManager.Query()
                val ids = mutableListOf<Long>()
                iSystemDownloadManager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        do {
                            ids.add(cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)))
                        } while (cursor.moveToNext())
                    }
                }
                // "Remove" must keep the files: DownloadManager.remove would delete them.
                for (id in ids) {
                    if (!DownloadUtils.removeFromListOnly(this, iSystemDownloadManager, id)) {
                        Timber.w("Could not remove download %d while keeping its file", id)
                    }
                }
            },
            cancelLabel = getString(android.R.string.cancel)
        )
    }

    /** Show iOS confirmation alert then delete all entries and files. */
    fun deleteAllDownloads() {
        apex.browser.ui.ios.dialog.showIosDownloadAlert(
            activity = this,
            darkTheme = isDarkThemeForIos(),
            title = getString(R.string.dialog_title_delete_all_downloads),
            message = getString(R.string.dialog_message_delete_all_downloads),
            primaryLabel = getString(R.string.action_delete),
            onPrimary = {
                val query = DownloadManager.Query()
                iSystemDownloadManager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        do {
                            iSystemDownloadManager.remove(
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                            )
                        } while (cursor.moveToNext())
                    }
                }
            },
            cancelLabel = getString(android.R.string.cancel)
        )
    }

    /**
     * Show the per-download options dialog.
     * Reuses the existing BrowserDialog pattern from DownloadsFragment.
     */
    fun showDownloadOptions(downloadId: Long) {
        val query = DownloadManager.Query().setFilterById(downloadId)
        val cursor = iSystemDownloadManager.query(query)
        if (!cursor.moveToFirst()) {
            cursor.close()
            return
        }

        val title = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)) ?: "Unknown"
        val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        val localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
        val originalUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
        cursor.close()

        val isSuccessful = status == DownloadManager.STATUS_SUCCESSFUL
        val isOrphaned = isSuccessful && !DownloadUtils.exists(this, localUri)
        val hasFile = isSuccessful && !isOrphaned
        val isInProgress = status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING
        val isPaused = status == DownloadManager.STATUS_PAUSED
        val isFailed = status == DownloadManager.STATUS_FAILED

        val displayTitle = DownloadUtils.displayName(this, localUri, title)

        val options = mutableListOf<apex.browser.dialog.DialogItem>()

        if (hasFile) {
            options.add(apex.browser.dialog.DialogItem(title = R.string.open_download) {
                val uri = iSystemDownloadManager.getUriForDownloadedFile(downloadId)
                if (uri != null) {
                    val mimeType = iSystemDownloadManager.getMimeTypeForDownloadedFile(downloadId)
                    val openIntent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                    openIntent.setDataAndType(uri, mimeType)
                    openIntent.flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                    try { startActivity(openIntent) }
                    catch (e: Exception) { Timber.e(e, "Failed to open download") }
                }
            })
            options.add(apex.browser.dialog.DialogItem(title = R.string.remove_and_delete_file) {
                iSystemDownloadManager.remove(downloadId)
            })
            options.add(apex.browser.dialog.DialogItem(title = R.string.share_file) {
                val uri = iSystemDownloadManager.getUriForDownloadedFile(downloadId)
                if (uri != null) {
                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND)
                    shareIntent.type = iSystemDownloadManager.getMimeTypeForDownloadedFile(downloadId)
                    shareIntent.putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    shareIntent.flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    try { startActivity(android.content.Intent.createChooser(shareIntent, getString(R.string.action_share))) }
                    catch (_: Exception) {}
                }
            })
        }
        if (isInProgress || isPaused) {
            options.add(apex.browser.dialog.DialogItem(title = R.string.cancel_download) {
                iSystemDownloadManager.remove(downloadId)
            })
        }
        if (isOrphaned || isFailed) {
            options.add(apex.browser.dialog.DialogItem(title = R.string.remove_from_list) {
                iSystemDownloadManager.remove(downloadId)
            })
        }
        if (originalUri?.isNotEmpty() == true) {
            options.add(apex.browser.dialog.DialogItem(title = R.string.share_link) {
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND)
                shareIntent.type = "text/plain"
                shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, originalUri)
                try { startActivity(android.content.Intent.createChooser(shareIntent, getString(R.string.share_link))) }
                catch (_: Exception) {}
            })
            options.add(apex.browser.dialog.DialogItem(title = R.string.dialog_copy_link) {
                val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.copyToClipboard(originalUri)
            })
        }

        if (options.isNotEmpty()) {
            apex.browser.dialog.BrowserDialog.show(
                this,
                R.drawable.ic_download_outline,
                null,
                false,
                apex.browser.dialog.DialogTab(
                    show = true,
                    icon = 0,
                    text = displayTitle,
                    items = options.toTypedArray()
                )
            )
        }
    }

    // ── End downloads sheet callbacks ───────────────────────────────

    /**
     *
     */
    private fun showingBookmarks() : Boolean {
        return bookmarksDialog.isShowing || iBinding.drawerLayout.isDrawerOpen(getBookmarkDrawer())
    }

    /**
     *
     */
    private fun showingTabs() : Boolean {
        return tabsDialog.isShowing || iBinding.drawerLayout.isDrawerOpen(getTabDrawer())
    }


    /**
     * helper function that opens the bookmark drawer
     */
    private fun openBookmarks() {
        if (showingTabs()) {
            closePanelTabs()
        }

        if (userPreferences.useBottomSheets) {
            //createBookmarksDialog()
            bookmarksDialog.show()

            // See: https://github.com/material-components/material-components-android/issues/2165
            mainHandler.postDelayed({
                bookmarksDialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            }, 100)
        } else {
            // Define what to do once our drawer it opened
            //iBinding.drawerLayout.onceOnDrawerOpened {
            iBinding.drawerLayout.findViewById<RecyclerView>(R.id.list_bookmarks)?.apply {
                // Focus first item in our list
                findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
            }
            //}
            // Open bookmarks drawer
            iBinding.drawerLayout.openDrawer(getBookmarkDrawer())
        }

        // Define what to do once our drawer it opened
        //iBinding.drawerLayout.onceOnDrawerOpened {
        bookmarksView?.iBinding?.listBookmarks?.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
        //}
    }

    /**
     *
     */
    private fun toggleBookmarks() {
        if (showingBookmarks()) {
            closePanelBookmarks()
        } else {
            openBookmarks()
        }
    }

    /**
     * Open our tab list, works for both drawers and bottom sheets.
     */
    fun onTabsButtonClicked() {
        if (apexIosUiController != null) {
            apexIosUiController?.openTabs()
            return
        }
        if (configPrefs.tabBarInDrawer) openTabs() else { showMenuWebPage() }
    }

    private fun openTabs() {

        // Defensive, don't show empty drawers when not in use
        if (!configPrefs.tabBarInDrawer) {
            return
        }

        if (showingBookmarks()) {
            closePanelBookmarks()
        }

        // Loose focus on current tab web page
        // Actually this was causing our search field to gain focus on HTC One M8 - Android 6
        // currentTabView?.clearFocus()
        // That's needed for focus issue when opening with tap on button
        val tabListView = (tabsView as ViewGroup).findViewById<RecyclerView>(R.id.tabs_list)
        tabListView?.requestFocus()

        if (userPreferences.useBottomSheets) {
            //createTabsDialog()
            tabsDialog.show()
            // See: https://github.com/material-components/material-components-android/issues/2165
            mainHandler.postDelayed({
                tabsDialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            }, 100)
        } else {
            // Open our tab list drawer
            iBinding.drawerLayout.openDrawer(getTabDrawer())
            //iBinding.drawerLayout.onceOnDrawerOpened {
            // Looks like we can do that without delays for drawers
            tryScrollToCurrentTab()
            //}

        }

    }

    /**
     * Try to scroll to current tab and ignore any failure as this is not a critical operation.
     * We did that to workaround an issue where somehow our tab list is messed up I'm guessing.
     * I had that crash on start-up and could not use the app anymore, I would have had to reset all data if it was not for that fix.
     */
    fun tryScrollToCurrentTab() {
        try {
            scrollToCurrentTab()
        } catch (ex: Exception) {
            Timber.w(ex,"scrollToCurrentTab exception")
        }
    }

    /**
     * Never call that function directly.
     * Just call [tryScrollToCurrentTab] instead.
     */
    private fun scrollToCurrentTab() {
        /*if (userPreferences.useBottomSheets && tabsView is TabsDrawerView && !(tabsDialog.isShowing && tabsDialog.behavior.state == BottomSheetBehavior.STATE_EXPANDED)) {
            return
        }*/
        //Thread.dumpStack()

        // Find our recycler list view
        val tabListView = (tabsView as ViewGroup).findViewById<RecyclerView>(R.id.tabs_list)

        tabListView?.apply {
            if (smoothScrollToPositionEx(tabsManager.indexOfCurrentTab())) {
                // Our current item is not completely visible, we need to scroll then
                // Once scroll is complete we will focus our current item
                val timeSource = TimeSource.Monotonic
                val mark = timeSource.markNow();
                onceOnScrollStateIdle {
                    // For some reason we need to try again to scroll to current tab as sometimes it fails on first or even second try,
                    // and lands somewhere else when we have over 600 tabs in our bottom sheet. Hopefully it won't get stuck in endless tries.
                    val elapsed = timeSource.markNow() - mark;
                    Timber.d("Scroll time: ${elapsed.inWholeMilliseconds} ms")
                    tryScrollToCurrentTab()
                    findViewHolderForAdapterPosition(tabsManager.indexOfCurrentTab())?.itemView?.requestFocus()
                }
            } else {
                // We don't need to scroll as current item is already visible
                // Just focus our current item then for best keyboard navigation experience
                findViewHolderForAdapterPosition(tabsManager.indexOfCurrentTab())?.itemView?.requestFocus()
            }
        }
    }

    /**
     * Toggle tab list visibility
     */
    private fun toggleTabs() {
        if (showingTabs()) {
            closePanelTabs()
        } else {
            openTabs()
        }
    }

    /**
     * Toggle tab list visibility
     */
    private fun toggleSessions() {
        // isShowing always return false for some reason
        // Therefore toggle is not working however one can use Esc to close menu.
        // TODO: Fix that at some point
        if (iMenuSessions.isShowing) {
            iMenuSessions.dismiss()
        } else {
            showSessions()
        }
    }


    /**
     * Build a shareable [FocusSpaces.Space] for the session named [aName].
     *
     * The current session is read from the live tab list rather than from disk because
     * its file is written asynchronously and can lag behind what the user sees. Any
     * other session is read from its persisted file — that is the only copy that exists.
     *
     * @return `null` when the session has no shareable tab.
     */
    fun buildFocusSpace(aName: String): FocusSpaces.Space? {
        if (aName == sessionsManager.currentSessionName()) {
            val tabs = (0 until tabsManager.size()).mapNotNull { index ->
                tabsManager.getTabAtPosition(index)?.getModel()?.let { model ->
                    FocusSpaces.Tab(model.url, model.title)
                }
            }
            return if (tabs.isEmpty()) null else FocusSpaces.fromTabs(aName, tabs)
        }
        return FocusSpaces.fromSessionFile(
            application,
            sessionsManager.fileNameFromSessionName(aName)
        )
    }

    /**
     * Ask before a shared space link imports a session.
     *
     * The name, the tab count and every URL come from the sender, so show what the link
     * would open before it loads: [importFocusSpace] switches sessions and loads the
     * sender's pages, which no user asked for by receiving the intent.
     */
    fun confirmImportFocusSpace(aLink: String) {
        val space = FocusSpaces.decode(aLink)
        if (space == null) {
            snackbarForSpace(getString(R.string.focus_space_invalid))
            return
        }
        MaterialAlertDialogBuilder(this)
            .setCancelable(true)
            .setTitle(R.string.focus_space_import_title)
            .setMessage(getString(R.string.focus_space_import_message, space.name, space.tabs.size))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.focus_space_import_confirm) { _, _ ->
                importFocusSpace(aLink)
            }
            .show()
    }

    /**
     * Restore a shared space link (`apex://space/v1/…`) into a new session.
     *
     * The payload is fully re-validated by [FocusSpaces.decode] — only `http`/`https`
     * tabs survive — so a link from another app can never inject a `javascript:` page
     * or an unbounded number of tabs.
     */
    fun importFocusSpace(aLink: String) {
        val space = FocusSpaces.decode(aLink)
        if (space == null) {
            snackbarForSpace(getString(R.string.focus_space_invalid))
            return
        }
        val name = FocusSpaces.importAsNewSession(application, sessionsManager, space)
        if (name == null) {
            snackbarForSpace(getString(R.string.focus_space_invalid))
            return
        }
        // Switching needs an initialized TabsManager; on a cold start from a link this
        // queues until the tab list exists, otherwise it runs inline.
        tabsManager.doOnceAfterInitialization {
            tabsManager.switchToSession(name)
        }
        snackbarForSpace(getString(R.string.focus_space_imported, name, space.tabs.size))
    }

    /**
     * Show a snackbar on the side of the screen the tool bar is not, matching the rest
     * of the activity's transient messages.
     */
    private fun snackbarForSpace(message: String) {
        makeSnackbar(
            message,
            Snackbar.LENGTH_LONG,
            if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
        ).show()
    }

    /**
     * This method closes any open drawer and executes the runnable after the drawers are closed.
     *
     * @param runnable an optional runnable to run after the drawers are closed.
     */
    protected fun closePanels() {
        closePanelTabs()
        closePanelBookmarks()
    }

    /**
     * opens a file chooser
     * param ValueCallback is the message from the WebView indicating a file chooser
     * should be opened
     */
    override fun openFileChooser(uploadMsg: ValueCallback<Uri>) {
        uploadMessageCallback = uploadMsg
        startActivityForResult(Intent.createChooser(Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }, getString(R.string.title_file_chooser)), FILE_CHOOSER_REQUEST_CODE)
    }


    /**
     * used to allow uploading into the browser
     */
    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
                val result = if (intent == null || resultCode != Activity.RESULT_OK) {
                    null
                } else {
                    intent.data
                }

                uploadMessageCallback?.onReceiveValue(result)
                uploadMessageCallback = null
            } else {
                val results: Array<Uri>? = if (resultCode == Activity.RESULT_OK) {
                    if (intent == null) {
                        // If there is not data, then we may have taken a photo
                        cameraPhotoPath?.let { arrayOf(it.toUri()) }
                    } else {
                        intent.dataString?.let { arrayOf(it.toUri()) }
                    }
                } else {
                    null
                }

                filePathCallback?.onReceiveValue(results)
                filePathCallback = null
            }
        } else {
            super.onActivityResult(requestCode, resultCode, intent)
        }
    }

    /**
     * SL: This implementation is really strange.
     * It looks like that's being called from LightningChromeClient.onShowFileChooser.
     * My understanding is that this is a WebView callback from web forms asking user to pick a file.
     * So why do we create an image file in there? That does not make sense to me.
     */
    override fun showFileChooser(filePathCallback: ValueCallback<Array<Uri>>) {
        this.filePathCallback?.onReceiveValue(null)
        this.filePathCallback = filePathCallback

        // Create the File where the photo should go
        val intentArray: Array<Intent> = try {
            arrayOf(Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra("PhotoPath", cameraPhotoPath)
                putExtra(
                        MediaStore.EXTRA_OUTPUT,
                        Uri.fromFile(Utils.createImageFile().also { file ->
                            cameraPhotoPath = "file:${file.absolutePath}"
                        })
                )
            })
        } catch (ex: IOException) {
            // Error occurred while creating the File
            Timber.d("Unable to create Image File", ex)
            emptyArray()
        }

        startActivityForResult(Intent(Intent.ACTION_CHOOSER).apply {
            putExtra(Intent.EXTRA_INTENT, Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            })
            putExtra(Intent.EXTRA_TITLE, "Image Chooser")
            putExtra(Intent.EXTRA_INITIAL_INTENTS, intentArray)
        }, FILE_CHOOSER_REQUEST_CODE)
    }

    override fun onShowCustomView(view: View, callback: CustomViewCallback, requestedOrientation: Int) {
        val currentTab = tabsManager.currentTab
        if (customView != null) {
            try {
                callback.onCustomViewHidden()
            } catch (e: Exception) {
                Timber.d("Error hiding custom view", e)
            }

            return
        }

        try {
            view.keepScreenOn = true
        } catch (e: SecurityException) {
            Timber.d("WebView is not allowed to keep the screen on")
        }

        originalOrientation = getRequestedOrientation()
        customViewCallback = callback
        customView = view

        setRequestedOrientation(requestedOrientation)
        val decorView = window.decorView as FrameLayout

        fullscreenContainerView = FrameLayout(this)
        fullscreenContainerView?.setBackgroundColor(ContextCompat.getColor(this, R.color.black))
        if (view is FrameLayout) {
            val child = view.focusedChild
            if (child is VideoView) {
                videoView = child
                child.setOnErrorListener(VideoCompletionListener())
                child.setOnCompletionListener(VideoCompletionListener())
            }
        } else if (view is VideoView) {
            videoView = view
            view.setOnErrorListener(VideoCompletionListener())
            view.setOnCompletionListener(VideoCompletionListener())
        }
        decorView.addView(fullscreenContainerView, COVER_SCREEN_PARAMS)
        fullscreenContainerView?.addView(customView, COVER_SCREEN_PARAMS)
        attachCursorOverlayToFullscreen(view)
        decorView.requestLayout()
        // A video is going fullscreen: the tool bar must not auto-hide underneath it.
        cancelHideToolBarTimeout()
        setFullscreen(enabled = true, immersive = true)
        currentTab?.setVisibility(INVISIBLE)

        // On Android 12+, enable auto-enter PiP so backgrounding during fullscreen video
        // seamlessly enters PiP mode (Netflix-style)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            try {
                isPipRequested = true
                setPictureInPictureParams(
                    android.app.PictureInPictureParams.Builder()
                        .setAspectRatio(pipAspectRatio())
                        .setAutoEnterEnabled(true)
                        .setSeamlessResizeEnabled(true)
                        .build()
                )
            } catch (e: Exception) {
                Timber.d(e, "Failed to set PiP auto-enter params")
            }
        }
    }

    override fun onHideCustomView() {
        val currentTab = tabsManager.currentTab
        if (customView == null || customViewCallback == null || currentTab == null) {
            if (customViewCallback != null) {
                try {
                    customViewCallback?.onCustomViewHidden()
                } catch (e: Exception) {
                    Timber.d("Error hiding custom view", e)
                }

                customViewCallback = null
            }
            return
        }
        Timber.d("onHideCustomView")
        currentTab.setVisibility(VISIBLE)
        currentTab.requestFocus()
        try {
            customView?.keepScreenOn = false
        } catch (e: SecurityException) {
            Timber.d("WebView is not allowed to keep the screen on")
        }

        setFullscreenIfNeeded()
        // Back to a regular page: resume the "Hide tool bar after" countdown.
        scheduleHideToolBarTimeout()
        if (fullscreenContainerView != null) {
            val parent = fullscreenContainerView?.parent as ViewGroup
            parent.removeView(fullscreenContainerView)
            fullscreenContainerView?.removeAllViews()
        }
        detachCursorOverlayFromFullscreen()

        fullscreenContainerView = null
        customView = null

        Timber.d("VideoView is being stopped")
        videoView?.stopPlayback()
        videoView?.setOnErrorListener(null)
        videoView?.setOnCompletionListener(null)
        videoView = null

        try {
            customViewCallback?.onCustomViewHidden()
        } catch (e: Exception) {
            Timber.d("Error hiding custom view", e)
        }

        customViewCallback = null
        requestedOrientation = originalOrientation

        // Disable auto-enter PiP when fullscreen video is dismissed
        isPipRequested = false
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            try {
                setPictureInPictureParams(
                    android.app.PictureInPictureParams.Builder()
                        .setAutoEnterEnabled(false)
                        .build()
                )
            } catch (e: Exception) {
                Timber.d(e, "Failed to clear PiP auto-enter params")
            }
        }
    }

    private inner class VideoCompletionListener : MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {

        override fun onError(mp: MediaPlayer, what: Int, extra: Int): Boolean = false

        override fun onCompletion(mp: MediaPlayer) = onHideCustomView()

    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        Timber.d("onWindowFocusChanged")
        if (hasFocus) {
            setFullscreen(hideStatusBar, isImmersiveMode)
        }
        // Whenever one of the browser's overlays takes the window's focus — the main / sessions
        // popup menus, a dialog, or a bottom sheet (settings, downloads, tabs, bookmarks, …) — the
        // cursor is suspended: its overlay is hidden and every input event is yielded to the
        // overlay's own focus navigation. When the activity regains focus (the overlay closed) the
        // cursor is restored if it was on. Using window focus is what lets this one hook cover all
        // of those overlays uniformly (a focusable popup / dialog / bottom sheet all steal window
        // focus, and the soft keyboard does NOT, so editing the address field keeps the cursor).
        if (::iCursorController.isInitialized) {
            if (hasFocus) iCursorController.resumeCursor() else iCursorController.suspendCursor()
        }
    }

    /**
     * TODO: Is that being used?
     */
    override fun onBackButtonPressed() {
        if (closeTabsPanelIfOpen()) {
            val currentTab = tabsManager.currentTab
            if (currentTab?.canGoBack() == true) {
                currentTabGoBack()
            } else if (currentTab != null) {
                tabsManager.let { tabsManager.deleteTab(it.positionOf(currentTab)) }
            }
        } else if (closeBookmarksPanelIfOpen()) {
            // Don't do anything other than close the bookmarks drawer when the activity is being
            // delegated to.
        }
    }

    override fun onForwardButtonPressed() {
        val currentTab = tabsManager.currentTab
        if (currentTab?.canGoForward() == true) {
            currentTabGoForward()
            closePanels()
        }
    }

    override fun onHomeButtonPressed() {
        executeAction(R.id.action_show_homepage)
    }


    private val fullScreenFlags = (SYSTEM_UI_FLAG_LAYOUT_STABLE
            or SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or SYSTEM_UI_FLAG_FULLSCREEN
            or SYSTEM_UI_FLAG_IMMERSIVE_STICKY)


    /**
     * Hide the status bar according to orientation and user preferences
     */
    private fun setFullscreenIfNeeded() {
        setFullscreen(configPrefs.hideStatusBar, false)
    }


    var statusBarHidden = false

    /**
     * This method sets whether or not the activity will display
     * in full-screen mode (i.e. the ActionBar will be hidden) and
     * whether or not immersive mode should be set. This is used to
     * set both parameters correctly as during a full-screen video,
     * both need to be set, but other-wise we leave it up to user
     * preference.
     *
     * @param enabled   true to enable full-screen, false otherwise
     * @param immersive true to enable immersive mode, false otherwise
     */
    private fun setFullscreen(enabled: Boolean, immersive: Boolean) {

        // In theory we should be able to use those new APIs
        //WindowCompat.getInsetsController(window,window.decorView).show(WindowInsetsCompat.Type.systemBars())

        hideStatusBar = enabled
        isImmersiveMode = immersive
        val window = window
        val decor = window.decorView
        if (enabled) {
            if (immersive) {
                decor.systemUiVisibility = decor.systemUiVisibility or fullScreenFlags
            } else {
                decor.systemUiVisibility = decor.systemUiVisibility and fullScreenFlags.inv()
            }
            window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN)
            statusBarHidden = true
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            decor.systemUiVisibility = decor.systemUiVisibility and fullScreenFlags.inv()
            statusBarHidden = false
        }

        // Keep our bottom sheets dialog in sync
        tabsDialog.window?.decorView?.systemUiVisibility = window.decorView.systemUiVisibility
        tabsDialog.window?.setFlags(window.attributes.flags, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        bookmarksDialog.window?.decorView?.systemUiVisibility = window.decorView.systemUiVisibility
        bookmarksDialog.window?.setFlags(window.attributes.flags, WindowManager.LayoutParams.FLAG_FULLSCREEN)


    }

    /**
     * This method handles the JavaScript callback to create a new tab.
     * Basically this handles the event that JavaScript needs to create
     * a popup.
     *
     * @param resultMsg the transport message used to send the URL to
     * the newly created WebView.
     */
    override fun onCreateWindow(resultMsg: Message) {
        tabsManager.newTab(ResultMessageInitializer(resultMsg), true)
    }

    /**
     * Closes the specified [WebPageTab]. This implements
     * the JavaScript callback that asks the tab to close itself and
     * is especially helpful when a page creates a redirect and does
     * not need the tab to stay open any longer.
     *
     * @param tab the [WebPageTab] to close, delete it.
     */
    override fun onCloseWindow(tab: WebPageTab) {
        tabsManager.deleteTab(tabsManager.positionOf(tab))
    }

    override val tabsCount: Int
        get() = tabsManager.size()

    /**
     * Hide the ActionBar if we are in full-screen
     */
    override fun hideActionBar() {
        if (isFullScreen) {
            doHideToolBar()
        }
    }

    /**
     * The homepage asked for immersive mode (full-screen pack editor): the native tool bar
     * must stay hidden while it is up. [showActionBar] honors this flag so focus/scroll/
     * load re-show edges can't pop the bar back over the editor; the page releases it when
     * the editor closes.
     */
    override fun onHomepageImmersive(aTab: WebPageTab, active: Boolean) {
        Timber.d("Homepage immersive: %s (tab %s)", active, aTab.id)
        iHomepageImmersiveTab = if (active) aTab else null
        if (tabsManager.currentTab === aTab) {
            if (active) {
                cancelHideToolBarTimeout()
                doHideToolBar()
            } else {
                showActionBar()
            }
        }
    }

    /** True only while the current tab's homepage asked for immersive mode. */
    private fun isHomepageImmersive(): Boolean =
        iHomepageImmersiveTab != null && tabsManager.currentTab === iHomepageImmersiveTab

    /**
     * Display the ActionBar if it was hidden. Also re-arms the "Hide tool bar after"
     * countdown: the previous countdown was consumed by the last auto-hide, and when the
     * tool bar comes back while the web view already holds input focus (back re-show,
     * scroll-up re-show, switching to an already-loaded tab) no focus-gain edge will ever
     * arm it again, so the tool bar would stay stuck visible. Guarded on !isLoading (the
     * WebPageClient re-show during load must not arm - the load->loaded edge will) and on
     * webview focus (a tool bar shown for search/menu focus is dismissed by focus loss,
     * not by the timeout).
     */
    override fun showActionBar() {
        // Homepage immersive mode (full-screen pack editor) keeps the native tool bar hidden
        if (isHomepageImmersive()) return
        Timber.d("showActionBar")
        iBinding.toolbarInclude.toolbarLayout.visibility = View.VISIBLE
        updateToolbarContentInset()
        if (tabsManager.currentTab?.isLoading != true && currentTabView?.hasFocus() == true)
            scheduleHideToolBarTimeout()
    }

    private fun doHideToolBar() {
        iBinding.toolbarInclude.toolbarLayout.visibility = View.GONE
        updateToolbarContentInset()
    }
    private fun isToolBarVisible() = iBinding.toolbarInclude.toolbarLayout.visibility == View.VISIBLE

    /**
     * Start the "Hide tool bar after" countdown: after
     * [apex.browser.settings.preferences.ConfigurationPreferences.hideToolBarTimeout] seconds the
     * tool bar hides (if it is visible, the web view has focus and nothing blocks auto-hide).
     *
     * The countdown is only armed at four deliberate points: (a) when the current page
     * transitions from loading to loaded, (b) whenever the web view gains input focus (e.g.
     * after the search field is edited, a menu is dismissed, or switching to an
     * already-loaded tab), (c) when the app returns to the foreground, and (d) whenever the
     * tool bar is re-shown via [showActionBar] while the web view already holds focus (back,
     * scroll-up or tab switch) - without that last one the re-shown tool bar stays stuck,
     * because the countdown was consumed by the previous auto-hide. It is deliberately
     * NOT re-armed by other tab-state callbacks ([onTabChanged] also fires on onPageFinished,
     * which can happen several times for one load, and on theme-color reports), because on
     * busy pages those arrive more often than the timeout itself and kept restarting the
     * countdown until it never completed. The countdown is cancelled by a new page load,
     * HTML5 video fullscreen and app stop. A timeout of 0 disables the feature.
     */
    /**
     * Start the "Hide tool bar after" countdown.
     *
     * The countdown is only armed at four deliberate points: (a) when the current page
     * transitions from loading to loaded, (b) whenever the web view gains input focus (e.g.
     * after the search field is edited, a menu is dismissed, or switching to an
     * already-loaded tab), (c) when the app returns to the foreground, and (d) whenever the
     * tool bar is re-shown via [showActionBar] while the web view already holds focus (back,
     * scroll-up or tab switch) - without that last one the re-shown tool bar stays stuck,
     * because the countdown was consumed by the previous auto-hide. It is deliberately
     * NOT re-armed by other tab-state callbacks ([onTabChanged] also fires on onPageFinished,
     * which can happen several times for one load, and on theme-color reports), because on
     * busy pages those arrive more often than the timeout itself and kept restarting the
     * countdown until it never completed. The countdown is cancelled by a new page load,
     * HTML5 video fullscreen and app stop. A timeout of 0 disables the feature.
     *
     * The timer itself lives in [ToolbarAutoHideController]; this class only supplies the state
     * its guards read.
     */
    private fun scheduleHideToolBarTimeout() = toolbarAutoHide.schedule()

    /**
     * Cancel a pending "Hide tool bar after" countdown, if any.
     */
    private fun cancelHideToolBarTimeout() = toolbarAutoHide.cancel()

    /**
     * Whether the tool bar may hide on its own right now: the window has focus, the page (not the
     * address field) has focus, no menu or drawer is open and no video is in HTML5 fullscreen.
     * Never hide while the search field holds focus, so the bar is not yanked out mid-edit.
     */
    private fun canAutoHideToolBarNow(): Boolean {
        if (!hasWindowFocus() || isInPictureInPictureMode) return false
        // Never hide while the search field (or anything else) is focused.
        if (currentTabView?.hasFocus() != true) return false
        // Keep the tool bar up while a menu / panel is open so we don't yank it out from under the user
        if (iMenuCustom.isShowing || iMenuSessions.isShowing) return false
        if (iBinding.drawerLayout.isDrawerOpen(Gravity.START) ||
            iBinding.drawerLayout.isDrawerOpen(Gravity.END) ||
            iBinding.drawerLayout.isDrawerOpen(Gravity.LEFT) ||
            iBinding.drawerLayout.isDrawerOpen(Gravity.RIGHT)) return false
        // Never hide while a video is in HTML5 fullscreen
        if (customView != null) return false
        return true
    }

    private fun toggleToolBar() : Boolean
    {
        return if (isToolBarVisible()) {
            doHideToolBar()
            currentTabView?.requestFocus()
            false
        } else {
            showActionBar()
            iBindingToolbarContent.buttonMore.requestFocus()
            true
        }
    }


    override fun handleBookmarksChange() {
        val currentTab = tabsManager.currentTab
        if (currentTab != null && currentTab.url.isBookmarkUrl()) {
            currentTab.loadBookmarkPage()
        }
        if (currentTab != null) {
            bookmarksView?.handleUpdatedUrl(currentTab.url)
        }
        suggestionsAdapter?.refreshBookmarks()
    }

    override fun handleDownloadDeleted() {
        val currentTab = tabsManager.currentTab
        if (currentTab != null && currentTab.url.isDownloadsUrl()) {
            currentTab.loadDownloadsPage()
        }
        if (currentTab != null) {
            bookmarksView?.handleUpdatedUrl(currentTab.url)
        }
    }

    override fun handleBookmarkDeleted(bookmark: Bookmark) {
        bookmarksView?.handleBookmarkDeleted(bookmark)
        handleBookmarksChange()
    }

    override fun handleNewTab(newTabType: LightningDialogBuilder.NewTab, url: String) {
        val urlInitializer = UrlInitializer(url)
        when (newTabType) {
            LightningDialogBuilder.NewTab.FOREGROUND -> tabsManager.newTab(urlInitializer, true)
            LightningDialogBuilder.NewTab.BACKGROUND -> tabsManager.newTab(urlInitializer, false)
            LightningDialogBuilder.NewTab.INCOGNITO -> {
                closePanels()
                val intent = IncognitoActivity.createIntent(this, url.toUri())
                startActivity(intent)
                overridePendingTransition(R.anim.slide_up_in, R.anim.fade_out_scale)
            }
        }
    }


    //var refreshButtonResId = R.drawable.ic_action_refresh

    /**
     * This method lets the search bar know that the page is currently loading
     * and that it should display the stop icon to indicate to the user that
     * pressing it stops the page from loading
     *
     *  TODO: Should we just have two buttons and manage their visibility?
     *  That should also animate the transition I guess.
     */
    private fun setIsLoading(isLoading: Boolean) {
        if (!searchView.hasFocus()) {
            iBindingToolbarContent.addressBarInclude.searchSslStatus.updateVisibilityForContent()
        }

        // Refresh the button from the current tab loading state rather than the passed
        // parameter, which may reflect a stale/out-of-order progress report.

        // Set stop or reload icon according to current load status
        //setMenuItemIcon(R.id.action_reload, if (isLoading) R.drawable.ic_action_delete else R.drawable.ic_action_refresh)
        updateReloadButton()

        // That fancy animation would be great but somehow it looks like it is causing issues making the button unresponsive.
        // I'm guessing it is conflicting with animations from layout change.
        // Animations on Android really are a pain in the ass, half baked crappy implementations.
        /*
        button_reload.let {
            val imageRes = if (isLoading) R.drawable.ic_action_delete else R.drawable.ic_action_refresh
            // Only change our image if needed otherwise we animate for nothing
            // Therefore first check if the selected image is already displayed
            if (refreshButtonResId != imageRes){
                refreshButtonResId = imageRes
                if (it.animation==null) {
                    val transition = AnimationUtils.createRotationTransitionAnimation(it, refreshButtonResId)
                    it.startAnimation(transition)
                }
                else{
                    button_reload.setImageResource(imageRes);
                }
            }
        }
         */

        setupPullToRefresh(resources.configuration)
    }


    /**
     * handle presses on the refresh icon in the search bar, if the page is
     * loading, stop the page, if it is done loading refresh the page.
     * See setIsFinishedLoading and setIsLoading for displaying the correct icon
     */
    private fun refreshOrStop() {
        val currentTab = tabsManager.currentTab
        if (currentTab != null) {
            // Match the action to what the button shows (stop while loading, reload otherwise).
            if (isLoading()) {
                currentTab.stopLoading()
            } else {
                currentTab.reload()
            }
        }
    }

    /**
     * Handle the click event for the views that are using
     * this class as a click listener. This method should
     * distinguish between the various views using their IDs.
     *
     * @param v the view that the user has clicked
     */
    override fun onClick(v: View) {
        val currentTab = tabsManager.currentTab ?: return
        when (v.id) {
            R.id.home_button -> currentTab.apply { requestFocus(); loadHomePage() }
            // When not using drawer for tabs that button is used to show webpage menu
            R.id.tabs_button -> if (configPrefs.tabBarInDrawer) openTabs() else {showMenuWebPage()}
            R.id.button_reload -> refreshOrStop()
            R.id.button_next -> currentTab.findNext()
            R.id.button_back -> currentTab.findPrevious()
            R.id.button_quit -> {
                currentTab.clearFind()
                iBinding.findInPageInclude.root.isVisible = false
                // Hide software keyboard
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(iBinding.findInPageInclude.searchQuery.windowToken, 0)
                //tabsManager.currentTab?.requestFocus()
            }
        }
    }

    /**
     * Handle the callback that permissions requested have been granted or not.
     * This method should act upon the results of the permissions request.
     *
     * @param requestCode  the request code sent when initially making the request
     * @param permissions  the array of the permissions that was requested
     * @param grantResults the results of the permissions requests that provides
     * information on whether the request was granted or not
     */
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        PermissionsManager.getInstance().notifyPermissionsChange(permissions, grantResults)
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    /**
     * If the [drawer] is open, close it and return true. Return false otherwise.
     */
    private fun closeTabsPanelIfOpen(): Boolean =
            if (showingTabs()) {
                closePanelTabs()
                true
            } else {
                false
            }

    /**
     * If the [drawer] is open, close it and return true. Return false otherwise.
     */
    private fun closeBookmarksPanelIfOpen(): Boolean =
            if (showingBookmarks()) {
                closePanelBookmarks()
                true
            } else {
                false
            }


    /**
     * Welcome user after first installation.
     */
    private fun welcomeToApex() {
        MaterialAlertDialogBuilder(this)
                .setCancelable(true)
                .setTitle(R.string.title_welcome)
                .setMessage(R.string.message_welcome)
                .setNegativeButton(R.string.no, null)
                .setPositiveButton(R.string.yes) { _, _ -> val url = getString(R.string.url_app_home_page)
                    val i = Intent(Intent.ACTION_VIEW)
                    i.data = Uri.parse(url)
                    // Make sure we don't send ourselves to the background when closing a tab we opened ourselves
                    i.putExtra("PACKAGE", packageName)
                    startActivity(i)}
                .launch()
    }


    /**
     * Notify user about application update.
     */
    private fun notifyVersionUpdate() {
        // TODO: Consider using snackbar instead to be less intrusive, make it a settings option?
        MaterialAlertDialogBuilder(this)
                .setCancelable(true)
                .setIcon(R.drawable.ic_lightning)
                .setTitle(R.string.dialog_title_updated)
                .setMessage(getString(R.string.dialog_message_updated, BuildConfig.VERSION_NAME))
                .setNegativeButton(R.string.no, null)
                .setPositiveButton(R.string.yes) { _, _ -> val url = getString(R.string.url_app_updates)
                    val i = Intent(Intent.ACTION_VIEW)
                    i.data = Uri.parse(url)
                    // Make sure we don't send ourselves to the background when closing a tab we opened ourselves
                    i.putExtra("PACKAGE", packageName)
                    startActivity(i)}
                .launch()
    }


    /**
     * Check for update on slions.net.
     */
    private fun checkForUpdates() {
        val url = getString(R.string.slions_update_check_url)
        // Request a JSON object response from the provided URL.
        val request = object: JsonObjectRequest(Request.Method.GET, url, null,
                Response.Listener<JSONObject> { response ->

                    val latestVersion = response.getJSONArray("versions").getJSONObject(0).getString("version_string")
                    if (latestVersion != BuildConfig.VERSION_NAME) {
                        // We have an update available, tell our user about it
                        makeSnackbar(
                                getString(R.string.update_available) + " - v" + latestVersion, 5000, if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM) //Snackbar.LENGTH_LONG
                                .setAction(R.string.show, OnClickListener {
                                    val url = getString(R.string.url_app_home_page)
                                    val i = Intent(Intent.ACTION_VIEW)
                                    i.data = Uri.parse(url)
                                    // Make sure we don't send ourselves to the background when closing a tab we opened ourselves
                                    i.putExtra("PACKAGE", packageName)
                                    startActivity(i)
                                }).show()
                    }

                    //Log.d(TAG,response.toString())
                },
                Response.ErrorListener { error: VolleyError ->
                    // Just ignore error for background update check
                    // Use the following for network status code
                    // Though networkResponse can be null in flight mode for instance
                    // error.networkResponse.statusCode.toString()

                }
        ){
            @Throws(AuthFailureError::class)
            override fun getHeaders(): Map<String, String> {
                val params: MutableMap<String, String> = HashMap()
                // Provide here slions.net API key as part of this requests HTTP headers
                params["XF-Api-Key"] = getString(R.string.slions_api_key)
                return params
            }
        }

        request.tag = TAG
        // Add the request to the RequestQueue.
        queue.add(request)
    }

    var iLastTouchUpPosition: Point = Point()

    /**
     * TODO: Unused
     */
    override fun dispatchTouchEvent(anEvent: MotionEvent?): Boolean {

        when (anEvent?.action) {
            MotionEvent.ACTION_UP -> {
                iLastTouchUpPosition.x = anEvent.x.toInt()
                iLastTouchUpPosition.y = anEvent.y.toInt()

            }
        }
        return super.dispatchTouchEvent(anEvent)
    }

    /**
     * Implement [WebBrowser.onMaxTabReached]
     */
    override fun onMaxTabReached() {
        // Show a message telling the user to contribute.
        // It provides a link to our settings Contribute section.
        makeSnackbar(
                getString(R.string.max_tabs), 10000, if (configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM) //Snackbar.LENGTH_LONG
                .setAction(R.string.show, OnClickListener {
                    // We want to launch our settings activity
                    val i = Intent(this, SettingsActivity::class.java)
                    /** See [SettingsActivity.onResume] for details of how this is handled on the other side */
                    // Tell our settings activity to load our Contribute/Sponsorship fragment
                    i.putExtra(FRAGMENT_CLASS_NAME, SponsorshipSettingsFragment::class.java.name)
                    startActivity(i)
                }).show()
    }

    /**
     * Implement [WebBrowser.setAddressBarText]
     */
    override fun setAddressBarText(aText: String) {
        Timber.d("setAddressBarText: $aText")
        mainHandler.postDelayed({
            Timber.d("setAddressBarText: $aText")
            // Emulate tap to open up soft keyboard if needed
            searchView.simulateTap()
            searchView.setText(aText)
            searchView.selectAll()
            // Large one second delay to be safe otherwise we no-op or find the UI in a weird state
        }, 1000)
    }

    /**
     *
     */
    private fun stringContainsItemFromList(inputStr: String, items: Array<String>): Boolean {
        for (i in items.indices) {
            if (inputStr.contains(items[i])) {
                return true
            }
        }
        return false
    }

    /**
     * Show the page tools dialog.
     */
    @SuppressLint("CutPasteId")
    @Suppress("RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    fun showPageToolsDialog(position: Int) {
        if (position < 0) {
            return
        }
        val currentTab = tabsManager.currentTab ?: return

        BrowserDialog.showWithIcons(this, this.getString(R.string.dialog_tools_title),
            /*
            DialogItem(
                icon = this.drawable(R.drawable.ic_baseline_code_24),
                title = R.string.page_source) {
                currentTab.webView?.evaluateJavascript("""(function() {
                        return "<html>" + document.getElementsByTagName('html')[0].innerHTML + "</html>";
                     })()""".trimMargin()) {
                    // Hacky workaround for weird WebView encoding bug
                    var name = it?.replace("\\u003C", "<")
                    name = name?.replace("\\n", System.getProperty("line.separator").toString())
                    name = name?.replace("\\t", "")
                    name = name?.replace("\\\"", "\"")
                    name = name?.substring(1, name.length - 1)

                    val builder = MaterialAlertDialogBuilder(this)
                    val inflater = this.layoutInflater
                    builder.setTitle(R.string.page_source)
                    val dialogLayout = inflater.inflate(R.layout.dialog_view_source, null)
                    val editText = dialogLayout.findViewById<CodeEditor>(R.id.dialog_multi_line)
                    editText.setText(name, 1)
                    builder.setView(dialogLayout)
                    builder.setNegativeButton(R.string.action_cancel) { _, _ -> }
                    builder.setPositiveButton(R.string.action_ok) { _, _ ->
                        editText.setText(editText.text?.toString()?.replace("\'", "\\\'"), 1)
                        currentTab.loadUrl("javascript:(function() { document.documentElement.innerHTML = '" + editText.text.toString() + "'; })()")
                    }
                    builder.show()
                }
            },*/
            DialogItem(
                icon= this.drawable(R.drawable.ic_script_add),
                title = R.string.inspect){
                val builder = MaterialAlertDialogBuilder(this)
                val inflater = this.layoutInflater
                builder.setTitle(R.string.inspect)
                val dialogLayout = inflater.inflate(R.layout.dialog_code_editor, null)
                val codeView: CodeView = dialogLayout.findViewById(R.id.dialog_multi_line)
                codeView.text.toString()
                builder.setView(dialogLayout)
                builder.setNegativeButton(R.string.action_cancel) { _, _ -> }
                builder.setPositiveButton(R.string.action_ok) { _, _ -> currentTab.loadUrl("javascript:(function() {" + codeView.text.toString() + "})()") }
                builder.show()
            },
            DialogItem(
                icon = this.drawable(R.drawable.ic_cookie_outline),
                title = R.string.edit_cookies) {
                val cookieManager = CookieManager.getInstance()
                if (cookieManager.getCookie(currentTab.url) != null) {
                    val builder = MaterialAlertDialogBuilder(this)
                    val inflater = this.layoutInflater
                    builder.setTitle(R.string.site_cookies)
                    val dialogLayout = inflater.inflate(R.layout.dialog_code_editor, null)
                    val codeView: CodeView = dialogLayout.findViewById(R.id.dialog_multi_line)
                    codeView.setText(cookieManager.getCookie(currentTab.url))
                    builder.setView(dialogLayout)
                    builder.setNegativeButton(R.string.action_cancel) { _, _ -> }
                    builder.setPositiveButton(R.string.action_ok) { _, _ ->
                        val cookiesList = codeView.text.toString().split(";")
                        cookiesList.forEach { item ->
                            CookieManager.getInstance().setCookie(currentTab.url, item)
                        }
                    }
                    builder.show()
                }

            },
            DialogItem(
                icon = this.drawable(R.drawable.ic_tabs),
                title = R.string.close_tab) {
                tabsManager.deleteTab(position)
            },
            DialogItem(
                icon = this.drawable(R.drawable.ic_delete_forever),
                title = R.string.close_all_tabs) {
                tabsManager.closeAllOtherTabs()
            },
            DialogItem(
                icon = this.drawable(R.drawable.round_clear_24),
                title = R.string.exit, onClick = this::closeBrowser)
        )
    }



    @RequiresApi(Build.VERSION_CODES.N)
    lateinit var iShortcuts: apex.browser.keyboard.Shortcuts

    /**
     *
     */
    private fun createKeyboardShortcuts() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            iShortcuts = apex.browser.keyboard.Shortcuts(this)
        }
    }

    /**
     * Publish keyboard shortcuts so that user can see them when doing Meta+/?
     */
    @RequiresApi(Build.VERSION_CODES.N)
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup?>, menu: android.view.Menu?, deviceId: Int) {

        // Publish our shortcuts, could publish a different list based on current state too
        if (iShortcuts.iList.isNotEmpty()) {
                data.add(KeyboardShortcutGroup(getString(R.string.app_name), iShortcuts.iList))
        }

        super.onProvideKeyboardShortcuts(data, menu, deviceId)
    }

    /**
     * Needed to have animations while navigating our settings.
     * Also used to back up our stack.
     * See [PreferenceFragmentCompat.onPreferenceTreeClick].
     */
    @SuppressLint("PrivateResource")
    override fun onPreferenceStartFragment(caller: PreferenceFragmentCompat, preference: Preference): Boolean {
        val fragmentManager: FragmentManager = caller.parentFragmentManager

        // No actual fragment specified, just a back action
        if (preference.fragment == "back") {
            if (fragmentManager.backStackEntryCount >=1) {
                // Go back to previous fragment if any
                fragmentManager.popBackStack()
            } else {
                // Close our bottom sheet if not previous fragment
                // Needed for the case where we jump directly to a domain settings without going through option
                // Notably happening when security error is set to no and snackbar action is shown
                // Actually should not be needed now that we hide the back button in that case.
                iBottomSheet.dismiss()
            }

            return true
        }

        // Launch specified fragment
        val args: Bundle = preference.extras
        val fragment = fragmentManager.fragmentFactory.instantiate(classLoader, preference.fragment!!)
        fragment.arguments = args
        fragmentManager.beginTransaction()
            // Use standard bottom sheet animations
            .setCustomAnimations(com.google.android.material.R.anim.design_bottom_sheet_slide_in,
                com.google.android.material.R.anim.design_bottom_sheet_slide_out,
                com.google.android.material.R.anim.design_bottom_sheet_slide_in,
                com.google.android.material.R.anim.design_bottom_sheet_slide_out)
            .replace((caller.requireView().parent as View).id, fragment)
            .addToBackStack(null)
            .commit()
        return true;
    }

    companion object {

        private const val TAG = "BrowserActivity"

        const val INTENT_PANIC_TRIGGER = "info.guardianproject.panic.action.TRIGGER"

        /**
         * Custom action to open the configuration settings bottom sheet (see [openConfigurationBottomSheet]).
         */
        const val INTENT_OPEN_CONFIGURATION = "fulguris.action.OPEN_CONFIGURATION"

        private const val FILE_CHOOSER_REQUEST_CODE = 1111

        // Constant
        private val MATCH_PARENT = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        private val COVER_SCREEN_PARAMS = FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)

    }

}
