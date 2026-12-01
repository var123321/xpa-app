package apex.browser.html.history

import apex.browser.App
import apex.browser.R
import apex.browser.constant.FILE
import apex.browser.database.history.HistoryRepository
import apex.browser.html.HtmlPageFactory
import apex.browser.html.ListPageReader
import apex.browser.utils.ThemeUtils
import apex.browser.utils.htmlColor
import android.app.Application
import dagger.Reusable
import apex.browser.html.jsoup.andBuild
import apex.browser.html.jsoup.body
import apex.browser.html.jsoup.clone
import apex.browser.html.jsoup.id
import apex.browser.html.jsoup.parse
import apex.browser.html.jsoup.removeElement
import apex.browser.html.jsoup.tag
import apex.browser.html.jsoup.title
import io.reactivex.Completable
import io.reactivex.Single
import java.io.File
import java.io.FileWriter
import javax.inject.Inject

/**
 * Factory for the history page.
 */
@Reusable
class HistoryPageFactory @Inject constructor(
    private val listPageReader: ListPageReader,
    private val application: Application,
    private val historyRepository: HistoryRepository
) : HtmlPageFactory {

    private val title = application.getString(R.string.action_history)

    override fun buildPage(): Single<String> = historyRepository
        .lastHundredVisitedHistoryEntries()
        .map { list ->
            parse(listPageReader.provideHtml()
                    // Show localized page title
                    .replace("\${pageTitle}", application.getString(R.string.action_history))
                    // Theme our page first
                    .replace("\${backgroundColor}", htmlColor(ThemeUtils.getSurfaceColor(App.currentContext())))
                    .replace("\${textColor}", htmlColor(ThemeUtils.getColor(App.currentContext(),R.attr.colorOnSurface)))
                    .replace("\${secondaryTextColor}", htmlColor(ThemeUtils.getColor(App.currentContext(),R.attr.colorSecondary)))
                    .replace("\${dividerColor}", htmlColor(ThemeUtils.getColor(App.currentContext(),R.attr.colorOutline)))
                    // Empty-state wording is per consumer (history / downloads share this template).
                    .replace("\${emptyTitle}", application.getString(R.string.history_empty_title))
                    .replace("\${emptyMessage}", application.getString(R.string.history_empty_message))
            ) andBuild {
                title { title }
                body {
                    val repeatedElement = id("repeated").removeElement()
                    // Empty state, re-appended below only when there is nothing to list.
                    val emptyElement = id("empty").removeElement()
                    id("content") {
                        list.forEach {
                            appendChild(repeatedElement.clone {
                                tag("a") { attr("href", it.url) }
                                id("title") { text(it.title) }
                                id("url") { text(it.url) }
                            })
                        }
                        if (list.isEmpty()) {
                            appendChild(emptyElement)
                        }
                    }
                }
            }
        }
        .map { content -> Pair(createHistoryPage(), content) }
        .doOnSuccess { (page, content) ->
            FileWriter(page, false).use { it.write(content) }
        }
        .map { (page, _) -> "$FILE$page" }

    /**
     * Use this observable to immediately delete the history page. This will clear the cached
     * history page that was stored on file.
     *
     * @return a completable that deletes the history page when subscribed to.
     */
    fun deleteHistoryPage(): Completable = Completable.fromAction {
        with(createHistoryPage()) {
            if (exists()) {
                delete()
            }
        }
    }

    private fun createHistoryPage() = File(application.filesDir, FILENAME)

    companion object {
        const val FILENAME = "history.html"
    }

}
