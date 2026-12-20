package com.gbetton.ramonage.feature.route

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.car.app.CarContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Where the phone is, so the car, while a screen shows and once the administrator allows it. The position only goes to
 * [onMoved]; the map centered on it asks the back end for the pictures around it, which tell roughly where it is.
 */
class CarPosition(private val carContext: CarContext, private val onMoved: (Place) -> Unit) :
    DefaultLifecycleObserver {
    private val manager = carContext.getSystemService(LocationManager::class.java)
    private val listener = LocationListenerCompat(::tell)
    private var shown = false

    val allowed: Boolean
        get() = PERMISSIONS.any { ContextCompat.checkSelfPermission(carContext, it) == PERMISSION_GRANTED }

    override fun onStart(owner: LifecycleOwner) {
        shown = true
        follow()
    }

    override fun onStop(owner: LifecycleOwner) {
        shown = false
        manager.removeUpdates(listener)
    }

    /** Asks for the permission, on the phone; [onAllowed] is called once it is given, even for the area only. */
    fun ask(onAllowed: () -> Unit) = carContext.requestPermissions(PERMISSIONS) { granted, _ ->
        if (granted.isNotEmpty()) {
            // The answer comes from the phone, maybe once this screen is left: its next start then follows the car.
            if (shown) follow()
            onAllowed()
        }
    }

    private fun follow() {
        val fine = ContextCompat.checkSelfPermission(carContext, ACCESS_FINE_LOCATION) == PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(carContext, ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED
        if (!fine && !coarse) return
        val provider =
            listOfNotNull(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) LocationManager.FUSED_PROVIDER else null,
                LocationManager.GPS_PROVIDER.takeIf { fine },
                LocationManager.NETWORK_PROVIDER,
            ).firstOrNull { it in manager.allProviders } ?: return
        manager.getLastKnownLocation(provider)?.let(::tell)
        manager.requestLocationUpdates(provider, INTERVAL_MS, DISTANCE_M, listener, Looper.getMainLooper())
    }

    private fun tell(location: Location) = onMoved(Place(location.latitude, location.longitude))

    private companion object {
        val PERMISSIONS = listOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        const val INTERVAL_MS = 2_000L
        const val DISTANCE_M = 5f
    }
}
