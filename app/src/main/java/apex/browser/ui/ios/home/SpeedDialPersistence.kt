package apex.browser.ui.ios.home

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists Home Screen Speed Dial groups (including added Community Packs)
 * to SharedPreferences so installed packs and custom folders survive app restarts.
 *
 * Writes are `commit()`-checked and keep the previous generation as a backup, and a payload
 * that fails to parse is preserved under its own key instead of being replaced by the stock
 * library: a single unreadable write used to wipe every group the user had arranged, because
 * [load] reported "nothing saved" and the home screen re-seeded over it.
 */
object SpeedDialPersistence {
    private const val PREFS_NAME = "apex_speed_dial_prefs"
    private const val KEY_GROUPS_JSON = "speed_dial_groups_v1"
    private const val KEY_GROUPS_BACKUP = "speed_dial_groups_v1_backup"
    private const val KEY_GROUPS_DAMAGED = "speed_dial_groups_v1_damaged"
    private const val KEY_PENDING_GROUPS = "pending_onboarding_groups_v1"

    /** What the saved library looked like when [load] ran. */
    sealed interface Library {
        /** Nothing has ever been stored — safe to seed. */
        data object Empty : Library

        /** A readable library. May legitimately be empty if the user deleted every group. */
        data class Saved(val groups: List<SiteGroup>) : Library

        /**
         * The stored JSON could not be parsed. [recovered] is the last readable generation
         * (the backup taken before the previous save), so the caller can still show something
         * without overwriting whatever is on disk.
         */
        data class Damaged(val recovered: List<SiteGroup>) : Library
    }

    /**
     * Names the curated groups were shipped with before they were renamed. The library is
     * saved as-is, so an install that predates a rename would otherwise keep the old label
     * forever — [initialGroups] only seeds installs that have no saved library yet.
     * Keyed by id, and only applied to the exact old name, so a user who named a group
     * "Media" themselves is left alone.
     */
    private val LEGACY_GROUP_NAMES = mapOf("media" to ("Media" to "Movies & TV"))

    private fun migrateGroupName(id: String, name: String): String {
        val rename = LEGACY_GROUP_NAMES[id] ?: return name
        return if (name == rename.first) rename.second else name
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): Library {
        val prefs = prefs(context)
        val raw = prefs.getString(KEY_GROUPS_JSON, null) ?: return Library.Empty
        parse(raw)?.let { return Library.Saved(it) }
        // Unreadable: keep the exact bytes (a future build, or `run-as cat`, can still salvage
        // them) and fall back to the previous generation instead of treating it as first run.
        runCatching { prefs.edit().putString(KEY_GROUPS_DAMAGED, raw).commit() }
        val recovered = prefs.getString(KEY_GROUPS_BACKUP, null)?.let { parse(it) }
        return Library.Damaged(recovered.orEmpty())
    }

    private fun parse(raw: String): List<SiteGroup>? = try {
        val arr = JSONArray(raw)
        val list = mutableListOf<SiteGroup>()
        for (i in 0 until arr.length()) {
            val gObj = arr.getJSONObject(i)
            val id = gObj.optString("id", "group-$i")
            val name = migrateGroupName(id, gObj.optString("name", "Group"))
            val emoji = gObj.optString("emoji", "\uD83D\uDCC1")
            val colorHex = gObj.optString("color", "#007AFF")
            val color = try {
                Color(android.graphics.Color.parseColor(colorHex))
            } catch (_: Exception) {
                Color(0xFF007AFF)
            }

            val sitesList = mutableListOf<QuickAccessSite>()
            val sitesArr = gObj.optJSONArray("sites")
            if (sitesArr != null) {
                for (j in 0 until sitesArr.length()) {
                    val sObj = sitesArr.getJSONObject(j)
                    val title = sObj.optString("title", "Site")
                    val url = sObj.optString("url", "")
                    val domain = sObj.optString("domain", "")
                    val sColorHex = sObj.optString("color", "#007AFF")
                    val sColor = try {
                        Color(android.graphics.Color.parseColor(sColorHex))
                    } catch (_: Exception) {
                        Color(0xFF007AFF)
                    }
                    val iconUrl = if (sObj.has("iconUrl")) sObj.getString("iconUrl") else null
                    sitesList.add(QuickAccessSite(title, url, domain, sColor, iconUrl))
                }
            }
            list.add(SiteGroup(id, name, emoji, color, sitesList))
        }
        list
    } catch (_: Exception) {
        null
    }

    private fun encode(groups: List<SiteGroup>): String {
        val arr = JSONArray()
        for (g in groups) {
            val gObj = JSONObject()
            gObj.put("id", g.id)
            gObj.put("name", g.name)
            gObj.put("emoji", g.emoji)
            val gc = g.color
            val gHex = String.format("#%02X%02X%02X", (gc.red * 255).toInt(), (gc.green * 255).toInt(), (gc.blue * 255).toInt())
            gObj.put("color", gHex)

            val sArr = JSONArray()
            for (s in g.sites) {
                val sObj = JSONObject()
                sObj.put("title", s.title)
                sObj.put("url", s.url)
                sObj.put("domain", s.domain)
                val sc = s.brandColor
                val sHex = String.format("#%02X%02X%02X", (sc.red * 255).toInt(), (sc.green * 255).toInt(), (sc.blue * 255).toInt())
                sObj.put("color", sHex)
                if (s.iconUrl != null) sObj.put("iconUrl", s.iconUrl)
                sArr.put(sObj)
            }
            gObj.put("sites", sArr)
            arr.put(gObj)
        }
        return arr.toString()
    }

    /**
     * Writes the library and returns whether the write reached disk. The previous payload is
     * kept as [KEY_GROUPS_BACKUP], and a pending onboarding choice is cleared in the *same*
     * commit — so a failed or interrupted seed can never consume the choice without saving it.
     * Call from a background dispatcher: `commit()` fsyncs.
     */
    fun saveGroups(context: Context, groups: List<SiteGroup>): Boolean {
        val json = try {
            encode(groups)
        } catch (_: Exception) {
            return false
        }
        val prefs = prefs(context)
        val previous = prefs.getString(KEY_GROUPS_JSON, null)
        val editor = prefs.edit()
        if (previous != null && previous != json) editor.putString(KEY_GROUPS_BACKUP, previous)
        editor.putString(KEY_GROUPS_JSON, json)
        if (prefs.contains(KEY_PENDING_GROUPS)) editor.remove(KEY_PENDING_GROUPS)
        return runCatching { editor.commit() }.getOrDefault(false)
    }

    /**
     * Records the groups the user kept in onboarding so the very first home screen is
     * seeded with *their* choice rather than the stock set. Consumed by [saveGroups].
     */
    fun savePendingGroups(context: Context, ids: List<String>) {
        runCatching {
            prefs(context).edit()
                .putString(KEY_PENDING_GROUPS, JSONArray(ids).toString())
                .apply()
        }
    }

    /**
     * Reads the onboarding choice without consuming it: only a successful [saveGroups]
     * clears it, so the pick survives a crash between the seed and the write.
     */
    fun pendingGroups(context: Context): List<String>? = try {
        val raw = prefs(context).getString(KEY_PENDING_GROUPS, null) ?: return null
        val arr = JSONArray(raw)
        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}