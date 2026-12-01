package apex.browser.ui.ios.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import apex.browser.ui.ios.tokens.LocalApexColors
import coil.compose.AsyncImage

/**
 * The square brand mark of a search engine.
 *
 * Two layers, and the order matters:
 *
 *  1. the engine's initial in its brand colour, on the chip's tile — this is what shows
 *     on the very first frame and whenever the mark cannot be fetched (offline);
 *  2. the real square logo on top of it, loaded once and cached on disk by Coil.
 *
 * The engine icons used to be the wide wordmark PNGs bundled in `assets/` (google.png is
 * 576x190, yandex 600x349…) squeezed into a square slot, and later emoji (🦁 🦆 ⚡). Both
 * read as noise next to the engine's name; a real mark on a uniform tile reads at 16dp.
 */
@Composable
fun EngineMark(
    engine: SearchEngineItem,
    size: Dp,
    modifier: Modifier = Modifier,
    /** Tile behind the mark. Defaults to the neutral fill so every chip matches. */
    tileColor: Color? = null,
    /** Padding between the tile edge and the mark, as a fraction of [size]. */
    markInset: Float = 0.16f
) {
    val colors = LocalApexColors.current
    val brand = Color(engine.brandColorHex)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(tileColor ?: colors.ds_bg_fill),
        contentAlignment = Alignment.Center
    ) {
        // Fallback layer (also the offline state): the initial, brand-tinted.
        Text(
            text = engine.markLetter,
            color = brand,
            fontSize = (size.value * 0.5f).sp,
            fontWeight = FontWeight.Black
        )
        AsyncImage(
            model = engine.logoUrl,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(size * markInset)
        )
    }
}
