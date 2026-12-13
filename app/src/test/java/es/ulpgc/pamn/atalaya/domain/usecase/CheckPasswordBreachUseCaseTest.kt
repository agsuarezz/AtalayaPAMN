package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.HibpCheckResult
import es.ulpgc.pamn.atalaya.domain.repository.HibpRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CheckPasswordBreachUseCaseTest {

    private fun testDispatchers(dispatcher: CoroutineDispatcher): DispatcherProvider =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }

    @Test
    fun `solo envia el prefijo SHA-1 de 5 caracteres y detecta contrasena comprometida`() = runTest {
        val repository = mockk<HibpRepository>()
        val prefixSlot = slot<String>()
        // SHA-1("password") = 5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8
        val hibpResponse = """
            00000000000000000000000000000000000:0
            1E4C9B93F3F0682250B6CF8331B7EE68FD8:3861493
            FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF:12
        """.trimIndent()
        coEvery { repository.fetchRangeSuffixes(capture(prefixSlot)) } returns Result.success(hibpResponse)

        val useCase = CheckPasswordBreachUseCase(
            hibpRepository = repository,
            dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        )

        val result = useCase("password")

        assertEquals("5BAA6", prefixSlot.captured)
        assertEquals(5, prefixSlot.captured.length)
        assertEquals(HibpCheckResult.Compromised(3_861_493), result)
    }

    @Test
    fun `ignora sufijos con conteo 0 de Add-Padding y devuelve Safe si no coincide`() = runTest {
        val repository = mockk<HibpRepository>()
        val hibpResponse = """
            1E4C9B93F3F0682250B6CF8331B7EE68FD8:0
            AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA:42
        """.trimIndent()
        coEvery { repository.fetchRangeSuffixes("5BAA6") } returns Result.success(hibpResponse)

        val useCase = CheckPasswordBreachUseCase(
            hibpRepository = repository,
            dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        )

        assertEquals(HibpCheckResult.Safe, useCase("password"))
    }

    @Test
    fun `devuelve NetworkUnavailable ante IOException y no llama a red con cadena vacia`() = runTest {
        val repository = mockk<HibpRepository>()
        coEvery { repository.fetchRangeSuffixes(any()) } returns Result.failure(IOException("Sin red"))

        val useCase = CheckPasswordBreachUseCase(
            hibpRepository = repository,
            dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        )

        assertEquals(HibpCheckResult.Safe, useCase(""))
        coVerify(exactly = 0) { repository.fetchRangeSuffixes(any()) }

        assertEquals(HibpCheckResult.NetworkUnavailable, useCase("clave_sin_conexion"))
    }

    @Test
    fun `devuelve Error ante excepcion no de red`() = runTest {
        val repository = mockk<HibpRepository>()
        coEvery { repository.fetchRangeSuffixes(any()) } returns Result.failure(IllegalStateException("fallo"))

        val useCase = CheckPasswordBreachUseCase(
            hibpRepository = repository,
            dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        )

        assertEquals(HibpCheckResult.Error("fallo"), useCase("clave_error"))
    }
}
