package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.ClipboardBackend
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.DefaultAesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.DefaultSecureClipboardManager
import es.ulpgc.pamn.atalaya.core.security.Pbkdf2KeyDerivation
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.data.local.entity.CredentialEntity
import es.ulpgc.pamn.atalaya.data.repository.CredentialCryptoMapper
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.model.VaultMetadata
import es.ulpgc.pamn.atalaya.domain.repository.VaultMetaRepository
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba de integración en JVM del recorrido completo de Atalaya con criptografía real
 * (PBKDF2 + AES-GCM + AAD por columna + sesión volátil + portapapeles a 30 s + backup SAF).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VaultEndToEndFlowTest {

    private class InMemoryVaultMetaRepository : VaultMetaRepository {
        private var stored: VaultMetadata? = null
        override suspend fun isVaultInitialized(): Boolean = stored != null
        override suspend fun getMetadata(): VaultMetadata? = stored
        override suspend fun saveMetadata(metadata: VaultMetadata) { stored = metadata }
        override suspend fun updateBiometricWrappedDek(biometricWrappedDek: String?, updatedAtEpochMillis: Long) {
            stored = stored?.copy(
                biometricWrappedDek = biometricWrappedDek,
                updatedAtEpochMillis = updatedAtEpochMillis
            )
        }
        override suspend fun clearMetadata() { stored = null }
    }

    private class InMemoryEncryptedVaultRepository(
        private val mapper: CredentialCryptoMapper,
        private val sessionManager: VaultSessionManager
    ) : VaultRepository {
        private var nextId = 1L
        val rawEntities = MutableStateFlow<List<CredentialEntity>>(emptyList())

        override fun observeCredentials(): Flow<List<Credential>> =
            rawEntities.map { list ->
                if (!sessionManager.isUnlocked.value) emptyList()
                else sessionManager.withDek { dek -> list.map { mapper.toDomain(it, dek) } }
            }

        override suspend fun getCredentialById(id: Long): Credential? =
            sessionManager.withDek { dek ->
                rawEntities.value.firstOrNull { it.id == id }?.let { mapper.toDomain(it, dek) }
            }

        override suspend fun saveCredential(credential: Credential): Long {
            val assignedId = if (credential.id == 0L) nextId++ else credential.id
            val entity = sessionManager.withDek { dek ->
                mapper.toEntity(credential.copy(id = assignedId), dek)
            }
            rawEntities.value = rawEntities.value.filterNot { it.id == assignedId } + entity
            return assignedId
        }

        override suspend fun deleteCredential(id: Long) {
            sessionManager.withDek { }
            rawEntities.value = rawEntities.value.filterNot { it.id == id }
        }

        override suspend fun getAllCredentialsSnapshot(): List<Credential> =
            sessionManager.withDek { dek ->
                rawEntities.value.map { mapper.toDomain(it, dek) }
            }
    }

    private class FakeClipboard : ClipboardBackend {
        var text: String? = null
        var sensitiveToken: String? = null
        override fun writeClip(label: String, text: String, sensitiveToken: String?) {
            this.text = text
            this.sensitiveToken = sensitiveToken
        }
        override fun readSensitiveToken(): String? = sensitiveToken
        override fun clearClip() {
            text = null
            sensitiveToken = null
        }
    }

    @Test
    fun `recorrido completo maestra CRUD copia 30s backup cambio maestra bloqueo y restauracion`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }
        val kdf = Pbkdf2KeyDerivation()
        val cipher = DefaultAesGcmCipher()
        val session = VaultSessionManager()
        val mapper = CredentialCryptoMapper(cipher)
        val metaRepo = InMemoryVaultMetaRepository()
        val vaultRepo = InMemoryEncryptedVaultRepository(mapper, session)
        val clipboardBackend = FakeClipboard()
        val clipboard = DefaultSecureClipboardManager(clipboardBackend, dispatchers)

        val createMaster = CreateMasterPasswordUseCase(metaRepo, kdf, cipher, session, dispatchers)
        val unlockWithPassword = UnlockVaultWithPasswordUseCase(metaRepo, kdf, cipher, session, dispatchers)
        val changeMaster = ChangeMasterPasswordUseCase(kdf, cipher, metaRepo, session, dispatchers)
        val lockVault = LockVaultUseCase(session, clipboard)
        val saveCredential = SaveCredentialUseCase(vaultRepo)
        val deleteCredential = DeleteCredentialUseCase(vaultRepo)
        val observeFiltered = ObserveFilteredCredentialsUseCase(vaultRepo)
        val exportBackup = ExportVaultBackupUseCase(vaultRepo, kdf, cipher, dispatchers)
        val importBackup = ImportVaultBackupUseCase(vaultRepo, kdf, cipher, dispatchers)

        // 1. Alta de contraseña maestra (PBKDF2 310.000 iteraciones reales)
        val createResult = createMaster("MaestraInicial#2026".toCharArray())
        assertTrue(createResult.isSuccess)
        assertTrue(session.isUnlocked.value)

        // 2. Crear y editar credencial; comprobar cifrado en reposo
        val saved = saveCredential(
            title = "Campus ULPGC",
            username = "alvaro@ulpgc.es",
            password = "SecretoCampus#1",
            category = CredentialCategory.WORK,
            nowEpochMillis = 100L
        ) as SaveCredentialResult.Success
        assertFalse(vaultRepo.rawEntities.value.single().encryptedPassword.contains("SecretoCampus#1"))

        saveCredential(
            id = saved.id,
            title = "Campus ULPGC Editado",
            username = "alvaro@ulpgc.es",
            password = "SecretoCampus#2",
            category = CredentialCategory.WORK,
            existingCreatedAtEpochMillis = 100L,
            nowEpochMillis = 200L
        )
        val filtered = observeFiltered(query = "editado", category = CredentialCategory.WORK).first()
        assertEquals(1, filtered.size)
        assertEquals("SecretoCampus#2", filtered.single().password)

        // 3. Copia sensible con borrado automático a 30 s
        clipboard.copySensitive("Contraseña", filtered.single().password)
        assertTrue(clipboardBackend.sensitiveToken != null)
        assertEquals("SecretoCampus#2", clipboardBackend.text)
        advanceTimeBy(30_000L)
        runCurrent()
        assertNull(clipboardBackend.text)

        // 4. Exportar copia cifrada
        val exported = exportBackup("ClaveBackup#2026".toCharArray(), iterations = 1_000) as ExportBackupResult.Success
        assertEquals(1, exported.credentialCount)

        // 5. Cambiar contraseña maestra, bloquear y verificar que solo la nueva desbloquea
        assertEquals(
            ChangeMasterPasswordResult.Success,
            changeMaster(
                currentPassword = "MaestraInicial#2026".toCharArray(),
                newPassword = "MaestraRotada#2026".toCharArray(),
                confirmNewPassword = "MaestraRotada#2026".toCharArray(),
                newIterations = 1_000
            )
        )
        lockVault()
        assertFalse(session.isUnlocked.value)
        assertEquals(UnlockResult.InvalidPassword, unlockWithPassword("MaestraInicial#2026".toCharArray()))
        assertEquals(UnlockResult.Success, unlockWithPassword("MaestraRotada#2026".toCharArray()))

        // 6. Borrar credencial y restaurarla desde la copia cifrada
        assertEquals(DeleteCredentialResult.Success, deleteCredential(saved.id))
        assertTrue(vaultRepo.getAllCredentialsSnapshot().isEmpty())

        val imported = importBackup(exported.backupBytes, "ClaveBackup#2026".toCharArray())
        assertEquals(ImportBackupResult.Success(importedCount = 1, skippedCount = 0), imported)
        val restored = vaultRepo.getAllCredentialsSnapshot().single()
        assertEquals("Campus ULPGC Editado", restored.title)
        assertEquals("SecretoCampus#2", restored.password)
    }
}
