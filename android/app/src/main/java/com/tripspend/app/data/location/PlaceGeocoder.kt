package com.tripspend.app.data.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.tripspend.app.core.IoDispatcher
import com.tripspend.app.domain.model.Coordinates
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.resume

/** Traduce un lugar escrito a mano a coordenadas. Devuelve null si no se puede localizar. */
interface PlaceGeocoder {
    suspend fun geocode(place: String): Coordinates?
}

class AndroidPlaceGeocoder @Inject constructor(
    @ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : PlaceGeocoder {

    override suspend fun geocode(place: String): Coordinates? {
        if (place.isBlank() || !Geocoder.isPresent()) return null
        val geocoder = Geocoder(context)
        val address = withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                geocodeAsync(geocoder, place)
            } else {
                geocodeBlocking(geocoder, place)
            }
        }
        return address?.let { Coordinates(it.latitude, it.longitude) }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun geocodeAsync(geocoder: Geocoder, place: String): Address? =
        suspendCancellableCoroutine { continuation ->
            geocoder.getFromLocationName(place, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    if (continuation.isActive) continuation.resume(null)
                }
            })
        }

    /** API anterior a 33: la llamada es bloqueante, por eso va en el dispatcher de E/S. */
    @Suppress("DEPRECATION")
    private suspend fun geocodeBlocking(geocoder: Geocoder, place: String): Address? =
        withContext(io) {
            try {
                geocoder.getFromLocationName(place, 1)?.firstOrNull()
            } catch (e: IOException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }
        }

    private companion object {
        const val GEOCODER_TIMEOUT_MS = 10_000L
    }
}
