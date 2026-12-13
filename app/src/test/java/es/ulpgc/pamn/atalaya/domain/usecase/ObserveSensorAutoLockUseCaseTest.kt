package es.ulpgc.pamn.atalaya.domain.usecase

import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.sensor.AccelerationSample
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ObserveSensorAutoLockUseCaseTest {

    @Test
    fun `exige dos picos de agitado separados y dentro de la ventana`() = runTest {
        val samples = listOf(
            sample(0, x = 25f),
            sample(150, x = 26f),
            sample(170),
            sample(220, x = 24f),
            sample(250),
            sample(1100, x = 25f),
            sample(1200),
            sample(1300, x = 26f)
        )
        val useCase = ObserveSensorAutoLockUseCase(sensors(acceleration = flowOf(*samples.toTypedArray())))

        useCase(setOf(AutoLockTrigger.SHAKE)).test {
            assertEquals(Unit, awaitItem())
            assertEquals(Unit, awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `bloquea boca abajo tras una postura estable y reinicia al enderezar`() = runTest {
        val useCase = ObserveSensorAutoLockUseCase(
            sensors(acceleration = flowOf(
                sample(0, z = -9.8f),
                sample(399, z = -9.8f),
                sample(400, x = 4f, z = -9.8f),
                sample(500, z = -9.8f),
                sample(899, z = -9.8f),
                sample(900, z = -9.8f)
            ))
        )

        useCase(setOf(AutoLockTrigger.FACE_DOWN)).test {
            assertEquals(Unit, awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `un sensor ausente se omite y los disponibles siguen funcionando`() = runTest {
        val useCase = ObserveSensorAutoLockUseCase(sensors(
            available = setOf(AutoLockTrigger.POCKET),
            proximity = flowOf(false, true),
            acceleration = flow { error("No se debe abrir un sensor ausente") }
        ))

        useCase(setOf(AutoLockTrigger.SHAKE, AutoLockTrigger.POCKET)).test {
            assertEquals(Unit, awaitItem())
            awaitComplete()
        }
        useCase(emptySet()).test { awaitComplete() }
    }

    private fun sample(millis: Long, x: Float = 0f, z: Float = 9.8f) =
        AccelerationSample(x, 0f, z, millis * 1_000_000L)

    private fun sensors(
        available: Set<AutoLockTrigger> = AutoLockTrigger.entries.toSet(),
        proximity: Flow<Boolean> = emptyFlow(),
        acceleration: Flow<AccelerationSample> = emptyFlow()
    ) = object : VaultSensors {
        override val availableTriggers = available
        override val acceleration = acceleration
        override val proximity = proximity
    }
}
