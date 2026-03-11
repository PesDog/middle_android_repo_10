package ru.yandex.buggyweatherapp.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import ru.yandex.buggyweatherapp.model.Location
import ru.yandex.buggyweatherapp.utils.LocationTracker
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class LocationRepository(
    
    private val context: Context
) {
    
    private val fusedLocationClient: FusedLocationProviderClient = 
        LocationServices.getFusedLocationProviderClient(context)
    
    
    private var currentLocation: Location? = null

    // Использую AtomicBoolean для потокобезопасности
    private val isTracking = AtomicBoolean(false)

    // Храним ссылку на callback для возможности отмены
    private var activeLocationCallback: LocationCallback? = null
    
    
    fun getCurrentLocation(callback: (Location?) -> Unit) {
        try {

            // Проверяем разрешения перед запросом местоположения
            if (!hasLocationPermission()) {
                callback(null)
                return
            }

            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        val userLocation = Location(
                            latitude = location.latitude,
                            longitude = location.longitude
                        )
                        currentLocation = userLocation
                        callback(userLocation)
                    } else {
                        
                        requestLocationUpdates(callback)
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("LocationRepository", "Error getting location", e)
                    callback(null)
                }
        } catch (e: SecurityException) {
            Log.e("LocationRepository", "Location permission not granted", e)
            callback(null)
        }
    }

    private fun hasLocationPermission(): Boolean {
        return try {
            val fineLocationPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            val coarseLocationPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            fineLocationPermission || coarseLocationPermission
        } catch (e: Exception) {
            false
        }
    }
    
    
    private fun requestLocationUpdates(callback: (Location?) -> Unit) {
        try {
            // Останавливаем предыдущие обновления, если они есть
            stopLocationUpdates()

            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000)
                .setWaitForAccurateLocation(false)
                .setMinUpdateIntervalMillis(5000)
                .build()
            
            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(locationResult: LocationResult) {
                    locationResult.lastLocation?.let { location ->
                        val userLocation = Location(
                            latitude = location.latitude,
                            longitude = location.longitude
                        )
                        currentLocation = userLocation
                        callback(userLocation)

                        // Останавливаем обновления после получения первого местоположения, чтобы не тратить батарею
                        stopLocationUpdates()
                    }
                }
            }

            // Сохраняем ссылку на callback для возможности отмены
            activeLocationCallback = locationCallback
            
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            isTracking.set(true)
            // Добавил таймаут: если за 30с не получили местоположение, то останавливаем
            android.os.Handler(Looper.getMainLooper()).postDelayed({
                if (isTracking.get()) {
                    Log.w("LocationRepository", "Location request timeout")
                    stopLocationUpdates()
                    callback(null)
                }
            }, 30000)

        } catch (e: SecurityException) {
            Log.e("LocationRepository", "Location permission not granted", e)
            callback(null)
        } catch (e: Exception) {
            Log.e("LocationRepository", "Error requesting location updates", e)
            callback(null)
        }
    }
    
    
    fun getCityNameFromLocation(location: Location): String? {
        try {
            
            val geocoder = Geocoder(context, Locale.getDefault())

            return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                // Новый API для Android 13+
                geocoder.getFromLocation(location.latitude, location.longitude, 1) { addresses ->
                    if (!addresses.isNullOrEmpty()) {
                        extractCityNameFromAddress(addresses[0])
                    } else {
                        null
                    }
                }
                // Возвращаем null, результат придет в callback
                null
            } else {
                // Старый API для Android 12-
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)

                if (!addresses.isNullOrEmpty()) {
                    extractCityNameFromAddress(addresses[0])
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.e("LocationRepository", "Error getting city name", e)
            return null
        }
    }

    private fun extractCityNameFromAddress(address: android.location.Address): String? {
        return when {
            address.locality != null -> address.locality
            address.subAdminArea != null -> address.subAdminArea
            address.adminArea != null -> address.adminArea
            else -> null
        }
    }

    fun startLocationTracking() {
        LocationTracker.getInstance(context).startTracking()
    }

    // Останавливаем обновления местоположения
    fun stopLocationUpdates() {
        if (isTracking.getAndSet(false)) {
            activeLocationCallback?.let { callback ->
                try {
                    fusedLocationClient.removeLocationUpdates(callback)
                } catch (e: Exception) {
                    Log.e("LocationRepository", "Error removing location updates", e)
                }
            }
            activeLocationCallback = null
        }
    }
    
}