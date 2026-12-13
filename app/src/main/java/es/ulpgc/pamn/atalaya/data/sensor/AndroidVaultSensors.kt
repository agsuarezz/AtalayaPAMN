package es.ulpgc.pamn.atalaya.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.sensor.AccelerationSample
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.min

class AndroidVaultSensors @Inject constructor(
    @ApplicationContext context: Context
) : VaultSensors {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val accelerometer = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximitySensor = manager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    override val availableTriggers: Set<AutoLockTrigger> = buildSet {
        if (accelerometer != null) {
            add(AutoLockTrigger.SHAKE)
            add(AutoLockTrigger.FACE_DOWN)
        }
        if (proximitySensor != null) add(AutoLockTrigger.POCKET)
    }

    override val acceleration = events(accelerometer, SensorManager.SENSOR_DELAY_GAME) { event ->
        AccelerationSample(event.values[0], event.values[1], event.values[2], event.timestamp)
    }

    override val proximity = events(proximitySensor, SensorManager.SENSOR_DELAY_NORMAL) { event ->
        event.values[0] < min(event.sensor.maximumRange, POCKET_DISTANCE_CM)
    }

    private fun <T> events(sensor: Sensor?, delay: Int, sample: (SensorEvent) -> T): Flow<T> =
        callbackFlow {
            val sensorManager = manager
            if (sensorManager == null || sensor == null) {
                close()
                return@callbackFlow
            }
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(sample(event))
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            if (!sensorManager.registerListener(listener, sensor, delay)) close()
            awaitClose { sensorManager.unregisterListener(listener) }
        }

    private companion object {
        const val POCKET_DISTANCE_CM = 5f
    }
}
