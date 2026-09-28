package apex.browser.di

import apex.browser.browser.cleanup.DelegatingExitCleanup
import apex.browser.browser.cleanup.ExitCleanup
import apex.browser.database.adblock.UserRulesDatabase
import apex.browser.database.adblock.UserRulesRepository
import apex.browser.database.bookmark.BookmarkDatabase
import apex.browser.database.bookmark.BookmarkRepository
import apex.browser.database.downloads.DownloadsDatabase
import apex.browser.database.downloads.DownloadsRepository
import apex.browser.database.history.HistoryDatabase
import apex.browser.database.history.HistoryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Dependency injection module used to bind implementations to interfaces.
 * SL: Looks like those are still actually needed.
 */
@Module
@InstallIn(SingletonComponent::class)
interface AppBindsModule {

    @Binds
    fun bindsExitCleanup(delegatingExitCleanup: DelegatingExitCleanup): ExitCleanup

    @Binds
    fun bindsBookmarkModel(bookmarkDatabase: BookmarkDatabase): BookmarkRepository

    @Binds
    fun bindsDownloadsModel(downloadsDatabase: DownloadsDatabase): DownloadsRepository

    @Binds
    fun bindsHistoryModel(historyDatabase: HistoryDatabase): HistoryRepository

    @Binds
    fun bindsAbpRulesRepository(apbRulesDatabase: UserRulesDatabase): UserRulesRepository

}
