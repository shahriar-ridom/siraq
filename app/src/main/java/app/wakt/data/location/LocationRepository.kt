package app.wakt.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.model.GeoPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private const val RECENT_MS = 30 * 60 * 1000L

/**
 * Coarse device location, no Play Services. City-level precision is plenty: prayer times
 * shift by roughly a minute per ~15 km.
 */
@Singleton
class LocationRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
) {
    private val locationManager = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Whether the phone's location switch is on at all; without it no fix ever comes. */
    fun servicesEnabled(): Boolean = androidx.core.location.LocationManagerCompat.isLocationEnabled(locationManager)

    /** Fetches a fresh fix, saves it to preferences, and returns it. Null without permission or a fix. */
    suspend fun refreshFromDevice(): GeoPoint? {
        if (!hasPermission()) return null
        // A fix from the last 30 min is plenty for prayer times and returns instantly;
        // otherwise wait (≤15 s) for a fresh one.
        val location = lastKnown()?.takeIf { it.ageMillis() < RECENT_MS } ?: currentLocation() ?: lastKnown() ?: return null
        val point = GeoPoint(location.latitude, location.longitude)
        preferences.setLocation(point, cityName(point))
        return point
    }

    @Suppress("MissingPermission") // checked by hasPermission()
    private suspend fun currentLocation(): Location? {
        val provider = providers().firstOrNull { locationManager.isProviderEnabled(it) } ?: return null
        return withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    locationManager, provider, signal, ContextCompat.getMainExecutor(context),
                ) { cont.resume(it) }
            }
        }
    }

    @Suppress("MissingPermission")
    private fun lastKnown(): Location? =
        providers().mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

    private fun Location.ageMillis(): Long = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    private fun providers(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
    }

    @Suppress("DEPRECATION") // the sync API is fine on a background dispatcher
    private suspend fun cityName(point: GeoPoint): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            Geocoder(context, Locale.getDefault()).getFromLocation(point.latitude, point.longitude, 1)
                ?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        }.getOrNull()
    }
}
