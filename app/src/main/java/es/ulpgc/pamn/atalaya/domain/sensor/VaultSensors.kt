package es.ulpgc.pamn.atalaya.domain.sensor

import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import kotlinx.coroutines.flow.Flow

/** Aceleración en m/s², incluida la gravedad, y tiempo monotónico del sensor. */
data class AccelerationSample(val x: Float, val y: Float, val z: Float, val timestampNanos: Long)

/** Los flujos registran el sensor al empezar y lo liberan al cancelar. */
interface VaultSensors {
    val availableTriggers: Set<AutoLockTrigger>

    val acceleration: Flow<AccelerationSample>

    val proximity: Flow<Boolean>
}
