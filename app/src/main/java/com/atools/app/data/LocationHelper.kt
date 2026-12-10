package com.atools.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import java.util.Locale

/**
 * Location capture and reverse geocoding. Returns raw coordinates plus a
 * best-effort Chinese address; a failed reverse lookup simply yields null.
 */
object LocationHelper {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Best-effort current fix: last known first, then a short live wait. */
    suspend fun current(context: Context): Location? = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { try { manager.isProviderEnabled(it) } catch (_: Exception) { false } }
        if (providers.isEmpty()) return@withContext null

        var best: Location? = null
        for (provider in providers) {
            val last = try { manager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
            if (last != null && (best == null || last.time > best.time)) best = last
        }
        if (best != null && System.currentTimeMillis() - best.time < LIVE_MAX_AGE_MS) {
            return@withContext best
        }

        // Ask for a fresh fix, but do not block the UI longer than the timeout.
        suspendCancellableCoroutine { cont ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (cont.isActive) {
                        manager.removeUpdates(this)
                        cont.resume(location)
                    }
                }

                @Deprecated("Deprecated by the platform")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            var requested = false
            for (provider in providers) {
                try {
                    manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                    requested = true
                } catch (_: SecurityException) {
                }
            }
            if (!requested) {
                try { cont.resume(null) } catch (_: Exception) {}
                return@suspendCancellableCoroutine
            }
            val timeout = android.os.Handler(Looper.getMainLooper())
            val timeoutRunnable = Runnable {
                try { manager.removeUpdates(listener) } catch (_: Exception) {}
                if (cont.isActive) cont.resume(null)
            }
            timeout.postDelayed(timeoutRunnable, LIVE_WAIT_MS)
            cont.invokeOnCancellation {
                timeout.removeCallbacksAndMessages(null)
                try { manager.removeUpdates(listener) } catch (_: Exception) {}
            }
        }
    }

    /** Reverse geocodes to a short Chinese label, or null when unavailable. */
    suspend fun reverseName(context: Context, lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // The synchronous API is still available and adequate for a
                // one-off lookup on the IO dispatcher.
                val geocoder = Geocoder(context, Locale.CHINA)
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                if (addresses.isNullOrEmpty()) return@withContext null
                val a = addresses[0]
                val parts = listOfNotNull(
                    a.adminArea,
                    a.locality ?: a.subAdminArea,
                    a.thoroughfare ?: a.featureName,
                ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                parts.joinToString("").ifBlank { null }
            } else {
                @Suppress("DEPRECATION")
                val addresses = Geocoder(context, Locale.CHINESE).getFromLocation(lat, lon, 1)
                if (addresses.isNullOrEmpty()) return@withContext null
                val a = addresses[0]
                listOfNotNull(
                    a.adminArea,
                    a.locality ?: a.subAdminArea,
                    a.thoroughfare ?: a.featureName,
                ).joinToString("").ifBlank { null }
            }
        } catch (_: Exception) {
            null
        }
    }

    private const val LIVE_WAIT_MS = 4000L
    private const val LIVE_MAX_AGE_MS = 60_000L
}
