package com.tripspend.app.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.WrongLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tripspend.app.R
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.ui.common.CategoryBadge
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.LoadingView
import com.tripspend.app.ui.common.MessageView
import com.tripspend.app.ui.common.UiState
import com.tripspend.app.ui.common.currentLocale
import com.tripspend.app.ui.common.labelRes
import com.tripspend.app.ui.expenses.list.PendingLabel
import com.tripspend.app.ui.expenses.list.filterDescription
import org.osmdroid.views.MapView

private const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"

/** Mapa de gastos (CU3). Usa osmdroid y, si falla o se elige, una vista simple sin teselas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onOpenExpense: (Long) -> Unit,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val baseCurrency by viewModel.baseCurrency.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Si osmdroid no se puede inicializar, se usa la vista simple automáticamente
    val mapView: MapView? = remember {
        runCatching {
            OsmConfig.init(context.applicationContext)
            OsmConfig.createMapView(context)
        }.getOrNull()
    }
    // Libera los recursos de osmdroid al salir de la pantalla
    DisposableEffect(mapView) { onDispose { mapView?.onDetach() } }
    var simpleView by rememberSaveable { mutableStateOf(false) }
    val useFallback = simpleView || mapView == null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.map_title)) },
                actions = {
                    if (mapView != null) {
                        IconButton(onClick = { simpleView = !simpleView }) {
                            Icon(
                                imageVector = if (simpleView) Icons.Filled.Map else Icons.Filled.GridOn,
                                contentDescription = stringResource(
                                    if (simpleView) R.string.map_tiles_view else R.string.map_simple_view,
                                ),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val current = state) {
            UiState.Loading -> LoadingView(modifier)
            UiState.Empty -> MessageView(
                icon = Icons.Filled.LocationOff,
                title = stringResource(R.string.map_empty_title),
                body = stringResource(R.string.map_empty_body),
                modifier = modifier,
            )
            is UiState.Error -> MessageView(
                icon = Icons.Filled.ErrorOutline,
                title = stringResource(current.messageRes),
                modifier = modifier,
            )
            is UiState.Success -> Box(modifier.fillMaxSize()) {
                val content = current.data
                if (mapView == null || simpleView) {
                    FallbackMap(
                        markers = content.markers,
                        onMarkerClick = viewModel::select,
                    )
                } else {
                    OsmMap(
                        mapView = mapView,
                        markers = content.markers,
                        markerIcons = rememberMarkerBitmaps(),
                        onMarkerClick = viewModel::select,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                MapInfoBanners(
                    content = content,
                    showFallbackNotice = useFallback,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    content.selected?.let { expense ->
                        SelectedExpenseCard(
                            expense = expense,
                            baseCurrency = baseCurrency,
                            onOpen = { onOpenExpense(expense.id) },
                            onClose = viewModel::clearSelection,
                        )
                    }
                    if (!useFallback) Attribution()
                }
            }
        }
    }
}

/** Avisos sobre el mapa: filtro activo, gastos sin ubicación y modo simple. */
@Composable
private fun MapInfoBanners(content: MapContent, showFallbackNotice: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Banner(
            icon = null,
            text = pluralStringResource(R.plurals.map_markers_shown, content.markers.size, content.markers.size),
        )
        if (content.filter.isActive) {
            Banner(
                icon = Icons.Filled.FilterList,
                text = stringResource(R.string.map_filter_active) + ": " + filterDescription(content.filter),
            )
        }
        if (content.withoutLocation > 0) {
            Banner(
                icon = Icons.Filled.WrongLocation,
                text = pluralStringResource(R.plurals.map_without_location, content.withoutLocation, content.withoutLocation),
            )
        }
        if (showFallbackNotice) {
            Banner(icon = Icons.Filled.GridOn, text = stringResource(R.string.map_fallback_notice))
        }
    }
}

@Composable
private fun Banner(icon: ImageVector?, text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = if (icon != null) 6.dp else 0.dp),
            )
        }
    }
}

/** Atribución obligatoria de OpenStreetMap, siempre visible sobre el mapa. */
@Composable
private fun Attribution() {
    val uriHandler = LocalUriHandler.current
    val description = stringResource(R.string.map_attribution_cd)
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = Modifier
            .clickable(role = Role.Button) { uriHandler.openUri(OSM_COPYRIGHT_URL) }
            .semantics { contentDescription = description },
    ) {
        Text(
            text = stringResource(R.string.map_attribution),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** Tarjeta del gasto tocado en el mapa; lleva al detalle. */
@Composable
private fun SelectedExpenseCard(
    expense: Expense,
    baseCurrency: String,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    val locale = currentLocale()
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(expense.category)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                ) {
                    Text(expense.concept, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(expense.category.labelRes) + " · " + Formatters.date(expense.date, locale),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Formatters.money(expense.amount, expense.currency, locale),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (expense.isConverted && expense.currency != baseCurrency) {
                    Text(
                        text = " ≈ " + Formatters.money(expense.amountInBase!!, expense.baseCurrency, locale),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else if (!expense.isConverted) {
                    PendingLabel(Modifier.padding(start = 8.dp))
                }
            }
            Button(onClick = onOpen) { Text(stringResource(R.string.map_open_detail)) }
        }
    }
}
