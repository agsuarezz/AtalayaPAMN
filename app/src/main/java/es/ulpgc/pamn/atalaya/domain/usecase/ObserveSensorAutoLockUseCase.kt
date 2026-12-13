package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.sensor.AccelerationSample
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlin.math.abs

/** Traduce los sensores habilitados y disponibles a peticiones de bloqueo. */
class ObserveSensorAutoLockUseCase @Inject constructor(private val sensors: VaultSensors) {
    operator fun invoke(enabledTriggers: Set<AutoLockTrigger>): Flow<Unit> {
        val active = enabledTriggers intersect sensors.availableTriggers
        val shake = AutoLockTrigger.SHAKE in active
        val faceDown = AutoLockTrigger.FACE_DOWN in active
        val motionEvents = if (shake || faceDown) {
            flow {
                val detector = MotionLockDetector()
                sensors.acceleration.collect { sample ->
                    if ((shake && detector.isShake(sample)) ||
                        (faceDown && detector.isFaceDown(sample))
                    ) {
                        emit(Unit)
                    }
                }
            }
        } else {
            emptyFlow()
        }
        val pocketEvents = if (AutoLockTrigger.POCKET in active) {
            sensors.proximity.filter { it }.map { Unit }
        } else {
            emptyFlow()
        }
        return merge(motionEvents, pocketEvents)
    }
}

/** Distingue un gesto repetido y una postura estable de un pico aislado. */
private class MotionLockDetector {
    private var lastPeakNanos: Long? = null
    private var aboveShakeThreshold = false
    private var faceDownSinceNanos: Long? = null

    fun isShake(sample: AccelerationSample): Boolean {
        val magnitudeSquared = sample.x * sample.x + sample.y * sample.y + sample.z * sample.z
        if (magnitudeSquared < SHAKE_RESET_THRESHOLD * SHAKE_RESET_THRESHOLD) {
            aboveShakeThreshold = false
        }
        if (aboveShakeThreshold || magnitudeSquared < SHAKE_THRESHOLD * SHAKE_THRESHOLD) {
            return false
        }
        aboveShakeThreshold = true
        val elapsed = lastPeakNanos?.let { sample.timestampNanos - it }
        if (elapsed != null && elapsed < MIN_SHAKE_INTERVAL_NANOS) return false
        lastPeakNanos = sample.timestampNanos
        return elapsed != null && elapsed <= MAX_SHAKE_INTERVAL_NANOS
    }

    fun isFaceDown(sample: AccelerationSample): Boolean {
        val isFlatFaceDown = sample.z in -12f..-8f && abs(sample.x) < 3.5f && abs(sample.y) < 3.5f
        if (!isFlatFaceDown) {
            faceDownSinceNanos = null
            return false
        }
        val since = faceDownSinceNanos ?: sample.timestampNanos.also { faceDownSinceNanos = it }
        return sample.timestampNanos - since >= FACE_DOWN_STABLE_NANOS
    }

    private companion object {
        const val SHAKE_THRESHOLD = 22f
        const val SHAKE_RESET_THRESHOLD = 15f
        const val MIN_SHAKE_INTERVAL_NANOS = 100_000_000L
        const val MAX_SHAKE_INTERVAL_NANOS = 700_000_000L
        const val FACE_DOWN_STABLE_NANOS = 400_000_000L
    }
}
