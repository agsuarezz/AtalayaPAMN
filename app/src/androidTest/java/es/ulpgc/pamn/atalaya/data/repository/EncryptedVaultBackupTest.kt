package es.ulpgc.pamn.atalaya.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.ulpgc.pamn.atalaya.core.dispatchers.DefaultDispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.DefaultAesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.Pbkdf2KeyDerivation
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.data.backup.JsonVaultBackupCodec
import es.ulpgc.pamn.atalaya.data.local.db.AtalayaDatabase
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.model.VaultMetadata
import es.ulpgc.pamn.atalaya.domain.repository.InvalidVaultBackupException
import es.ulpgc.pamn.atalaya.domain.usecase.ExportVaultBackupUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ImportVaultBackupUseCase
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedVaultBackupTest {
    private val dispatchers = DefaultDispatcherProvider()
    private val cipher = DefaultAesGcmCipher()
    private val codec = JsonVaultBackupCodec(Pbkdf2KeyDerivation(), cipher, dispatchers)
    private val credential = Credential(
        title = "Correo de prueba",
        username = "demo@example.invalid",
        password = " contraseña de prueba 🔒 ",
        notes = "Información de prueba",
        category = CredentialCategory.EMAIL,
        createdAtEpochMillis = 100L,
        updatedAtEpochMillis = 200L
    )

    @Test
    fun copiaPortableSeImportaConOtraDekYNoDuplicaAlReintentar(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = Room.inMemoryDatabaseBuilder(context, AtalayaDatabase::class.java).build()
        try {
            val destination = Room.inMemoryDatabaseBuilder(context, AtalayaDatabase::class.java).build()
            try {
                val origin = vault(source, keyByte = 11)
                val restored = vault(destination, keyByte = 33)
                origin.saveCredential(credential)
                val export = ExportVaultBackupUseCase(origin, codec)
                val import = ImportVaultBackupUseCase(restored, codec)
                val password = "Copia de pruebas 2026".toCharArray()
                val document = export(password)

                assertTrue(password.all { it == '\u0000' })
                assertFalse(document.toString(Charsets.UTF_8).contains(credential.username))
                assertFalse(document.toString(Charsets.UTF_8).contains(credential.password))
                val envelope = JSONObject(document.toString(Charsets.UTF_8))
                assertEquals(1, envelope.getInt("version"))

                try {
                    import(document, "Frase equivocada".toCharArray())
                    fail("La copia no debe abrirse con una contraseña incorrecta")
                } catch (_: CryptoException.AuthenticationFailedException) {
                    assertTrue(restored.getAllCredentialsSnapshot().isEmpty())
                }

                val payload = envelope.getString("payload")
                val firstCipherIndex = payload.lastIndexOf(':') + 1
                val altered = payload.replaceRange(
                    firstCipherIndex, firstCipherIndex + 1,
                    if (payload[firstCipherIndex] == 'A') "B" else "A"
                )
                try {
                    import(envelope.put("payload", altered).toString().toByteArray(), "Copia de pruebas 2026".toCharArray())
                    fail("La copia modificada no debe importarse")
                } catch (_: CryptoException.AuthenticationFailedException) {
                    assertTrue(restored.getAllCredentialsSnapshot().isEmpty())
                }

                assertEquals(1, import(document, "Copia de pruebas 2026".toCharArray()))
                assertEquals(0, import(document, "Copia de pruebas 2026".toCharArray()))
                assertEquals(credential, restored.getAllCredentialsSnapshot().single().copy(id = 0))
            } finally {
                destination.close()
            }
        } finally {
            source.close()
        }
    }

    @Test
    fun rechazaUnDocumentoConEstructuraAnidadaAntesDeDescifrar() = runBlocking {
        val foreign = "{\"format\":\"atalaya-vault-backup\",\"version\":1,\"payload\":" +
            "[".repeat(10_000) + "\"dato\"" + "]".repeat(10_000) + "}"
        try {
            codec.decrypt(foreign.toByteArray(), "Copia de pruebas".toCharArray())
            fail("El formato v1 no admite valores anidados en el sobre")
        } catch (_: InvalidVaultBackupException) {
            // El documento se rechaza sin procesar la estructura anidada.
        }
    }

    @Test
    fun actualizarLaEnvolturaMaestraConservaLaBiometriaYRechazaCambiosObsoletos() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtalayaDatabase::class.java).build()
        try {
            val repository = VaultMetaRepositoryImpl(database.vaultMetaDao(), dispatchers)
            repository.saveMetadata(VaultMetadata("sal anterior", 1_000, "anterior", "biometría", 1L, 2L))

            assertTrue(repository.updateMasterWrappedDek("anterior", "sal nueva", 310_000, "nueva", 3L))
            assertFalse(repository.updateMasterWrappedDek("anterior", "otra sal", 310_000, "obsoleta", 4L))
            assertEquals(
                VaultMetadata("sal nueva", 310_000, "nueva", "biometría", 1L, 3L),
                repository.getMetadata()
            )
        } finally {
            database.close()
        }
    }

    private fun vault(database: AtalayaDatabase, keyByte: Byte): VaultRepositoryImpl =
        VaultRepositoryImpl(
            database.credentialDao(), database, CredentialCryptoMapper(cipher),
            VaultSessionManager().apply { unlock(ByteArray(32) { keyByte }) }, dispatchers
        )
}
