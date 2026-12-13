package es.ulpgc.pamn.atalaya.ui.screens.settings

import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailability
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailabilityChecker
import es.ulpgc.pamn.atalaya.core.security.KeystoreManager
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.VaultMetadata
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.domain.repository.VaultMetaRepository
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordResult
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.CompleteBiometricEnrollmentUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.DisableBiometricsUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.EvaluatePasswordStrengthUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ExportBackupResult
import es.ulpgc.pamn.atalaya.domain.usecase.ExportVaultBackupUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ImportBackupResult
import es.ulpgc.pamn.atalaya.domain.usecase.ImportVaultBackupUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.PrepareBiometricEnrollmentUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import javax.crypto.Cipher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private fun testDispatchers(): DispatcherProvider = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildViewModel(
        biometricAvailability: BiometricAvailability = BiometricAvailability.AVAILABLE,
        biometricWrappedDek: String? = "v1:iv:ct",
        hasKeystoreKey: Boolean = true,
        prepareBiometric: PrepareBiometricEnrollmentUseCase = mockk(),
        completeBiometric: CompleteBiometricEnrollmentUseCase = mockk(relaxed = true),
        disableBiometrics: DisableBiometricsUseCase = mockk(relaxed = true),
        changeMaster: ChangeMasterPasswordUseCase = mockk(),
        exportBackup: ExportVaultBackupUseCase = mockk(),
        importBackup: ImportVaultBackupUseCase = mockk()
    ): SettingsViewModel {
        val autoLockRepo = mockk<AutoLockSettingsRepository>(relaxed = true)
        every { autoLockRepo.settings } returns MutableStateFlow(AutoLockSettings())
        val sensors = mockk<VaultSensors>()
        every { sensors.availableTriggers } returns setOf(AutoLockTrigger.SHAKE)
        val metaRepo = mockk<VaultMetaRepository>()
        coEvery { metaRepo.getMetadata() } returns VaultMetadata(
            saltBase64 = "c2FsdA==",
            kdfIterations = 310_000,
            masterWrappedDek = "v1:a:b",
            biometricWrappedDek = biometricWrappedDek,
            createdAtEpochMillis = 1L,
            updatedAtEpochMillis = 1L
        )
        val bioChecker = mockk<BiometricAvailabilityChecker>()
        every { bioChecker.checkAvailability() } returns biometricAvailability
        val keystore = mockk<KeystoreManager>()
        every { keystore.hasBiometricKey() } returns hasKeystoreKey

        return SettingsViewModel(
            repository = autoLockRepo,
            sensors = sensors,
            vaultMetaRepository = metaRepo,
            biometricAvailabilityChecker = bioChecker,
            keystoreManager = keystore,
            prepareBiometricEnrollmentUseCase = prepareBiometric,
            completeBiometricEnrollmentUseCase = completeBiometric,
            disableBiometricsUseCase = disableBiometrics,
            changeMasterPasswordUseCase = changeMaster,
            exportVaultBackupUseCase = exportBackup,
            importVaultBackupUseCase = importBackup,
            evaluatePasswordStrengthUseCase = EvaluatePasswordStrengthUseCase(),
            dispatchers = testDispatchers()
        )
    }

    @Test
    fun `permite desactivar y reactivar biometria hardware desde ajustes`() = runTest {
        val fakeCipher = mockk<Cipher>()
        val prepareBiometric = mockk<PrepareBiometricEnrollmentUseCase>()
        val completeBiometric = mockk<CompleteBiometricEnrollmentUseCase>(relaxed = true)
        val disableBiometrics = mockk<DisableBiometricsUseCase>(relaxed = true)
        coEvery { prepareBiometric() } returns fakeCipher

        val viewModel = buildViewModel(
            prepareBiometric = prepareBiometric,
            completeBiometric = completeBiometric,
            disableBiometrics = disableBiometrics
        )

        viewModel.uiState.test {
            assertEquals(UiState.Loading, awaitItem())
            advanceUntilIdle()
            val loaded = expectMostRecentItem() as UiState.Success
            assertTrue(loaded.data.biometricEnabled)

            viewModel.onBiometricToggle(false)
            advanceUntilIdle()
            val disabled = expectMostRecentItem() as UiState.Success
            assertFalse(disabled.data.biometricEnabled)
            assertEquals(
                SettingsFeedback.Resource(R.string.settings_biometrics_disabled_ok),
                disabled.data.feedback
            )
            coVerify(exactly = 1) { disableBiometrics(any()) }

            viewModel.events.test {
                viewModel.onBiometricToggle(true)
                advanceUntilIdle()
                assertEquals(SettingsEvent.LaunchBiometricEnrollment(fakeCipher), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }

            viewModel.onBiometricEnrollmentAuthenticated(fakeCipher)
            advanceUntilIdle()
            val reenabled = expectMostRecentItem() as UiState.Success
            assertTrue(reenabled.data.biometricEnabled)
            assertEquals(
                SettingsFeedback.Resource(R.string.settings_biometrics_enabled_ok),
                reenabled.data.feedback
            )
            coVerify(exactly = 1) { completeBiometric(fakeCipher, any()) }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `flujo de cambio de contrasena maestra muestra error y exito`() = runTest {
        val changeMaster = mockk<ChangeMasterPasswordUseCase>()
        coEvery { changeMaster(any(), any(), any(), any(), any()) } returnsMany listOf(
            ChangeMasterPasswordResult.InvalidCurrentPassword,
            ChangeMasterPasswordResult.Success
        )
        val viewModel = buildViewModel(changeMaster = changeMaster)

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()

            viewModel.onOpenChangeMasterPasswordDialog()
            advanceUntilIdle()
            assertTrue((expectMostRecentItem() as UiState.Success).data.activeDialog is SettingsDialog.ChangeMasterPassword)

            viewModel.onSubmitChangeMasterPassword("mala", "NuevaClave#12", "NuevaClave#12")
            advanceUntilIdle()
            val withError = (expectMostRecentItem() as UiState.Success).data.activeDialog as SettingsDialog.ChangeMasterPassword
            assertEquals(R.string.settings_master_error_current, withError.errorRes)

            viewModel.onSubmitChangeMasterPassword("buena", "NuevaClave#12", "NuevaClave#12")
            advanceUntilIdle()
            val afterSuccess = (expectMostRecentItem() as UiState.Success).data
            assertNull(afterSuccess.activeDialog)
            assertEquals(SettingsFeedback.Resource(R.string.settings_master_changed_ok), afterSuccess.feedback)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `flujo de exportar e importar copia cifrada coordina SAF y actualiza feedback`() = runTest {
        val exportUseCase = mockk<ExportVaultBackupUseCase>()
        val importUseCase = mockk<ImportVaultBackupUseCase>()
        val encryptedBytes = "{\"format\":\"atalaya-backup\"}".toByteArray()
        coEvery { exportUseCase(any(), any(), any()) } returns ExportBackupResult.Success(encryptedBytes, 4)
        coEvery { importUseCase(any(), any()) } returns ImportBackupResult.Success(importedCount = 3, skippedCount = 1)

        val viewModel = buildViewModel(exportBackup = exportUseCase, importBackup = importUseCase)

        viewModel.uiState.test {
            awaitItem()
            advanceUntilIdle()

            viewModel.onOpenExportBackupDialog()
            advanceUntilIdle()
            viewModel.events.test {
                viewModel.onSubmitExportBackup("ClaveBackup#2026", "ClaveBackup#2026")
                advanceUntilIdle()
                assertEquals(
                    SettingsEvent.LaunchCreateBackupDocument(SettingsViewModel.DEFAULT_BACKUP_FILENAME),
                    awaitItem()
                )
                cancelAndIgnoreRemainingEvents()
            }

            var writtenBytes: ByteArray? = null
            viewModel.onWritePendingExport { bytes -> writtenBytes = bytes.copyOf() }
            advanceUntilIdle()
            assertTrue(writtenBytes?.isNotEmpty() == true)
            assertEquals(
                SettingsFeedback.ExportSuccess(4),
                (expectMostRecentItem() as UiState.Success).data.feedback
            )

            viewModel.onBackupFileLoaded(encryptedBytes)
            advanceUntilIdle()
            assertTrue((expectMostRecentItem() as UiState.Success).data.activeDialog is SettingsDialog.ImportBackup)

            viewModel.onSubmitImportBackup("ClaveBackup#2026")
            advanceUntilIdle()
            val afterImport = (expectMostRecentItem() as UiState.Success).data
            assertNull(afterImport.activeDialog)
            assertEquals(SettingsFeedback.ImportSuccess(3, 1), afterImport.feedback)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
