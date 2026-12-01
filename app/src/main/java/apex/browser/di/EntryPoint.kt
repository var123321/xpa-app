package apex.browser.di

import apex.browser.adblock.AbpBlockerManager
import apex.browser.adblock.AbpUserRules
import apex.browser.adblock.AdblockStats
import apex.browser.adblock.NoOpAdBlocker
import apex.browser.browser.TabsManager
import apex.browser.database.bookmark.BookmarkRepository
import apex.browser.database.downloads.DownloadsRepository
import apex.browser.database.history.HistoryRepository
import apex.browser.dialog.LightningDialogBuilder
import apex.browser.download.DownloadHandler
import apex.browser.favicon.FaviconModel
import apex.browser.html.homepage.HomePageFactory
import apex.browser.js.InvertPage
import apex.browser.js.NestedScrollDetect
import apex.browser.js.BlobDownload
import apex.browser.js.BlobHook
import apex.browser.js.SetMetaViewport
import apex.browser.js.TextReflow
import apex.browser.js.ThemeColor
import apex.browser.network.NetworkConnectivityModel
import apex.browser.search.SearchEngineProvider
import apex.browser.settings.preferences.UserPreferences
import apex.browser.view.webrtc.WebRtcPermissionsModel
import android.app.DownloadManager
import android.content.ClipboardManager
import android.content.SharedPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.reactivex.Scheduler

/**
 * Provide access to all our injectable classes.
 * Virtual fields can't resolve qualifiers for some reason.
 * Therefore we use functions where qualifiers are needed.
 *
 * Just add your class here if you need it.
 *
 * TODO: See if and how we can use the 'by' syntax to initialize usage of those.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HiltEntryPoint {

    val bookmarkRepository: BookmarkRepository
    val userPreferences: UserPreferences
    @UserPrefs
    fun userSharedPreferences(): SharedPreferences
    val historyRepository: HistoryRepository
    @DatabaseScheduler
    fun databaseScheduler(): Scheduler
    @NetworkScheduler
    fun networkScheduler(): Scheduler
    @DiskScheduler
    fun diskScheduler(): Scheduler
    @MainScheduler
    fun mainScheduler(): Scheduler
    val searchEngineProvider: SearchEngineProvider
    val textReflowJs: TextReflow
    val invertPageJs: InvertPage
    val setMetaViewport: SetMetaViewport
    val themeColorJs: ThemeColor
    val nestedScrollDetectJs: NestedScrollDetect
    val blobDownloadJs: BlobDownload
    val blobHookJs: BlobHook
    val mediaPlaybackJs: apex.browser.js.MediaPlayback
    val homePageFactory: HomePageFactory
    val abpBlockerManager: AbpBlockerManager
    val noopBlocker: NoOpAdBlocker
    val networkEngineManager: apex.browser.network.NetworkEngineManager
    val userScriptManager: apex.browser.userscript.UserScriptManager
    val dialogBuilder: LightningDialogBuilder
    val networkConnectivityModel: NetworkConnectivityModel
    val faviconModel: FaviconModel
    val webRtcPermissionsModel: WebRtcPermissionsModel
    val abpUserRules: AbpUserRules
    val adblockStats: AdblockStats
    val downloadHandler: DownloadHandler
    val downloadManager: DownloadManager
    val downloadsRepository: DownloadsRepository
    var tabsManager: TabsManager
    var clipboardManager: ClipboardManager

}
