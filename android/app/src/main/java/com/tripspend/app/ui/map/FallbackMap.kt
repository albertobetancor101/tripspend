package com.tripspend.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tripspend.app.R
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.ui.common.CategoryBadge
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.currentLocale
import com.tripspend.app.ui.common.labelRes
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.tan

/**
 * Alternativa sin teselas: sitúa los marcadores según su posición (proyección de Mercator)
 * sobre una cuadrícula. Cada marcador es un elemento accesible de Compose.
 */
@Composable
fun FallbackMap(
    markers: List<Expense>,
    onMarkerClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val points = markers.mapNotNull { e -> e.coordinates?.let { e to (it.longitude to mercatorY(it.latitude)) } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 48.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height))
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y))
                y += step
            }
        }
        if (points.isEmpty()) return@BoxWithConstraints

        val density = LocalDensity.current
        val markerSize = 40.dp
        val margin = with(density) { 56.dp.toPx() }
        val widthPx = with(density) { maxWidth.toPx() } - 2 * margin
        val heightPx = with(density) { maxHeight.toPx() } - 2 * margin
        val minX = points.minOf { it.second.first }
        val maxX = points.maxOf { it.second.first }
        val minY = points.minOf { it.second.second }
        val maxY = points.maxOf { it.second.second }
        // Misma escala en ambos ejes para no deformar las distancias
        val spanX = (maxX - minX).takeIf { it > 0 } ?: 1e-3
        val spanY = (maxY - minY).takeIf { it > 0 } ?: 1e-3
        val scale = minOf(widthPx / spanX, heightPx / spanY)
        val offsetX = margin + (widthPx - spanX * scale) / 2
        val offsetY = margin + (heightPx - spanY * scale) / 2
        val halfMarker = with(density) { (markerSize / 2).toPx() }

        points.forEach { (expense, xy) ->
            val px = offsetX + (xy.first - minX) * scale - halfMarker
            // En pantalla la Y crece hacia abajo
            val py = offsetY + (maxY - xy.second) * scale - halfMarker
            val description = stringResource(
                R.string.map_marker_cd,
                stringResource(expense.category.labelRes),
                expense.concept,
                Formatters.money(expense.amount, expense.currency, locale),
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(px.toInt(), py.toInt()) }
                    .clip(CircleShape)
                    .clickable { onMarkerClick(expense.id) }
                    .semantics { contentDescription = description }
                    .padding(2.dp),
            ) {
                CategoryBadge(expense.category, size = markerSize - 4.dp, contentDescription = null)
            }
        }
    }
}

private fun mercatorY(latitude: Double): Double {
    val rad = latitude * PI / 180
    return ln(tan(PI / 4 + rad / 2)) * 180 / PI
}
