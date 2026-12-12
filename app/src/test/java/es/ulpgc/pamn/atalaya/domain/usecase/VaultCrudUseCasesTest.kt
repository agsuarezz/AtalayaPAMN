package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultCrudUseCasesTest {

    @Test
    fun `SaveCredentialUseCase valida campos obligatorios y recorta excepto password`() = runTest {
        val repository = mockk<VaultRepository>()
        val useCase = SaveCredentialUseCase(repository)

        val invalid = useCase(title = "   ", username = "", password = "")
        assertEquals(
            SaveCredentialResult.ValidationError(
                titleBlank = true,
                usernameBlank = true,
                passwordEmpty = true
            ),
            invalid
        )
        coVerify(exactly = 0) { repository.saveCredential(any()) }

        val slot = slot<Credential>()
        coEvery { repository.saveCredential(capture(slot)) } returns 15L

        val result = useCase(
            id = 5L,
            title = "  Correo ULPGC  ",
            username = "  alvaro@ulpgc.es ",
            password = " clave con espacio ",
            url = " https://correo.ulpgc.es ",
            notes = " nota ",
            category = CredentialCategory.EMAIL,
            existingCreatedAtEpochMillis = 1_000L,
            nowEpochMillis = 2_000L
        )

        assertEquals(SaveCredentialResult.Success(15L), result)
        assertEquals(5L, slot.captured.id)
        assertEquals("Correo ULPGC", slot.captured.title)
        assertEquals("alvaro@ulpgc.es", slot.captured.username)
        assertEquals(" clave con espacio ", slot.captured.password)
        assertEquals("https://correo.ulpgc.es", slot.captured.url)
        assertEquals("nota", slot.captured.notes)
        assertEquals(1_000L, slot.captured.createdAtEpochMillis)
        assertEquals(2_000L, slot.captured.updatedAtEpochMillis)
    }

    @Test
    fun `SaveCredentialUseCase devuelve VaultLocked si la sesion esta cerrada`() = runTest {
        val repository = mockk<VaultRepository>()
        coEvery { repository.saveCredential(any()) } throws CryptoException.VaultLockedException()
        val useCase = SaveCredentialUseCase(repository)

        val result = useCase(title = "A", username = "B", password = "C")

        assertEquals(SaveCredentialResult.VaultLocked, result)
    }

    @Test
    fun `GetCredentialByIdUseCase trata encontrado inexistente y bloqueado`() = runTest {
        val repository = mockk<VaultRepository>()
        val useCase = GetCredentialByIdUseCase(repository)
        val credential = Credential(
            id = 3L,
            title = "GitHub",
            username = "dev",
            password = "secret",
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 2L
        )

        assertEquals(GetCredentialResult.NotFound, useCase(0L))

        coEvery { repository.getCredentialById(3L) } returns credential
        assertEquals(GetCredentialResult.Success(credential), useCase(3L))

        coEvery { repository.getCredentialById(99L) } returns null
        assertEquals(GetCredentialResult.NotFound, useCase(99L))

        coEvery { repository.getCredentialById(4L) } throws CryptoException.VaultLockedException()
        assertEquals(GetCredentialResult.VaultLocked, useCase(4L))
    }

    @Test
    fun `DeleteCredentialUseCase gestiona exito bloqueo y error`() = runTest {
        val repository = mockk<VaultRepository>()
        val useCase = DeleteCredentialUseCase(repository)

        coEvery { repository.deleteCredential(1L) } returns Unit
        assertEquals(DeleteCredentialResult.Success, useCase(1L))

        coEvery { repository.deleteCredential(2L) } throws CryptoException.VaultLockedException()
        assertEquals(DeleteCredentialResult.VaultLocked, useCase(2L))

        coEvery { repository.deleteCredential(3L) } throws IllegalStateException("bd error")
        assertTrue(useCase(3L) is DeleteCredentialResult.Error)
    }
}
