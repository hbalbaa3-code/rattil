package dev.rattil.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.random.Random

private const val TILE = 160

/** A tile of faint paper grain: sparse light and dark specks, a few percent opaque. */
@Composable
fun rememberGrain(): ImageBitmap = remember {
    val random = Random(7)
    val pixels = IntArray(TILE * TILE) {
        when (random.nextInt(6)) {
            0 -> (random.nextInt(8, 20) shl 24) // dark speck
            1 -> (random.nextInt(8, 18) shl 24) or 0xFFFFFF // light speck
            else -> 0
        }
    }
    Bitmap.createBitmap(pixels, TILE, TILE, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Tiles [grain] behind the content, when there is one. */
fun Modifier.paperGrain(grain: ImageBitmap?): Modifier =
    if (grain == null) this else drawBehind {
        drawRect(ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)))
    }
