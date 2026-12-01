package apex.browser.ui.comet.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexzhirkevich.cupertino.adaptive.AdaptiveTheme
import io.github.alexzhirkevich.cupertino.adaptive.ExperimentalAdaptiveApi

/**
 * Comet Design System Colors:
 * - Rich dark navy to deep purple background signature
 * - Soft contrast typography (85% alpha white) to minimize visual strain
 * - Translucent surfaces with crisp 1dp hairlines (0.05f to 0.08f white)
 * - Zero heavy drop shadows; depth is achieved purely through layered alpha contrast
 */
@Immutable
data class CometColorPalette(
    val backgroundTop: Color = Color(0xFF090A14),
    val backgroundBottom: Color = Color(0xFF130F26),
    val backgroundGradient: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xFF090A14), Color(0xFF130F26))
    ),
    val surfaceGlass: Color = Color(0x1AFFFFFF),
    val surfaceCard: Color = Color(0x14FFFFFF),
    val surfaceCardActive: Color = Color(0x24FFFFFF),
    val surfaceDockOverlay: Color = Color(0x66000000), // Color.Black.copy(alpha = 0.4f)
    val borderHairline: Color = Color(0x0DFFFFFF),   // 1dp crisp border at 5% alpha
    val borderFocus: Color = Color(0x4D00E5FF),      // Subtle ocean glow
    val textPrimary: Color = Color(0xD9FFFFFF),       // White at 85% opacity (soft contrast)
    val textSecondary: Color = Color(0x8CFFFFFF),     // White at 55% opacity
    val textTertiary: Color = Color(0x59FFFFFF),      // White at 35% opacity
    val accentCyan: Color = Color(0xFF00E5FF),        // Comet Ocean Cyan
    val accentMint: Color = Color(0xFF99FFCC),        // Editorial Mint
    val accentPurple: Color = Color(0xFF7928CA),      // Deep Vivid Purple
    val accentPink: Color = Color(0xFFFF0080),        // Neon Sunset Pink
    val statusShieldOn: Color = Color(0xFF00E5FF),
    val statusShieldOff: Color = Color(0x59FFFFFF)
)

/**
 * Strict 8dp layout grid discipline hierarchy.
 * All cell paddings, margins, and section gaps strictly adhere to 8dp multiples.
 */
@Immutable
data class CometGridMetrics(
    val unit: Dp = 8.dp,
    val cellPadding: Dp = 8.dp,
    val itemGap: Dp = 8.dp,
    val layoutMargin: Dp = 16.dp,
    val sectionSpacing: Dp = 24.dp,
    val dockBottomPadding: Dp = 16.dp,
    // Uniform corner clipping
    val cardCornerRadius: Dp = 14.dp, // 12dp - 16dp item blocks
    val dockCornerRadius: Dp = 24.dp, // Large floating panels / docked address bar
    val pillCornerRadius: Dp = 24.dp,
    val buttonCornerRadius: Dp = 12.dp
)

@Immutable
data class CometTypographyHierarchy(
    val displayLarge: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
        color = Color(0xD9FFFFFF)
    ),
    val titleMedium: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
        color = Color(0xD9FFFFFF)
    ),
    val bodyMedium: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        color = Color(0xD9FFFFFF)
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        color = Color(0x8CFFFFFF)
    ),
    val labelSmall: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
        color = Color(0x8CFFFFFF)
    ),
    val urlField: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp,
        color = Color(0xD9FFFFFF)
    )
)

val LocalCometColors = staticCompositionLocalOf { CometColorPalette() }
val LocalCometMetrics = staticCompositionLocalOf { CometGridMetrics() }
val LocalCometTypography = staticCompositionLocalOf { CometTypographyHierarchy() }

object CometTheme {
    val colors: CometColorPalette
        @Composable get() = LocalCometColors.current

    val metrics: CometGridMetrics
        @Composable get() = LocalCometMetrics.current

    val typography: CometTypographyHierarchy
        @Composable get() = LocalCometTypography.current
}

/**
 * Root Comet design wrapper integrating Compose Cupertino's AdaptiveTheme
 * for iOS-grade spring mechanics, native controls, and adaptive scaling.
 */
@OptIn(ExperimentalAdaptiveApi::class)
@Composable
fun CometAdaptiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = CometColorPalette()
    val metrics = CometGridMetrics()
    val typography = CometTypographyHierarchy()

    CompositionLocalProvider(
        LocalCometColors provides palette,
        LocalCometMetrics provides metrics,
        LocalCometTypography provides typography
    ) {
        // Compose Cupertino AdaptiveTheme handles native platform springs & typography
        AdaptiveTheme(
            content = content
        )
    }
}
