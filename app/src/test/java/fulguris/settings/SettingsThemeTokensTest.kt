package apex.browser.settings

import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Guards the settings-screen palette: **every app theme must own its settings tokens.**
 *
 * The four theme bases in `res/values/styles.xml` are hand-maintained near-copies, so a
 * colour change is easily applied to one theme and forgotten in another — or, worse, one
 * theme ends up pointing at another theme's tokens. That is exactly what happened to
 * `Theme.App.White.Base`: it resolved `settingsBackground`, `settingsCard`,
 * `settingsStroke`, `settingsTile` and `settingsTileIcon` to the **warm** Light palette
 * (`settings_*_light`, e.g. `#FAF7F2` / `#EFE9DF`) even though the White theme is the
 * *neutral* one (see `values/colors_white.xml`). On a pure-white surface that warm beige
 * hairline plus a warm-tinted tile is both off-palette and the only thing separating the
 * settings cards, so the card hierarchy collapses.
 *
 * `Theme.App.Black.Base` legitimately shares the *dark* palette (it only differs in
 * background), which is why themes map to an expected token-family suffix rather than to
 * their own name.
 *
 * Verified on-device (OnePlus 11, Android 16): White rendered as a flat white list with
 * near-invisible card outlines, against clearly separated cards in Light.
 */
class SettingsThemeTokensTest {

    private companion object {
        /** theme base style -> the token-family suffix its settings colours must carry. */
        val THEMES = linkedMapOf(
            "Theme.App.Light.Base" to "_light",
            "Theme.App.White.Base" to "_white",
            "Theme.App.Dark.Base" to "_dark",
            "Theme.App.Black.Base" to "_dark",
        )

        val SETTINGS_ITEMS = listOf(
            "settingsBackground",
            "settingsCard",
            "settingsStroke",
            "settingsTile",
            "settingsTileIcon",
        )

        /** Unit tests run with the module dir as CWD; be tolerant about which one. */
        fun resFile(name: String): File {
            val candidates = listOf(
                File("src/main/res/$name"),
                File("app/src/main/res/$name"),
            )
            return candidates.firstOrNull { it.isFile }
                ?: error("cannot locate res/$name (looked in ${candidates.joinToString()})")
        }

        fun styleBody(styles: String, styleName: String): String {
            val start = styles.indexOf("<style name=\"$styleName\"")
            if (start < 0) return ""
            val end = styles.indexOf("</style>", start)
            if (end < 0) return ""
            return styles.substring(start, end)
        }

        fun itemValue(body: String, item: String): String? =
            Regex("<item name=\"$item\">\\s*([^<]+?)\\s*</item>")
                .find(body)?.groupValues?.get(1)
    }

    @Test
    fun `every theme owns its settings palette`() {
        val styles = resFile("values/styles.xml").readText()
        val problems = mutableListOf<String>()

        for ((theme, family) in THEMES) {
            val body = styleBody(styles, theme)
            if (body.isEmpty()) {
                problems += "$theme: style block not found"
                continue
            }
            for (item in SETTINGS_ITEMS) {
                val value = itemValue(body, item)
                if (value == null) {
                    // Not fatal: an undefined attr falls through to the parent theme.
                    problems += "$theme.$item: not defined in this theme"
                    continue
                }
                // Framework colours (@android:color/black) are deliberately neutral.
                if (!value.startsWith("@color/")) continue

                val token = value.removePrefix("@color/")
                if (!token.endsWith(family)) {
                    problems += "$theme.$item -> @color/$token (expected a '$family' token)"
                }
            }
        }

        if (problems.isNotEmpty()) {
            fail(
                "Settings palette tokens are not owned by their theme. Each app theme " +
                    "must define its own settings* palette; pointing one theme at " +
                    "another's tokens silently changes that screen's look and contrast " +
                    "(and breaks the settings card hierarchy).\n  " +
                    problems.joinToString("\n  ")
            )
        }
    }
}
