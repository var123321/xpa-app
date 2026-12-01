package apex.browser

import apex.browser.settings.preferences.IntEnum

/**
 * The available app themes.
 */
enum class AppTheme(override val value: Int) :
    IntEnum {
    DEFAULT(0),
    LIGHT(1),
    WHITE(2),
    DARK(3),
    BLACK(3),
    ;

    companion object {
        /**
         * Map a homepage zine theme to the native app theme so the whole chrome
         * (menus, dialogs, settings, drawers) follows the zine the user picked.
         * Midnight/Ember are dark zines -> DARK app theme; the light zines -> LIGHT.
         */
        fun fromZineTheme(zineTheme: String): AppTheme = when (zineTheme) {
            "Midnight", "Ember", "Moss" -> DARK
            "Paper", "Blush", "Sky" -> LIGHT
            // Retired names: a stored preference from an older build still resolves.
            // "Comet" has no homepage palette and is not selectable anywhere; it only
            // survives in preferences written by builds before the zine set was fixed.
            "Comet" -> DARK
            "Ivory", "Ice", "Forest" -> LIGHT
            else -> DEFAULT
        }
    }
}
