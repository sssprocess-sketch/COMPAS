package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.GeminiClient
import com.example.data.LocationDatabase
import com.example.data.LocationRepository
import com.example.data.SavedLocation
import com.example.location.LocationTracker
import com.example.sensor.CompassSensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.*

class CompassViewModel(application: Application) : AndroidViewModel(application) {

    private val database = LocationDatabase.getDatabase(application)
    private val repository = LocationRepository(database.locationDao())

    private val sensorManager = CompassSensorManager(application)
    private val locationTracker = LocationTracker(application)

    // UI Tab state
    private val _activeTab = MutableStateFlow("compass") // "compass", "map", "history"
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    // Mode choice: Hardware sensors vs Manual Dial Simulator (ideal for AI preview environment)
    private val _isSimulatorMode = MutableStateFlow(true) // Start with simulator enabled so preview shows action immediately
    val isSimulatorMode: StateFlow<Boolean> = _isSimulatorMode.asStateFlow()

    // Manual slider azimuth (degrees, 0-360)
    private val _simulatedAzimuth = MutableStateFlow(42f)
    val simulatedAzimuth: StateFlow<Float> = _simulatedAzimuth.asStateFlow()

    // Magnetic Heading Offset for calibration
    private val _headingOffset = MutableStateFlow(0f)
    val headingOffset: StateFlow<Float> = _headingOffset.asStateFlow()

    // Real sensor azimuth (0-360)
    val realAzimuth: StateFlow<Float> = sensorManager.azimuth
    val accuracy: StateFlow<String> = sensorManager.accuracy
    val sensorStatus: StateFlow<String> = sensorManager.sensorStatus

    // Consolidated current heading degree based on chosen mode
    val currentHeading: StateFlow<Float> = combine(
        _isSimulatorMode,
        _simulatedAzimuth,
        realAzimuth,
        _headingOffset
    ) { simulator, simValue, realValue, offset ->
        val raw = if (simulator) simValue else realValue
        (raw + offset + 360f) % 360f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 42f)

    // Current targeted locked destination for navigation help
    private val _lockedLocation = MutableStateFlow<SavedLocation?>(null)
    val lockedLocation: StateFlow<SavedLocation?> = _lockedLocation.asStateFlow()

    // GPS tracking vs Hand-chosen coordinates
    private val _localLatitude = MutableStateFlow(37.7749) // Default: Presidio coordinates
    val localLatitude: StateFlow<Double> = _localLatitude.asStateFlow()

    private val _localLongitude = MutableStateFlow(-122.4194)
    val localLongitude: StateFlow<Double> = _localLongitude.asStateFlow()

    val locationName: StateFlow<String> = locationTracker.localityText

    // Is the live GPS tracking running
    val isGpsActive: StateFlow<Boolean> = locationTracker.isTracking

    // Room DB Flow of saved locations
    val savedLocationsList: StateFlow<List<SavedLocation>> = repository.allLocations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Gemini API State
    private val _geminiTrivia = MutableStateFlow("Click 'Consult Nature Guide' to fetch geological details of this coordinate point.")
    val geminiTrivia: StateFlow<String> = _geminiTrivia.asStateFlow()

    private val _geminiLoading = MutableStateFlow(false)
    val geminiLoading: StateFlow<Boolean> = _geminiLoading.asStateFlow()

    private val _selectedCelestial = MutableStateFlow("North Star (Polaris)")
    val selectedCelestial: StateFlow<String> = _selectedCelestial.asStateFlow()

    private val _celestialGuide = MutableStateFlow("Select a celestial helper and click 'Read Star Map' to get survival visual alignment steps.")
    val celestialGuide: StateFlow<String> = _celestialGuide.asStateFlow()

    private val _celestialLoading = MutableStateFlow(false)
    val celestialLoading: StateFlow<Boolean> = _celestialLoading.asStateFlow()

    // Real-time orienteering tips state
    private val _survivalTip = MutableStateFlow("")
    val survivalTip: StateFlow<String> = _survivalTip.asStateFlow()

    private val _survivalTipLoading = MutableStateFlow(false)
    val survivalTipLoading: StateFlow<Boolean> = _survivalTipLoading.asStateFlow()

