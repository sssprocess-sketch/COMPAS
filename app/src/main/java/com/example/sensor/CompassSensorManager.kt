package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

class CompassSensorManager(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    // Flows to expose active bearings
    private val _azimuth = MutableStateFlow(0f)
    val azimuth: StateFlow<Float> = _azimuth

    private val _accuracy = MutableStateFlow("Medium Quality")
    val accuracy: StateFlow<String> = _accuracy

    private val _sensorStatus = MutableStateFlow("Disconnected")
    val sensorStatus: StateFlow<String> = _sensorStatus

    // Sensor storage
    private val accelerometerReading = FloatArray(3)
    private val magnetometerReading = FloatArray(3)

    private var hasAccelerometer = false
    private var hasMagnetometer = false
    private var hasRotationVector = false

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    // Filter to smooth navigation needles (low pass)
    private var lastAzimuthComputed = 0f
    private val alphaSmoothing = 0.25f // Smoothing factor between 0.0 and 1.0 (lower is smoother)

    fun start() {
        // Try Rotation Vector first (highly accurate fusion)
        val rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
            hasRotationVector = true
            _sensorStatus.value = "Active (Rotation Vector)"
        } else {
            // Fallback to Accel + Magnetometer
            val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

            if (accelSensor != null && magSensor != null) {
                sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_UI)
                hasAccelerometer = true
                hasMagnetometer = true
                _sensorStatus.value = "Active (Accel & Mag)"
            } else {
                _sensorStatus.value = "Unassisted / Simulator Mode"
            }
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        _sensorStatus.value = "Disconnected"
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            
            val rawAzimuthRadians = orientationAngles[0]
            var rawAzimuthDegrees = Math.toDegrees(rawAzimuthRadians.toDouble()).toFloat()
            if (rawAzimuthDegrees < 0) {
                rawAzimuthDegrees += 360f
            }
            
            // Smoothing filter
            val smoothed = smoothAzimuth(lastAzimuthComputed, rawAzimuthDegrees)
            lastAzimuthComputed = smoothed
            _azimuth.value = (smoothed * 10f).roundToInt() / 10f // Round to 1 decimal place
        } else {
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                System.arraycopy(event.values, 0, accelerometerReading, 0, accelerometerReading.size)
            } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                System.arraycopy(event.values, 0, magnetometerReading, 0, magnetometerReading.size)
            }

            // Perform computation when both are updated
            if (accelerometerReading.any { it != 0f } && magnetometerReading.any { it != 0f }) {
                val success = SensorManager.getRotationMatrix(
                    rotationMatrix,
                    null,
                    accelerometerReading,
                    magnetometerReading
                )
                if (success) {
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    val rawAzimuthRadians = orientationAngles[0]
                    var rawAzimuthDegrees = Math.toDegrees(rawAzimuthRadians.toDouble()).toFloat()
                    if (rawAzimuthDegrees < 0) {
                        rawAzimuthDegrees += 360f
                    }

                    // Low-pass smoothing
                    val smoothed = smoothAzimuth(lastAzimuthComputed, rawAzimuthDegrees)
                    lastAzimuthComputed = smoothed
                    _azimuth.value = (smoothed * 10f).roundToInt() / 10f
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        _accuracy.value = when (accuracy) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High Quality"
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium Quality"
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Low Quality"
            SensorManager.SENSOR_STATUS_UNRELIABLE -> "Unreliable - Needs Calibration"
            else -> "Calibrating..."
        }
    }

    // Handles wrapping around 359 -> 0 threshold smoothly without backwards snapping rotation
    private fun smoothAzimuth(last: Float, current: Float): Float {
        var diff = current - last
        while (diff < -180f) diff += 360f
        while (diff > 180f) diff -= 360f
        return (last + alphaSmoothing * diff + 360f) % 360f
    }
}
