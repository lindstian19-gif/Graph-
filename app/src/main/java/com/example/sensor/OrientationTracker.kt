package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class TiltSample(val yawDeg: Float, val pitchDeg: Float)

class OrientationTracker(context: Context) {
  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

  fun observeTilt(): Flow<TiltSample> = callbackFlow {
    val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    var baseAzimuth: Float? = null
    var basePitch: Float? = null
    val rotationMatrix = FloatArray(9)
    val orientation = FloatArray(3)

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
              SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
              SensorManager.getOrientation(rotationMatrix, orientation)
              val azDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()
              val pitchDeg = Math.toDegrees(orientation[1].toDouble()).toFloat()
              if (baseAzimuth == null) baseAzimuth = azDeg
              if (basePitch == null) basePitch = pitchDeg

              val deltaYaw = normalizeAngle(azDeg - (baseAzimuth ?: azDeg)).coerceIn(-35f, 35f)
              val deltaPitch = (pitchDeg - (basePitch ?: pitchDeg)).coerceIn(-25f, 25f)
              trySend(TiltSample(yawDeg = deltaYaw, pitchDeg = deltaPitch))
            }
            Sensor.TYPE_ACCELEROMETER -> {
              val gx = event.values[0]
              val gy = event.values[1]
              val gz = event.values[2]
              val roll = Math.toDegrees(atan2(gx.toDouble(), gz.toDouble())).toFloat()
              val pitch = Math.toDegrees(atan2(gy.toDouble(), gz.toDouble())).toFloat()
              trySend(
                TiltSample(
                  yawDeg = (roll * 0.45f).coerceIn(-30f, 30f),
                  pitchDeg = ((pitch - 45f) * 0.35f).coerceIn(-22f, 22f),
                )
              )
            }
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
      }

    val chosenSensor = rotationSensor ?: accelSensor
    if (chosenSensor != null) {
      sensorManager.registerListener(listener, chosenSensor, SensorManager.SENSOR_DELAY_GAME)
    }

    awaitClose { sensorManager.unregisterListener(listener) }
  }

  private fun normalizeAngle(angle: Float): Float {
    var a = angle
    while (a > 180f) a -= 360f
    while (a < -180f) a += 360f
    return a
  }
}
