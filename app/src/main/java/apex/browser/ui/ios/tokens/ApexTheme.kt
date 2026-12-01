package apex.browser.ui.ios.tokens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.slapps.cupertino.adaptive.AdaptiveTheme
import com.slapps.cupertino.adaptive.CupertinoThemeSpec
import com.slapps.cupertino.adaptive.MaterialThemeSpec
import com.slapps.cupertino.adaptive.Theme
import com.slapps.cupertino.theme.CupertinoColors
import com.slapps.cupertino.theme.CupertinoTheme
import com.slapps.cupertino.theme.darkColorScheme
import com.slapps.cupertino.theme.lightColorScheme

@Composable
fun ApexTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val tokens = if (darkTheme) ApexTokens.darkColors else ApexTokens.lightColors
    val cupertinoColors = if (darkTheme) {
        darkColorScheme(
            accent = tokens.ds_tint,
            systemBackground = tokens.ds_bg_app,
            secondarySystemBackground = tokens.ds_bg_surface,
            tertiarySystemBackground = tokens.ds_bg_fill,
            label = tokens.ds_text_primary,
            secondaryLabel = tokens.ds_text_secondary,
            separator = tokens.ds_separator
        )
    } else {
        lightColorScheme(
            accent = tokens.ds_tint,
            systemBackground = tokens.ds_bg_app,
            secondarySystemBackground = tokens.ds_bg_surface,
            tertiarySystemBackground = tokens.ds_bg_fill,
            label = tokens.ds_text_primary,
            secondaryLabel = tokens.ds_text_secondary,
            separator = tokens.ds_separator
        )
    }

    CompositionLocalProvider(
        LocalApexColors provides tokens,
        LocalApexDark provides darkTheme
    ) {
        AdaptiveTheme(
            target = Theme.Cupertino,
            cupertino = CupertinoThemeSpec(
                colorScheme = cupertinoColors
            ),
            material = MaterialThemeSpec()
        ) {
            content()
        }
    }
}