    // Calibration State (guided figure-eight process)
    private val _isCalibrating = MutableStateFlow(false)
    val isCalibrating: StateFlow<Boolean> = _isCalibrating.asStateFlow()

    private val _calibrationProgress = MutableStateFlow(0f)
    val calibrationProgress: StateFlow<Float> = _calibrationProgress.asStateFlow()

    private val _calibrationStep = MutableStateFlow(1) // 1: Flat check, 2: 3D rotation, 3: Success
    val calibrationStep: StateFlow<Int> = _calibrationStep.asStateFlow()

    init {
        // Automatically listen to GPS location updates if they occur
        viewModelScope.launch {
            locationTracker.currentLocation.collect { loc ->
                if (loc != null) {
                    _localLatitude.value = loc.latitude
                    _localLongitude.value = loc.longitude
                }
            }
        }
        
        // Listen to active compass heading to trigger subtle navigation updates periodically
        viewModelScope.launch {
            currentHeading.collect { heading ->
                // Basic direction calculation
                updateSurvivalTipShort(heading)
            }
        }
    }

    fun setTab(tab: String) {
        _activeTab.value = tab
    }

    fun setSimulatorMode(enabled: Boolean) {
        _isSimulatorMode.value = enabled
        if (enabled) {
            sensorManager.stop()
        } else {
            sensorManager.start()
            locationTracker.startTracking()
        }
    }

    fun updateSimulatedAzimuth(deg: Float) {
        _simulatedAzimuth.value = (deg + 360f) % 360f
    }

    // Manual custom coordinate adjustments
    fun setCoordinates(lat: Double, lon: Double, name: String = "Selected Spot") {
        _localLatitude.value = lat
        _localLongitude.value = lon
        _geminiTrivia.value = "Coordinate coordinates updated to $name. Click below to fetch geo-trivia."
    }

    // Toggle live GPS
    fun toggleGpsTracking() {
        if (locationTracker.isTracking.value) {
            locationTracker.stopTracking()
        } else {
            _isSimulatorMode.value = false // Defer to real GPS
            sensorManager.start()
            locationTracker.startTracking()
        }
    }

    // Calculate heading directions from degrees
    fun getHeadingDirectionText(deg: Float): String {
        val directions = arrayOf("North", "North East", "East", "South East", "South", "South West", "West", "North West", "North")
        val index = ((deg + 22.5) / 45).toInt() % 8
        return directions[index]
    }

    fun getHeadingAbbreviation(deg: Float): String {
        val abbreviations = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW", "N")
        val index = ((deg + 22.5) / 45).toInt() % 8
        return abbreviations[index]
    }

    // Core trigonometry: calculate bearing to a second coordinate point
    fun getBearingToTarget(): Float? {
        val locked = _lockedLocation.value ?: return null
        val lat1 = Math.toRadians(_localLatitude.value)
        val lon1 = Math.toRadians(_localLongitude.value)
        val lat2 = Math.toRadians(locked.latitude)
        val lon2 = Math.toRadians(locked.longitude)

        val dLon = lon2 - lon1
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        
        var bearingRad = atan2(y, x)
        var degrees = Math.toDegrees(bearingRad).toFloat()
        return (degrees + 360f) % 360f
    }

