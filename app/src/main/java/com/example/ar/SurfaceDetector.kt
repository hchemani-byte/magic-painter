package com.example.ar

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * كاشف الأسطح الأفقية وتثبيت الرسومات في الفضاء باستخدام مستشعرات الجاذبية والدوران الحقيقية.
 *
 * ملاحظة: يستخدم DisplayManager لقراءة دوران الشاشة بشكل متوافق مع جميع إصدارات Android (24-37+).
 * TODO: يمكنك لاحقاً دمج ARCore Session لإضافة Plane Detection ثلاثي الأبعاد كامل على الأجهزة الداعمة.
 */
class SurfaceDetector(private val context: Context) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager: DisplayManager? =
        context.getSystemService(DisplayManager::class.java)

    private val gravitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val gyroSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _state = MutableStateFlow(SurfaceState(isDetected = true, horizonRatio = 0.62f))
    val state: StateFlow<SurfaceState> = _state.asStateFlow()

    private var smoothTiltX = 0f
    private var smoothTiltY = 0f
    private var anchorX = 0f
    private var anchorY = 0f

    @Volatile
    var isRotatingFast: Boolean = false
        private set

    @Volatile
    var onShakeDetected: (() -> Unit)? = null

    private var lastGyroFastMs = 0L
    private var lastShakeMs = 0L
    private var prevAccelMag = 9.81f
    private val shakeAccelSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    fun start() {
        gravitySensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        gyroSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        if (shakeAccelSensor != null && shakeAccelSensor != gravitySensor) {
            sensorManager?.registerListener(this, shakeAccelSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        // إذا لم تتوفر مستشعرات (مثلاً في بعض المحاكيات)، نبقي السطح الافتراضي مفعلاً بسلاسة
        if (gravitySensor == null) {
            _state.value = SurfaceState(isDetected = true, horizonRatio = 0.62f)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    fun recenterAnchor() {
        anchorX = 0f
        anchorY = 0f
        _state.value = _state.value.copy(anchorOffsetX = 0f, anchorOffsetY = 0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        when (event.sensor.type) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val mag = sqrt(
                    event.values[0] * event.values[0] +
                        event.values[1] * event.values[1] +
                        event.values[2] * event.values[2],
                )
                if (mag > 11.5f) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeMs > 1800L) {
                        lastShakeMs = now
                        onShakeDetected?.invoke()
                    }
                }
            }

            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    val mag = sqrt(
                        event.values[0] * event.values[0] +
                            event.values[1] * event.values[1] +
                            event.values[2] * event.values[2],
                    )
                    val delta = abs(mag - prevAccelMag)
                    prevAccelMag = mag
                    if (delta > 11.5f) {
                        val now = System.currentTimeMillis()
                        if (now - lastShakeMs > 1800L) {
                            lastShakeMs = now
                            onShakeDetected?.invoke()
                        }
                    }
                }
                val (gx, gy, gz) = remapAxes(event.values[0], event.values[1], event.values[2], rotation)
                val targetTiltX = (-gx / 9.81f).coerceIn(-1f, 1f)
                val targetTiltY = (gy / 9.81f).coerceIn(-1f, 1f)

                smoothTiltX += (targetTiltX - smoothTiltX) * 0.12f
                smoothTiltY += (targetTiltY - smoothTiltY) * 0.12f

                // كشف السطح الأفقي عندما يكون الهاتف مائلاً نحو طاولة أو سطح
                val lookingAtSurface = abs(gz) > 2.2f || abs(smoothTiltY) in 0.2f..0.95f
                val horizon = (0.52f + smoothTiltY * 0.18f).coerceIn(0.42f, 0.72f)

                _state.value = _state.value.copy(
                    isDetected = lookingAtSurface,
                    horizonRatio = horizon,
                    tiltX = smoothTiltX,
                    tiltY = smoothTiltY,
                )
            }

            Sensor.TYPE_GYROSCOPE -> {
                val dx = event.values[1]
                val dy = event.values[0]
                val dz = event.values[2]
                val speed = sqrt(dx * dx + dy * dy + dz * dz)
                val now = System.currentTimeMillis()
                if (speed > 1.45f) {
                    lastGyroFastMs = now
                    isRotatingFast = true
                } else if (now - lastGyroFastMs > 220L) {
                    isRotatingFast = false
                }

                // تعويض خفيف لحركة الكاميرا لإبقاء الرسم ثابتاً فوق السطح
                anchorX = (anchorX + dx * 1.9f).coerceIn(-48f, 48f)
                anchorY = (anchorY + dy * 1.9f).coerceIn(-36f, 36f)
                // تضاؤل تدريجي بسيط يمنع الانجراف
                anchorX *= 0.96f
                anchorY *= 0.96f

                _state.value = _state.value.copy(
                    anchorOffsetX = anchorX,
                    anchorOffsetY = anchorY,
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun remapAxes(x: Float, y: Float, z: Float, rotation: Int): Triple<Float, Float, Float> =
        when (rotation) {
            Surface.ROTATION_90 -> Triple(-y, x, z)
            Surface.ROTATION_180 -> Triple(-x, -y, z)
            Surface.ROTATION_270 -> Triple(y, -x, z)
            else -> Triple(x, y, z)
        }
}
