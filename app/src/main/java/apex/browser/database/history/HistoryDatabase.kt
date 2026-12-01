/*
 * Copyright 2014 A.C.R. Development
 */
package apex.browser.database.history

import apex.browser.database.HistoryEntry
import apex.browser.database.databaseDelegate
import apex.browser.extensions.firstOrNullMap
import apex.browser.extensions.useMap
import apex.browser.search.AddressInput
import android.app.Application
import android.content.ContentValues
import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import androidx.annotation.WorkerThread
import io.reactivex.Completable
import io.reactivex.Single
import javax.inject.Inject
import javax.inject.Singleton


/**
 * The disk backed download database. See [HistoryRepository] for function documentation.
 */
@Singleton
@WorkerThread
class HistoryDatabase @Inject constructor(
    application: Application
) : SQLiteOpenHelper(application, DATABASE_NAME, null, DATABASE_VERSION),
    HistoryRepository {

    private val database: SQLiteDatabase by databaseDelegate()

    // Creating Tables
    override fun onCreate(db: SQLiteDatabase) {
        val createHistoryTable = "CREATE TABLE $TABLE_HISTORY(" +
            " $KEY_ID INTEGER PRIMARY KEY," +
            " $KEY_URL TEXT," +
            " $KEY_TITLE TEXT," +
            " $KEY_TIME_VISITED INTEGER" +
            ")"
        db.execSQL(createHistoryTable)
    }

    // Upgrading database
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Drop older table if it exists
        db.execSQL("DROP TABLE IF EXISTS $TABLE_HISTORY")
        // Create tables again
        onCreate(db)
    }

    override fun deleteHistory(): Completable = Completable.fromAction {
        database.run {
            delete(TABLE_HISTORY, null, null)
            close()
        }
    }

    override fun deleteHistoryEntry(url: String): Completable = Completable.fromAction {
        database.delete(TABLE_HISTORY, "$KEY_URL = ?", arrayOf(url))
    }

    override fun visitHistoryEntry(url: String, title: String?): Completable = Completable.fromAction {
        // Legacy bad entries (spec §8): rows saved with a quoted URL as the title
        // ("Search \"http…\"") or a percent-encoded curly quote in the URL.
        database.delete(
            TABLE_HISTORY,
            "$KEY_TITLE LIKE ? OR $KEY_TITLE LIKE ? OR $KEY_URL LIKE ? OR $KEY_URL LIKE ?",
            arrayOf("Search \"%", "Search “%", "%25E2%2580%259C%", "%25E2%2580%259D%")
        )

        // De-duplicate (spec §8): scheme, www., trailing slash and #hash are ignored,
        // so example.com and https://www.example.com/ are the same page. The newest
        // visit replaces all its duplicates.
        val key = AddressInput.historyKey(url)
        val host = Uri.parse(url).host
        val duplicates = if (host != null) {
            database.query(
                TABLE_HISTORY,
                arrayOf(KEY_URL),
                "$KEY_URL LIKE ?",
                arrayOf("%$host%"),
                null,
                null,
                null
            ).useMap { it.getString(0) }
                .filter { AddressInput.historyKey(it) == key }
        } else {
            emptyList()
        }

        if (duplicates.isNotEmpty()) {
            database.delete(
                TABLE_HISTORY,
                "$KEY_URL IN (${duplicates.joinToString(",") { "?" }})",
                duplicates.toTypedArray()
            )
        }

        addHistoryEntry(HistoryEntry(url, title ?: ""))
    }

    override fun findHistoryEntriesContaining(query: String): Single<List<HistoryEntry>> =
        Single.fromCallable {
            val search = "%$query%"

            return@fromCallable database.query(
                TABLE_HISTORY,
                null,
                "$KEY_TITLE LIKE ? OR $KEY_URL LIKE ?",
                arrayOf(search, search),
                null,
                null,
                "$KEY_TIME_VISITED DESC",
                "5"
            ).useMap { it.bindToHistoryEntry() }
        }

    override fun lastHundredVisitedHistoryEntries(): Single<List<HistoryEntry>> =
        Single.fromCallable {
            database.query(
                TABLE_HISTORY,
                null,
                null,
                null,
                null,
                null,
                "$KEY_TIME_VISITED DESC",
                "100"
            ).useMap { it.bindToHistoryEntry() }
        }

    @WorkerThread
    private fun addHistoryEntry(item: HistoryEntry) {
        database.insert(TABLE_HISTORY, null, item.toContentValues())
    }

    @WorkerThread
    fun getHistoryEntry(url: String): String? =
        database.query(
            TABLE_HISTORY,
            arrayOf(KEY_ID, KEY_URL, KEY_TITLE),
            "$KEY_URL = ?",
            arrayOf(url),
            null,
            null,
            null,
            "1"
        ).firstOrNullMap { it.getString(0) }


    fun getAllHistoryEntries(): List<HistoryEntry> {
        return database.query(
            TABLE_HISTORY,
            null,
            null,
            null,
            null,
            null,
            "$KEY_TIME_VISITED DESC"
        ).useMap { it.bindToHistoryEntry() }
    }

    fun getHistoryEntriesCount(): Long = DatabaseUtils.queryNumEntries(database, TABLE_HISTORY)

    private fun HistoryEntry.toContentValues() = ContentValues().apply {
        put(apex.browser.database.history.HistoryDatabase.KEY_URL, url)
        put(apex.browser.database.history.HistoryDatabase.KEY_TITLE, title)
        put(apex.browser.database.history.HistoryDatabase.KEY_TIME_VISITED, lastTimeVisited)
    }

    private fun Cursor.bindToHistoryEntry() = HistoryEntry(
        url = getString(1),
        title = getString(2),
        lastTimeVisited = getLong(3)
    )

    companion object {

        // Database version
        private const val DATABASE_VERSION = 2

        // Database name
        private const val DATABASE_NAME = "historyManager"

        // HistoryEntry table name
        private const val TABLE_HISTORY = "history"

        // HistoryEntry table columns names
        private const val KEY_ID = "id"
        private const val KEY_URL = "url"
        private const val KEY_TITLE = "title"
        private const val KEY_TIME_VISITED = "time"

    }
}
