package com.together.newverse.ui.brand

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import com.together.newverse.data.brand.BundledBrands
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * The bundled brand's mark (`brands/<id>/logo.png`): a black-on-transparent template,
 * so tint it from the scheme. Follows the debug brand switcher.
 */
@Composable
fun bundledLogoPainter(): Painter {
    val pack by BundledBrands.current.collectAsState()
    return remember(pack.id) { pngPainter(pack.logoPng) }
}

/** The bundled brand's app icon in full colour (`brands/<id>/icon.png`). */
@Composable
fun bundledIconPainter(): Painter {
    val pack by BundledBrands.current.collectAsState()
    return remember(pack.id) { pngPainter(pack.iconPng) }
}

@OptIn(ExperimentalResourceApi::class)
private fun pngPainter(bytes: ByteArray): Painter = BitmapPainter(bytes.decodeToImageBitmap())
