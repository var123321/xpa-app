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
            "Midnight", "Ember" -> DARK
            "Paper", "Ivory", "Ice", "Forest" -> LIGHT
            else -> DEFAULT
        }
    }
}
