package apex.browser.ui.ios.tokens

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object ApexTokens {

    data class Colors(
        val ds_bg_app: Color,
        val ds_bg_surface: Color,
        val ds_bg_fill: Color,
        val ds_bg_field: Color,
        val ds_text_primary: Color,
        val ds_text_secondary: Color,
        val ds_separator: Color,
        val ds_fill_control: Color,
        val ds_tint: Color,
        val ds_green: Color,
        val ds_orange: Color,
        val ds_pink: Color,
        val ds_purple: Color,
        val ds_red: Color,
    )

    val lightColors = Colors(
        ds_bg_app = Color(0xFFF5F4F0), // Ink paper — warm cream ground
        ds_bg_surface = Color(0xFFFFFFFF),
        ds_bg_fill = Color(0xFFEBEBF0),
        ds_bg_field = Color(0xFFE8E8ED),
        ds_text_primary = Color(0xFF000000),
        ds_text_secondary = Color(0xFF86868B),
        ds_separator = Color(0x243C3C43), // 14% subtle hairline
        ds_fill_control = Color(0x18767680), // 9%
        ds_tint = Color(0xFF007AFF),
        ds_green = Color(0xFF34C759),
        ds_orange = Color(0xFFFF9500),
        ds_pink = Color(0xFFFF2D55),
        ds_purple = Color(0xFFAF52DE),
        ds_red = Color(0xFFFF3B30),
    )

    val darkColors = Colors(
        ds_bg_app = Color(0xFF0B0B0D), // Midnight paper — near-black ground
        ds_bg_surface = Color(0xFF1C1C1E),
        ds_bg_fill = Color(0xFF28282B),
        ds_bg_field = Color(0xFF28282B),
        ds_text_primary = Color(0xFFFFFFFF),
        ds_text_secondary = Color(0xFF8E8E93),
        ds_separator = Color(0x2B545458), // 17% subtle hairline (was harsh 65%)
        ds_fill_control = Color(0x26767680), // 15%
        ds_tint = Color(0xFF0A84FF),
        ds_green = Color(0xFF30D158),
        ds_orange = Color(0xFFFF9F0A),
        ds_pink = Color(0xFFFF375F),
        ds_purple = Color(0xFFBF5AF2),
        ds_red = Color(0xFFFF453A),
    )

    object Spacing {
        val s2: Dp = 2.dp
        val s4: Dp = 4.dp
        val s8: Dp = 8.dp
        val s12: Dp = 12.dp
        val s16: Dp = 16.dp
        val s20: Dp = 20.dp
        val s24: Dp = 24.dp
        val s32: Dp = 32.dp
        val screenSide: Dp = 20.dp
        val sectionGap: Dp = 32.dp
    }

    object Radius {
        val r8: Dp = 8.dp
        val r10: Dp = 10.dp
        val r14: Dp = 14.dp
        val r16: Dp = 16.dp
        val r18: Dp = 18.dp
        val r22: Dp = 22.dp
        val r30: Dp = 30.dp
        val sheet: Dp = 32.dp
        val pill: Dp = 9999.dp
    }

    object Motion {
        const val pressMs: Int = 90
        const val fastMs: Int = 140
        const val baseMs: Int = 220
        const val enterMs: Int = 320
        const val exitMs: Int = 220

        val enterEasing: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        val exitEasing: Easing = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
        val moveEasing: Easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

        val smallSettle = spring<Float>(dampingRatio = 0.75f, stiffness = 500f)

        fun isAnimationDisabled(context: Context): Boolean {
            return try {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            } catch (e: Exception) {
                false
            }
        }
    }

    object Typography {
        val font = FontFamily.SansSerif

        val largeTitle = TextStyle(
            fontFamily = font,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.022).sp
        )

        val title2 = TextStyle(
            fontFamily = font,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.015).sp
        )

        val headline = TextStyle(
            fontFamily = font,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.011).sp
        )

        val body = TextStyle(
            fontFamily = font,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.011).sp
        )

        val callout = TextStyle(
            fontFamily = font,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.01).sp
        )

        val subhead = TextStyle(
            fontFamily = font,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.008).sp
        )

        val footnote = TextStyle(
            fontFamily = font,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.005).sp,
            fontFeatureSettings = "tnum"
        )

        val caption = TextStyle(
            fontFamily = font,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.03.sp,
            fontFeatureSettings = "tnum"
        )
    }
}

val LocalApexColors = staticCompositionLocalOf { ApexTokens.lightColors }

val LocalApexDark = staticCompositionLocalOf { false }

@Composable
@ReadOnlyComposable
fun apexColors(): ApexTokens.Colors = LocalApexColors.current
