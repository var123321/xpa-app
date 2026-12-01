package apex.browser.html.download

import apex.browser.R
import apex.browser.constant.FILE
import apex.browser.database.downloads.DownloadEntry
import apex.browser.database.downloads.DownloadsRepository
import apex.browser.html.HtmlPageFactory
import apex.browser.html.ListPageReader
import apex.browser.settings.preferences.UserPreferences
import apex.browser.App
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
import io.reactivex.Single
import java.io.File
import java.io.FileWriter
import javax.inject.Inject

/**
 * The factory for the downloads page.
 */
@Reusable
class DownloadPageFactory @Inject constructor(
    private val application: Application,
    private val userPreferences: UserPreferences,
    private val manager: DownloadsRepository,
    private val listPageReader: ListPageReader
) : HtmlPageFactory {

    override fun buildPage(): Single<String> = manager
        .getAllDownloads()
        .map { list ->
            // Theme the page and fill the empty state. This page previously rendered
            // with the raw ${...} tokens still in the CSS (i.e. no theming at all).
            parse(listPageReader.provideHtml()
                .replace("\${pageTitle}", application.getString(R.string.action_downloads))
                .replace("\${backgroundColor}", htmlColor(ThemeUtils.getSurfaceColor(App.currentContext())))
                .replace("\${textColor}", htmlColor(ThemeUtils.getColor(App.currentContext(),R.attr.colorOnSurface)))
                .replace("\${secondaryTextColor}", htmlColor(ThemeUtils.getColor(App.currentContext(),R.attr.colorSecondary)))
                .replace("\${dividerColor}", htmlColor(ThemeUtils.getColor(App.currentContext(),R.attr.colorOutline)))
                .replace("\${emptyTitle}", application.getString(R.string.downloads_empty_title))
                .replace("\${emptyMessage}", application.getString(R.string.downloads_empty_message))
            ) andBuild {
                title { application.getString(R.string.action_downloads) }
                body {
                    val repeatableElement = id("repeated").removeElement()
                    // Empty state, re-appended below only when there is nothing to list.
                    val emptyElement = id("empty").removeElement()
                    id("content") {
                        list.forEach {
                            appendChild(repeatableElement.clone {
                                tag("a") { attr("href", createFileUrl(it.title)) }
                                id("title") { text(createFileTitle(it)) }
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
        .map { content -> Pair(createDownloadsPageFile(), content) }
        .doOnSuccess { (page, content) ->
            FileWriter(page, false).use { it.write(content) }
        }
        .map { (page, _) -> "$FILE$page" }


    private fun createDownloadsPageFile(): File = File(application.filesDir, FILENAME)

    private fun createFileUrl(fileName: String): String = "$FILE${userPreferences.downloadDirectory}/$fileName"

    private fun createFileTitle(downloadItem: DownloadEntry): String {
        val contentSize = if (downloadItem.contentSize.isNotBlank()) {
            "[${downloadItem.contentSize}]"
        } else {
            ""
        }

        return "${downloadItem.title} $contentSize"
    }

    companion object {

        const val FILENAME = "downloads.html"

    }

}