    // Calculate straight-line distance in kilometers (Haversine formula)
    fun getDistanceToTargetKm(): Float? {
        val locked = _lockedLocation.value ?: return null
        val r = 6371f // Earth radius in km
        val lat1Rad = Math.toRadians(_localLatitude.value)
        val lon1Rad = Math.toRadians(_localLongitude.value)
        val lat2Rad = Math.toRadians(locked.latitude)
        val lon2Rad = Math.toRadians(locked.longitude)

        val dLat = lat2Rad - lat1Rad
        val dLon = lon2Rad - lon1Rad

        val a = sin(dLat / 2).pow(2.0) + cos(lat1Rad) * cos(lat2Rad) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).toFloat()
    }

    fun lockTarget(location: SavedLocation?) {
        _lockedLocation.value = location
    }

    // Save current point of interest to Room DB
    fun saveCurrentSpot(customName: String) {
        viewModelScope.launch {
            val name = customName.ifBlank { "Marker Spot (${_localLatitude.value.toString().take(6)})" }
            val newLocation = SavedLocation(
                name = name,
                latitude = _localLatitude.value,
                longitude = _localLongitude.value,
                bearing = currentHeading.value
            )
            repository.insert(newLocation)
        }
    }

    fun deleteLocation(loc: SavedLocation) {
        viewModelScope.launch {
            if (_lockedLocation.value?.id == loc.id) {
                _lockedLocation.value = null
            }
            repository.delete(loc)
        }
    }

    // Call Gemini for geographical trivia
    fun fetchCoordinateTrivia() {
        viewModelScope.launch {
            _geminiLoading.value = true
            _geminiTrivia.value = "Contacting Nature Guide Explorer..."
            try {
                val trivia = GeminiClient.getDirectionTrivia(_localLatitude.value, _localLongitude.value)
                _geminiTrivia.value = trivia
            } catch (e: Exception) {
                _geminiTrivia.value = "Failed to load trivia: ${e.message}"
            } finally {
                _geminiLoading.value = false
            }
        }
    }

    // Call Gemini for celestial star navigation
    fun fetchCelestialGuide(starOption: String) {
        _selectedCelestial.value = starOption
        viewModelScope.launch {
            _celestialLoading.value = true
            _celestialGuide.value = "Analyzing twilight sky charts..."
            try {
                val guide = GeminiClient.getCelestialGuide(starOption)
                _celestialGuide.value = guide
            } catch (e: Exception) {
                _celestialGuide.value = "Failed to query sky charts: ${e.message}"
            } finally {
                _celestialLoading.value = false
            }
        }
    }

    // Call Gemini for dynamic survival navigation tip based on heading
    fun generateDetailedCompassTip() {
        viewModelScope.launch {
            _survivalTipLoading.value = true
            try {
                val currentHead = currentHeading.value
                val dirText = getHeadingDirectionText(currentHead)
                val tip = GeminiClient.getSurvivalTips(currentHead, dirText)
                _survivalTip.value = tip
            } catch (e: Exception) {
                _survivalTip.value = "Unable to fetch tip: ${e.message}"
            } finally {
                _survivalTipLoading.value = false
            }
        }
    }

    private fun updateSurvivalTipShort(heading: Float) {
        val dir = getHeadingDirectionText(heading)
        when (dir) {
            "North" -> _survivalTip.value = "Traveling North. In the Northern Hemisphere, your shadow points North at Solar Noon."
            "North East" -> _survivalTip.value = "Traveling North East. Midpoint between sunrise and geographic North direction."
            "East" -> _survivalTip.value = "Traveling East. Parallel to the earth's natural rotation. Celestial bodies rise here."
            "South East" -> _survivalTip.value = "Traveling South East. Moving in the direction of the morning sun's climb."
            "South" -> _survivalTip.value = "Traveling South. Moss generally grows on the sheltered Northern side of tree trunks."
            "South West" -> _survivalTip.value = "Traveling South West. Aligning with afternoon Sun descents across skies."
            "West" -> _survivalTip.value = "Traveling West. Sun, moon, and visible planets set in this quadrant."
            "North West" -> _survivalTip.value = "Traveling North West. Point of long shadows during mid-summer sunsets."
        }
    }

    fun startCalibration() {
        _isCalibrating.value = true
        _calibrationProgress.value = 0f
        _calibrationStep.value = 1
        
        viewModelScope.launch {
            kotlinx.coroutines.delay(1800)
            if (_calibrationStep.value == 1) {
                _calibrationStep.value = 2 // Progress to Figure-Eight Pattern
            }
        }
    }

    fun simulateProgressTrigger() {
        if (_isCalibrating.value && _calibrationStep.value == 2) {
            _calibrationProgress.value = (_calibrationProgress.value + 25f).coerceAtMost(100f)
            if (_calibrationProgress.value >= 100f) {
                _calibrationStep.value = 3
            }
        }
    }

    fun confirmAndApplyCalibration() {
        _headingOffset.value = -1.5f // Add magnetic north correction offset
        _isCalibrating.value = false
        _calibrationProgress.value = 0f
        _calibrationStep.value = 1
    }

    fun cancelCalibration() {
        _isCalibrating.value = false
        _calibrationProgress.value = 0f
        _calibrationStep.value = 1
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager.stop()
        locationTracker.stopTracking()
    }
}
