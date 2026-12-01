package apex.browser.ui.ios.home

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** How a site tile is clipped: the iOS squircle or a plain circle. */
enum class TileShape(val id: String) {
    SQUIRCLE("squircle"),
    CIRCLE("circle");

    companion object {
        fun fromId(id: String?): TileShape = entries.firstOrNull { it.id == id } ?: SQUIRCLE
    }
}

/**
 * How the home screen *looks* — deliberately separate from the speed-dial library
 * ([SpeedDialPersistence]) so "Reset layout" can never delete a group, a site or a
 * favourite. Everything here is presentation or a pointer into the library.
 *
 * [favorites] and [groupOrder] hold URLs and group ids, not objects: they are resolved
 * against the live library on every render, so a site or group that gets deleted simply
 * stops appearing instead of leaving a dangling entry.
 */
data class HomeSettings(
    /** 0 = pick from the window width (4 / 5 / 6), otherwise 3 / 4 / 5. */
    val cardsPerRow: Int = AUTO_COLUMNS,
    val showLabels: Boolean = true,
    val tileShape: TileShape = TileShape.SQUIRCLE,
    val showHeader: Boolean = true,
    val showProtection: Boolean = true,
    val showPacks: Boolean = true,
    val showFavorites: Boolean = true,
    val showQuickAccessTitle: Boolean = true,
    val favorites: List<String> = emptyList(),
    val groupOrder: List<String> = emptyList()
) {
    fun isFavorite(url: String): Boolean = favorites.contains(url)

    /** Star / unstar a site. New favourites append, so the row reads in the order you pinned. */
    fun toggleFavorite(url: String): HomeSettings =
        copy(favorites = if (isFavorite(url)) favorites - url else favorites + url)

    /** Move a group to [toIndex] in the saved order. */
    fun moveGroup(groupId: String, toIndex: Int, liveOrder: List<String>): HomeSettings {
        val order = liveOrder.toMutableList()
        val from = order.indexOf(groupId)
        if (from < 0) return this
        val target = toIndex.coerceIn(0, order.lastIndex)
        if (from == target) return this
        order.add(target, order.removeAt(from))
        return copy(groupOrder = order)
    }

    companion object {
        const val AUTO_COLUMNS = 0
    }
}

object HomePrefs {
    private const val PREFS_NAME = "apex_home_prefs"
    private const val KEY_SETTINGS = "home_settings_v1"
    private const val KEY_SETTINGS_DAMAGED = "home_settings_v1_damaged"

    fun load(context: Context): HomeSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SETTINGS, null)
        if (raw.isNullOrEmpty()) return HomeSettings()
        return try {
            fromJson(JSONObject(raw))
        } catch (_: Exception) {
            // Keep the unreadable payload: it still holds the favourites and the group order,
            // which are user data, not just presentation.
            runCatching { prefs.edit().putString(KEY_SETTINGS_DAMAGED, raw).commit() }
            HomeSettings()
        }
    }

    fun save(context: Context, settings: HomeSettings) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SETTINGS, toJson(settings).toString())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun fromJson(obj: JSONObject): HomeSettings = HomeSettings(
        cardsPerRow = obj.optInt("cardsPerRow", HomeSettings.AUTO_COLUMNS),
        showLabels = obj.optBoolean("showLabels", true),
        tileShape = TileShape.fromId(obj.optString("tileShape", TileShape.SQUIRCLE.id)),
        showHeader = obj.optBoolean("showHeader", true),
        showProtection = obj.optBoolean("showProtection", true),
        showPacks = obj.optBoolean("showPacks", true),
        showFavorites = obj.optBoolean("showFavorites", true),
        showQuickAccessTitle = obj.optBoolean("showQuickAccessTitle", true),
        favorites = obj.optJSONArray("favorites").toStringList(),
        groupOrder = obj.optJSONArray("groupOrder").toStringList()
    )

    private fun toJson(settings: HomeSettings): JSONObject = JSONObject().apply {
        put("cardsPerRow", settings.cardsPerRow)
        put("showLabels", settings.showLabels)
        put("tileShape", settings.tileShape.id)
        put("showHeader", settings.showHeader)
        put("showProtection", settings.showProtection)
        put("showPacks", settings.showPacks)
        put("showFavorites", settings.showFavorites)
        put("showQuickAccessTitle", settings.showQuickAccessTitle)
        put("favorites", JSONArray(settings.favorites))
        put("groupOrder", JSONArray(settings.groupOrder))
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val out = ArrayList<String>(length())
        for (i in 0 until length()) {
            val value = optString(i, "")
            if (value.isNotEmpty()) out.add(value)
        }
        return out
    }
}

/**
 * Groups in the saved order. Ids the settings don't know about (a freshly installed
 * pack, a group created after the order was saved) keep their library order and land
 * after the ones that were explicitly ordered.
 */
fun orderedGroups(groups: List<SiteGroup>, groupOrder: List<String>): List<SiteGroup> {
    if (groupOrder.isEmpty()) return groups
    val byId = groups.associateBy { it.id }
    val ordered = groupOrder.mapNotNull { byId[it] }
    val rest = groups.filter { it.id !in groupOrder }
    return ordered + rest
}

/** The ids in display order — what the reorder list edits. */
fun groupIdOrder(groups: List<SiteGroup>, groupOrder: List<String>): List<String> =
    orderedGroups(groups, groupOrder).map { it.id }

/**
 * Resolve the starred URLs against the live library, preserving the order they were
 * pinned in. A site that was removed drops out silently rather than leaving a gap.
 */
fun favoriteEntries(
    groups: List<SiteGroup>,
    groupOrder: List<String>,
    favorites: List<String>
): List<Pair<SiteGroup, QuickAccessSite>> {
    if (favorites.isEmpty()) return emptyList()
    val byUrl = LinkedHashMap<String, Pair<SiteGroup, QuickAccessSite>>()
    orderedGroups(groups, groupOrder).forEach { group ->
        group.sites.forEach { site -> byUrl.putIfAbsent(site.url, group to site) }
    }
    return favorites.mapNotNull { byUrl[it] }
}
