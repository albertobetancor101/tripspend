package com.tripspend.app.ui.map

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.tripspend.app.domain.model.Category
import com.tripspend.app.ui.common.color
import com.tripspend.app.ui.common.icon

/**
 * Genera el icono de marcador de cada categoría para osmdroid: círculo con el color
 * de la categoría y su icono en blanco (así no se distingue solo por el color).
 */
@Composable
fun rememberMarkerBitmaps(): Map<Category, Bitmap> {
    val density = LocalDensity.current
    val painters = Category.entries.associateWith { rememberVectorPainter(it.icon) }
    return remember(density, painters) {
        painters.mapValues { (category, painter) -> drawMarker(category, painter, density) }
    }
}

private fun drawMarker(category: Category, painter: Painter, density: Density): Bitmap {
    val sizePx = with(density) { 36.dp.toPx() }
    val border = with(density) { 2.dp.toPx() }
    val image = ImageBitmap(sizePx.toInt(), sizePx.toInt())
    val size = Size(sizePx, sizePx)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), size) {
        val center = Offset(sizePx / 2, sizePx / 2)
        drawCircle(Color.White, radius = sizePx / 2, center = center)
        drawCircle(category.color, radius = sizePx / 2 - border, center = center)
        val iconSize = sizePx * 0.58f
        val inset = (sizePx - iconSize) / 2
        translate(left = inset, top = inset) {
            with(painter) { draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(Color.White)) }
        }
    }
    return image.asAndroidBitmap()
}
