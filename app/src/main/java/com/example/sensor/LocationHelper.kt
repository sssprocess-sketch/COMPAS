package com.example.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val addressName: String,
    val isMocked: Boolean = false
)

class LocationHelper(private val context: Context) {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    private val _locationState = MutableStateFlow(
        LocationData(
            latitude = 37.7749,
            longitude = -122.4194,
            accuracy = 10f,
            addressName = "Presidio, San Francisco",
            isMocked = true
        )
    )
    val locationState: StateFlow<LocationData> = _locationState

    private var locationCallback: LocationCallback? = null
    private var isSimulated = false

    // Presets matching worldwide exploration
    val presets = listOf(
        LocationData(37.7749, -122.4194, 5f, "Presidio, San Francisco", true),
        LocationData(48.8584, 2.2945, 8f, "Eiffel Tower, Paris", true),
        LocationData(35.3606, 138.7274, 12f, "Mount Fuji, Japan", true),
        LocationData(-33.8568, 151.2153, 4f, "Sydney Opera House, Australia", true),
        LocationData(36.0544, -112.1401, 15f, "Grand Canyon, Arizona", true)
    )

    fun setSimulationMode(enabled: Boolean) {
        isSimulated = enabled
        if (enabled) {
            stopLocationUpdates()
            // Default to San Francisco
            updateToPreset(0)
        } else {
            startLocationUpdates()
        }
    }

    fun updateToPreset(index: Int) {
        if (index in presets.indices) {
            _locationState.value = presets[index]
        }
    }

    fun updateCustomLocation(lat: Double, lng: Double, name: String) {
        _locationState.value = LocationData(
            latitude = lat,
            longitude = lng,
            accuracy = 1f,
            addressName = name,
            isMocked = true
        )
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        if (isSimulated) return

        // Fetch last known location first
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                location?.let { updateLocationState(it) }
            }

            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
                .setMinUpdateIntervalMillis(2000L)
                .build()

            locationCallback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    for (loc in result.locations) {
                        updateLocationState(loc)
                    }
                }
            }

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: Exception) {
            // Permission not granted or exception
            e.printStackTrace()
        }
    }

    fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
        locationCallback = null
    }

    private fun updateLocationState(location: Location) {
        val lat = location.latitude
        val lng = location.longitude
        val acc = location.accuracy

        // Resolve address in background or helper
        val address = getAddressFromCoord(lat, lng)

        _locationState.value = LocationData(
            latitude = lat,
            longitude = lng,
            accuracy = acc,
            addressName = address,
            isMocked = false
        )
    }

    private fun getAddressFromCoord(lat: Double, lng: Double): String {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                val locName = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: ""
                val country = addr.countryName ?: ""
                if (locName.isNotEmpty() && country.isNotEmpty()) {
                    "$locName, $country"
                } else if (locName.isNotEmpty()) {
                    locName
                } else {
                    "Latitude: %.4f, Longitude: %.4f".format(lat, lng)
                }
            } else {
                "Latitude: %.4f, Longitude: %.4f".format(lat, lng)
            }
        } catch (e: Exception) {
            "Latitude: %.4f, Longitude: %.4f".format(lat, lng)
        }
    }
}
