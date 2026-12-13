package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.DefaultAesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.Pbkdf2KeyDerivation
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.domain.model.VaultMetadata
import es.ulpgc.pamn.atalaya.domain.repository.VaultMetaRepository
import io.mockk.coEvery
import io.mockk.mockk
import java.util.Base64
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChangeMasterPasswordUseCaseTest {

    private val keyDerivation = Pbkdf2KeyDerivation()
    private val aesGcmCipher = DefaultAesGcmCipher()

    private fun testDispatchers(dispatcher: CoroutineDispatcher): DispatcherProvider =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }

    @Test
    fun `cambia la maestra re-envolviendo la misma DEK conserva biometria y limpia CharArrays`() = runTest {
        val dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        val sessionManager = VaultSessionManager()
        val originalDek = keyDerivation.generateRandomKey()
        sessionManager.unlock(originalDek)

        val oldSalt = keyDerivation.generateSalt()
        val oldKek = keyDerivation.deriveKey("MaestraAntigua#1".toCharArray(), oldSalt, iterations = 1_000)
        val oldWrapped = aesGcmCipher.encrypt(originalDek, oldKek, MASTER_WRAP_AAD).toStorageString()

        var storedMetadata = VaultMetadata(
            saltBase64 = Base64.getEncoder().encodeToString(oldSalt),
            kdfIterations = 1_000,
            masterWrappedDek = oldWrapped,
            biometricWrappedDek = "v1:ivBio:ctBio",
            createdAtEpochMillis = 100L,
            updatedAtEpochMillis = 200L
        )

        val metaRepository = mockk<VaultMetaRepository>()
        coEvery { metaRepository.getMetadata() } answers { storedMetadata }
        coEvery { metaRepository.saveMetadata(any()) } answers { storedMetadata = firstArg() }

        val changeUseCase = ChangeMasterPasswordUseCase(
            keyDerivation = keyDerivation,
            aesGcmCipher = aesGcmCipher,
            vaultMetaRepository = metaRepository,
            vaultSessionManager = sessionManager,
            dispatchers = dispatchers
        )

        val current = "MaestraAntigua#1".toCharArray()
        val next = "MaestraNueva#2026!".toCharArray()
        val confirm = "MaestraNueva#2026!".toCharArray()

        val result = changeUseCase(
            currentPassword = current,
            newPassword = next,
            confirmNewPassword = confirm,
            newIterations = 1_000,
            nowEpochMillis = 500L
        )

        assertEquals(ChangeMasterPasswordResult.Success, result)
        assertTrue(current.all { it == '\u0000' })
        assertTrue(next.all { it == '\u0000' })
        assertTrue(confirm.all { it == '\u0000' })
        assertEquals("v1:ivBio:ctBio", storedMetadata.biometricWrappedDek)
        assertEquals(100L, storedMetadata.createdAtEpochMillis)
        assertEquals(500L, storedMetadata.updatedAtEpochMillis)
        assertNotEquals(Base64.getEncoder().encodeToString(oldSalt), storedMetadata.saltBase64)

        // Comprueba que desbloquear falla con la antigua y recupera exactamente la misma DEK con la nueva
        sessionManager.lock()
        val unlockUseCase = UnlockVaultWithPasswordUseCase(
            keyDerivation = keyDerivation,
            aesGcmCipher = aesGcmCipher,
            vaultMetaRepository = metaRepository,
            vaultSessionManager = sessionManager,
            dispatchers = dispatchers
        )
        assertEquals(
            UnlockResult.InvalidPassword,
            unlockUseCase("MaestraAntigua#1".toCharArray())
        )
        assertEquals(
            UnlockResult.Success,
            unlockUseCase("MaestraNueva#2026!".toCharArray())
        )
        sessionManager.withDek { recoveredDek ->
            assertArrayEquals(originalDek, recoveredDek)
        }
    }

    @Test
    fun `valida boveda bloqueada contrasena actual incorrecta longitud y coincidencia`() = runTest {
        val dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        val sessionManager = VaultSessionManager()
        val metaRepository = mockk<VaultMetaRepository>()

        val changeUseCase = ChangeMasterPasswordUseCase(
            keyDerivation = keyDerivation,
            aesGcmCipher = aesGcmCipher,
            vaultMetaRepository = metaRepository,
            vaultSessionManager = sessionManager,
            dispatchers = dispatchers
        )

        assertEquals(
            ChangeMasterPasswordResult.VaultLocked,
            changeUseCase("actual".toCharArray(), "NuevaClave#12".toCharArray(), "NuevaClave#12".toCharArray(), 1_000)
        )

        val dek = keyDerivation.generateRandomKey()
        sessionManager.unlock(dek)
        val salt = keyDerivation.generateSalt()
        val kek = keyDerivation.deriveKey("ActualCorrecta#1".toCharArray(), salt, 1_000)
        coEvery { metaRepository.getMetadata() } returns VaultMetadata(
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            kdfIterations = 1_000,
            masterWrappedDek = aesGcmCipher.encrypt(dek, kek, MASTER_WRAP_AAD).toStorageString(),
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L
        )

        assertEquals(
            ChangeMasterPasswordResult.NewPasswordTooShort,
            changeUseCase("ActualCorrecta#1".toCharArray(), "corta".toCharArray(), "corta".toCharArray(), 1_000)
        )
        assertEquals(
            ChangeMasterPasswordResult.PasswordsMismatch,
            changeUseCase("ActualCorrecta#1".toCharArray(), "NuevaClave#123".toCharArray(), "OtraClave#123".toCharArray(), 1_000)
        )
        assertEquals(
            ChangeMasterPasswordResult.InvalidCurrentPassword,
            changeUseCase("ActualErronea#9".toCharArray(), "NuevaClave#123".toCharArray(), "NuevaClave#123".toCharArray(), 1_000)
        )
    }
}
