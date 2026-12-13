package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.DefaultAesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.Pbkdf2KeyDerivation
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupUseCasesTest {

    private val keyDerivation = Pbkdf2KeyDerivation()
    private val aesGcmCipher = DefaultAesGcmCipher()

    private fun testDispatchers(dispatcher: CoroutineDispatcher): DispatcherProvider =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }

    @Test
    fun `exportar e importar hace round trip cifrado con caracteres especiales y omite duplicados`() = runTest {
        val dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        val c1 = Credential(
            id = 1L,
            title = "Banco \"ULPGC\" \\ Central",
            username = "alvaro@ulpgc.es",
            password = "Clave\nCon\tComillas\"y\\Barras 🔐",
            url = "https://banco.ulpgc.es",
            notes = "Línea 1\nLínea 2",
            category = CredentialCategory.BANKING,
            createdAtEpochMillis = 100L,
            updatedAtEpochMillis = 200L
        )
        val c2 = Credential(
            id = 2L,
            title = "GitHub",
            username = "mgz00",
            password = "GitPassword#2026!",
            category = CredentialCategory.WORK,
            createdAtEpochMillis = 300L,
            updatedAtEpochMillis = 400L
        )

        val exportRepo = mockk<VaultRepository>()
        coEvery { exportRepo.getAllCredentialsSnapshot() } returns listOf(c1, c2)

        val exportUseCase = ExportVaultBackupUseCase(exportRepo, keyDerivation, aesGcmCipher, dispatchers)
        val exportPassword = "ClaveBackupSegura#2026".toCharArray()
        val exported = exportUseCase(
            backupPassword = exportPassword,
            iterations = 1_000,
            nowEpochMillis = 999L
        )

        assertTrue(exported is ExportBackupResult.Success)
        // Limpieza obligatoria del CharArray en memoria
        assertTrue(exportPassword.all { it == '\u0000' })

        val backupBytes = (exported as ExportBackupResult.Success).backupBytes
        assertEquals(2, exported.credentialCount)
        val rawBackupText = backupBytes.toString(Charsets.UTF_8)
        assertFalse(rawBackupText.contains("GitPassword#2026!"))
        assertFalse(rawBackupText.contains("alvaro@ulpgc.es"))

        // Importar cuando c1 ya existe: debe importar solo c2 y omitir c1
        val savedCredentials = mutableListOf<Credential>()
        val importRepo = mockk<VaultRepository>()
        coEvery { importRepo.getAllCredentialsSnapshot() } returns listOf(c1)
        coEvery { importRepo.saveCredential(any()) } answers {
            savedCredentials.add(firstArg())
            10L
        }

        val importUseCase = ImportVaultBackupUseCase(importRepo, keyDerivation, aesGcmCipher, dispatchers)
        val importPassword = "ClaveBackupSegura#2026".toCharArray()
        val imported = importUseCase(backupBytes, importPassword)

        assertTrue(importPassword.all { it == '\u0000' })
        assertEquals(ImportBackupResult.Success(importedCount = 1, skippedCount = 1), imported)
        assertEquals(1, savedCredentials.size)
        assertEquals(c2.copy(id = 0L), savedCredentials.first())
    }

    @Test
    fun `importar detecta contrasena incorrecta archivo manipulado y formato invalido`() = runTest {
        val dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        val repo = mockk<VaultRepository>()
        coEvery { repo.getAllCredentialsSnapshot() } returns emptyList()

        val exportUseCase = ExportVaultBackupUseCase(repo, keyDerivation, aesGcmCipher, dispatchers)
        val importUseCase = ImportVaultBackupUseCase(repo, keyDerivation, aesGcmCipher, dispatchers)

        val exported = exportUseCase("PasswordBackup!2026".toCharArray(), iterations = 1_000) as ExportBackupResult.Success

        // Contraseña incorrecta
        assertEquals(
            ImportBackupResult.InvalidPasswordOrTampered,
            importUseCase(exported.backupBytes, "PasswordIncorrecta!99".toCharArray())
        )

        // Archivo no JSON / formato ajeno
        assertEquals(
            ImportBackupResult.InvalidFormat,
            importUseCase("no es json".toByteArray(), "PasswordBackup!2026".toCharArray())
        )
        assertEquals(
            ImportBackupResult.InvalidFormat,
            importUseCase("""{"format":"otro","version":1,"kdf":"PBKDF2WithHmacSHA256","iterations":1000,"salt":"AA==","payload":"v1:AA==:AA=="}""".toByteArray(), "PasswordBackup!2026".toCharArray())
        )

        coVerify(exactly = 0) { repo.saveCredential(any()) }
    }

    @Test
    fun `exportar rechaza contrasena corta y ambos casos detectan boveda bloqueada`() = runTest {
        val dispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
        val repo = mockk<VaultRepository>()
        coEvery { repo.getAllCredentialsSnapshot() } throws CryptoException.VaultLockedException()

        val exportUseCase = ExportVaultBackupUseCase(repo, keyDerivation, aesGcmCipher, dispatchers)
        val importUseCase = ImportVaultBackupUseCase(repo, keyDerivation, aesGcmCipher, dispatchers)

        assertEquals(
            ExportBackupResult.PasswordTooShort,
            exportUseCase("corta".toCharArray(), iterations = 1_000)
        )
        assertEquals(
            ExportBackupResult.VaultLocked,
            exportUseCase("PasswordLarga#2026".toCharArray(), iterations = 1_000)
        )
        assertEquals(
            ImportBackupResult.VaultLocked,
            importUseCase("{}".toByteArray(), "PasswordLarga#2026".toCharArray())
        )
    }
}
