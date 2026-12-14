package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.PwnedPasswordsGateway
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.net.UnknownHostException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CheckPwnedPasswordUseCaseTest {
    private val gateway = mockk<PwnedPasswordsGateway>()

    @Test
    fun `envia solo el prefijo y encuentra el sufijo localmente`() = runTest {
        coEvery { gateway.getRange("5BAA6") } returns "${"0".repeat(35)}:0\r\n1E4C9B93F3F0682250B6CF8331B7EE68FD8:120\r\n"

        assertEquals(PwnedPasswordResult.Found(120), useCase(StandardTestDispatcher(testScheduler))("password"))
        coVerify(exactly = 1) { gateway.getRange("5BAA6") }
    }

    @Test
    fun `una coincidencia de relleno no cuenta como filtracion`() = runTest {
        coEvery { gateway.getRange("5BAA6") } returns "1E4C9B93F3F0682250B6CF8331B7EE68FD8:0"

        assertEquals(PwnedPasswordResult.NotFound, useCase(StandardTestDispatcher(testScheduler))("password"))
    }

    @Test
    fun `distingue la falta de conexion de un formato invalido`() = runTest {
        val check = useCase(StandardTestDispatcher(testScheduler))
        coEvery { gateway.getRange(any()) } throws UnknownHostException()
        assertEquals(PwnedPasswordResult.ConnectionUnavailable, check("password"))
        coEvery { gateway.getRange(any()) } returns "respuesta incorrecta"
        assertEquals(PwnedPasswordResult.ServiceError, check("password"))
    }

    private fun useCase(dispatcher: CoroutineDispatcher) =
        CheckPwnedPasswordUseCase(gateway, object : DispatcherProvider {
            override val main = dispatcher
            override val io = dispatcher
            override val default = dispatcher
        })
}
