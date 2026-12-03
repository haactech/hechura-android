package org.hechura.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.hechura.app.domain.LOCATION_FIX_TIMEOUT_MS
import org.hechura.app.domain.firstOrTimeout
import org.hechura.app.domain.placeLabel
import org.hechura.app.model.DeviceLocation

/**
 * One when-in-use fix for the session. The first chat turn is not held for
 * the place name: that is filled in after the coordinates are already stored.
 */
class LocationService(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    var fix: DeviceLocation? = null
        private set

    fun canAsk(): Boolean = !isAuthorized() && !prefs.getBoolean(KEY_ASKED, false)

    fun isAuthorized(): Boolean =
        ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    /** The system alert has been shown once. Skipping our own screen does not count. */
    fun markAsked() {
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
    }

    suspend fun requestFix(timeoutMs: Long = LOCATION_FIX_TIMEOUT_MS): DeviceLocation? {
        fix?.let { return it }
        if (!isAuthorized()) return null
        val location = runCatching { firstOrTimeout(timeoutMs) { awaitLocation() } }.getOrNull() ?: return null
        val quick = DeviceLocation(lat = location.latitude, lng = location.longitude)
        fix = quick
        return quick
    }

    /** Reverse-geocodes a fix that was already returned. Later turns pick up the label. */
    suspend fun fillLabel(origin: DeviceLocation): DeviceLocation? {
        val label = firstOrTimeout(4_000L) { lookupLabel(origin.lat, origin.lng) } ?: return fix
        val updated = origin.copy(label = label)
        if (fix?.lat == origin.lat && fix?.lng == origin.lng) {
            fix = updated
        }
        return fix
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLocation(): Location = suspendCancellableCoroutine { cont ->
        val provider = when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> {
                cont.resumeWith(Result.failure(IllegalStateException("location disabled")))
                return@suspendCancellableCoroutine
            }
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                manager.removeUpdates(this)
                if (cont.isActive) cont.resume(location)
            }
        }
        cont.invokeOnCancellation { manager.removeUpdates(listener) }
        runCatching {
            manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
        }.onFailure { error ->
            if (cont.isActive) cont.resumeWith(Result.failure(error))
        }
    }

    private suspend fun lookupLabel(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val address = runCatching { addressFor(lat, lng) }.getOrNull() ?: return null
        return placeLabel(address.subLocality, address.locality)
    }

    private suspend fun addressFor(lat: Double, lng: Double): Address? {
        val geocoder = Geocoder(appContext, Locale("es", "MX"))
        return if (Build.VERSION.SDK_INT >= 33) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(lat, lng, 1) { addresses ->
                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            }
        }
    }

    companion object {
        private const val FILE = "org.hechura.app.location"
        private const val KEY_ASKED = "locationPermissionAsked"
    }
}
