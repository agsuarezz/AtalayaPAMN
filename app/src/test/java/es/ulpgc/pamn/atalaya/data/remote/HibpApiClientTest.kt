package es.ulpgc.pamn.atalaya.data.remote

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HibpApiClientTest {

    @Test
    fun `rechaza cualquier prefijo que no sea exactamente 5 caracteres hexadecimales`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val client = HibpApiClient(
            object : DispatcherProvider {
                override val main: CoroutineDispatcher = dispatcher
                override val io: CoroutineDispatcher = dispatcher
                override val default: CoroutineDispatcher = dispatcher
            }
        )

        val fullHash = "5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8"
        assertTrue(client.fetchRangeSuffixes(fullHash).exceptionOrNull() is IllegalArgumentException)
        assertTrue(client.fetchRangeSuffixes("5BAA").exceptionOrNull() is IllegalArgumentException)
        assertTrue(client.fetchRangeSuffixes("5BAAZ").exceptionOrNull() is IllegalArgumentException)
        assertTrue(client.fetchRangeSuffixes("").exceptionOrNull() is IllegalArgumentException)
    }
}
