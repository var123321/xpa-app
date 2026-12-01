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

import android.content.Context
import androidx.preference.PreferenceManager
import org.json.JSONArray

/**
 * The user's recent search queries, newest first.
 *
 * Only *queries* are stored here — never search-results URLs and never page visits
 * (those live in the history database). Stealth/incognito sessions never touch it.
 */
class RecentSearches(context: Context) {

    private val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    /** The stored queries, newest first, at most [MAX_ENTRIES]. */
    fun all(): List<String> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Record [query] as the most recent search, de-duplicating case-insensitively. */
    fun add(query: String) {
        val value = query.trim()
        if (value.isEmpty()) return
        val updated = buildList {
            add(value)
            all().filterTo(this) { !it.equals(value, ignoreCase = true) }
        }.take(MAX_ENTRIES)
        save(updated)
    }

    /** Remove a single query from recent searches. */
    fun remove(query: String) {
        val value = query.trim()
        if (value.isEmpty()) return
        val updated = all().filter { !it.equals(value, ignoreCase = true) }
        save(updated)
    }

    /** Forget every stored query. */
    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    /**
     * Put [entries] back exactly as they were, newest first — the undo of [clear].
     * A snapshot taken from [all] round-trips through here unchanged.
     */
    fun restore(entries: List<String>) {
        if (entries.isEmpty()) {
            clear()
            return
        }
        save(entries.take(MAX_ENTRIES))
    }

    private fun save(entries: List<String>) {
        val array = JSONArray()
        entries.forEach(array::put)
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "pref_key_recent_searches"
        const val MAX_ENTRIES = 10
    }
}
