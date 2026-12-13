package es.ulpgc.pamn.atalaya.core.security

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSecureClipboardManagerTest {

    private class FakeClipboardBackend : ClipboardBackend {
        var lastLabel: String? = null
        var currentText: String? = null
            set(value) {
                field = value
                ownerToken = null
            }
        var lastSensitive: Boolean = false
        var clearCount: Int = 0
        var canRead = true
        private var ownerToken: String? = null

        override fun writeClip(label: String, text: String, sensitiveToken: String?) {
            lastLabel = label
            currentText = text
            ownerToken = sensitiveToken
            lastSensitive = sensitiveToken != null
        }

        override fun readSensitiveToken(): String? = ownerToken.takeIf { canRead }

        override fun clearClip() {
            currentText = null
            clearCount++
        }
    }

    private fun testDispatchers(dispatcher: CoroutineDispatcher): DispatcherProvider =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }

    @Test
    fun `copySensitive marca el clip como sensible y lo limpia exactamente a los 30 segundos`() = runTest {
        val backend = FakeClipboardBackend()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(dispatcher))

        manager.copySensitive("Contraseña", "MiSecreto#30s")

        assertEquals("Contraseña", backend.lastLabel)
        assertEquals("MiSecreto#30s", backend.currentText)
        assertTrue(backend.lastSensitive)
        assertEquals(0, backend.clearCount)

        advanceTimeBy(29_999L)
        runCurrent()
        assertEquals("MiSecreto#30s", backend.currentText)
        assertEquals(0, backend.clearCount)

        advanceTimeBy(1L)
        runCurrent()
        assertNull(backend.currentText)
        assertEquals(1, backend.clearCount)
    }

    @Test
    fun `no borra el portapapeles si el usuario copio otro texto antes de los 30 segundos`() = runTest {
        val backend = FakeClipboardBackend()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(dispatcher))

        manager.copySensitive("Contraseña", "SecretoOriginal")
        backend.currentText = "Texto externo del usuario"

        advanceTimeBy(30_000L)
        runCurrent()

        assertEquals("Texto externo del usuario", backend.currentText)
        assertEquals(0, backend.clearCount)
    }

    @Test
    fun `una nueva copia sensible reinicia el temporizador de 30 segundos`() = runTest {
        val backend = FakeClipboardBackend()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(dispatcher))

        manager.copySensitive("Contraseña", "Secreto1")
        advanceTimeBy(20_000L)
        runCurrent()

        manager.copySensitive("Contraseña", "Secreto2")
        advanceTimeBy(20_000L)
        runCurrent()

        assertEquals("Secreto2", backend.currentText)
        assertEquals(0, backend.clearCount)

        advanceTimeBy(10_000L)
        runCurrent()
        assertNull(backend.currentText)
        assertEquals(1, backend.clearCount)
    }

    @Test
    fun `clearClipboard borra de inmediato y cancela el temporizador pendiente`() = runTest {
        val backend = FakeClipboardBackend()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(dispatcher))

        manager.copySensitive("Contraseña", "SecretoTemporal")
        manager.clearClipboard()

        assertNull(backend.currentText)
        assertEquals(1, backend.clearCount)

        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(1, backend.clearCount)
    }

    @Test
    fun `copyPlain copia sin marcar como sensible y rechaza retardos no positivos`() = runTest {
        val backend = FakeClipboardBackend()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(dispatcher))

        manager.copyPlain("Usuario", "alvaro@ulpgc.es")
        assertEquals("alvaro@ulpgc.es", backend.currentText)
        assertFalse(backend.lastSensitive)

        assertThrows(IllegalArgumentException::class.java) {
            manager.copySensitive("Contraseña", "abc", autoClearDelayMillis = 0L)
        }
    }

    @Test
    fun `bloquear respeta una copia ajena aunque tenga el mismo texto`() = runTest {
        val backend = FakeClipboardBackend()
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(StandardTestDispatcher(testScheduler)))
        manager.copySensitive("Contraseña", "MismoTexto")
        backend.currentText = "MismoTexto"

        manager.clearClipboard()

        assertEquals("MismoTexto", backend.currentText)
        assertEquals(0, backend.clearCount)
    }

    @Test
    fun `reintenta el borrado pendiente tras recuperar acceso al portapapeles`() = runTest {
        val backend = FakeClipboardBackend()
        val manager = DefaultSecureClipboardManager(backend, testDispatchers(StandardTestDispatcher(testScheduler)))
        manager.copySensitive("Contraseña", "Prueba")
        backend.canRead = false
        manager.clearClipboard()
        assertEquals("Prueba", backend.currentText)

        backend.canRead = true
        manager.clearPendingSensitiveClip()

        assertNull(backend.currentText)
        assertEquals(1, backend.clearCount)
    }
}
