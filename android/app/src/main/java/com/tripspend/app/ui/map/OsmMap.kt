package com.tripspend.app.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.Expense
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/** Configuración de osmdroid: agente de usuario propio y caché de teselas en la caché de la app. */
object OsmConfig {
    fun init(context: Context) {
        val config = Configuration.getInstance()
        config.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        // La política de uso de las teselas de OSM exige identificar la app
        config.userAgentValue = context.packageName
        val base = File(context.cacheDir, "osmdroid")
        config.osmdroidBasePath = base
        config.osmdroidTileCache = File(base, "tiles")
    }

    fun createMapView(context: Context): MapView = MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
        minZoomLevel = 3.0
        maxZoomLevel = 19.0
        controller.setZoom(3.0)
    }
}

/** Mapa de OpenStreetMap (osmdroid) integrado en Compose con un marcador por gasto. */
@Composable
fun OsmMap(
    mapView: MapView,
    markers: List<Expense>,
    markerIcons: Map<Category, Bitmap>,
    onMarkerClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnClick = rememberUpdatedState(onMarkerClick)
    val lifecycleOwner = LocalLifecycleOwner.current

    // osmdroid necesita conocer el ciclo de vida para pausar la descarga de teselas
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            view.overlays.removeAll { it is Marker }
            markers.forEach { expense ->
                val coordinates = expense.coordinates ?: return@forEach
                val marker = Marker(view).apply {
                    position = GeoPoint(coordinates.latitude, coordinates.longitude)
                    icon = BitmapDrawable(view.resources, markerIcons.getValue(expense.category))
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = expense.concept
                    // Sin burbuja propia: se muestra la tarjeta de Compose
                    setInfoWindow(null)
                    setOnMarkerClickListener { _, _ ->
                        currentOnClick.value(expense.id)
                        true
                    }
                }
                view.overlays.add(marker)
            }
            view.invalidate()
        },
    )

    // Encuadra los marcadores cuando cambia el conjunto (p. ej. al cambiar el filtro)
    val markerKey = markers.map { it.id }
    LaunchedEffect(markerKey) {
        val points = markers.mapNotNull { e -> e.coordinates?.let { GeoPoint(it.latitude, it.longitude) } }
        if (points.isEmpty()) return@LaunchedEffect
        val fit = {
            if (points.size == 1) {
                mapView.controller.setZoom(15.0)
                mapView.controller.setCenter(points.first())
            } else {
                mapView.zoomToBoundingBox(BoundingBox.fromGeoPointsSafe(points), false, MAP_PADDING_PX)
                if (mapView.zoomLevelDouble > MAX_AUTO_ZOOM) mapView.controller.setZoom(MAX_AUTO_ZOOM)
            }
        }
        if (mapView.isLayoutOccurred) fit() else mapView.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
    }
}

private const val MAP_PADDING_PX = 120
private const val MAX_AUTO_ZOOM = 16.0
