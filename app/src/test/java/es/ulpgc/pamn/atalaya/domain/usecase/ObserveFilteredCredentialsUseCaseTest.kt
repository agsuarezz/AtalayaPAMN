package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObserveFilteredCredentialsUseCaseTest {

    private val credentials = listOf(
        Credential(
            id = 1L,
            title = "GitHub ULPGC",
            username = "agsuarezz",
            password = "SuperPasswordUnica999!",
            url = "https://github.com",
            notes = "Repositorio PAMN",
            category = CredentialCategory.WORK,
            createdAtEpochMillis = 10L,
            updatedAtEpochMillis = 20L
        ),
        Credential(
            id = 2L,
            title = "Banca Online",
            username = "marcos@correo.es",
            password = "ClaveBancoSecreta#1",
            url = "https://banco.ejemplo.es",
            notes = "Tarjeta principal",
            category = CredentialCategory.BANKING,
            createdAtEpochMillis = 30L,
            updatedAtEpochMillis = 40L
        ),
        Credential(
            id = 3L,
            title = "WiFi Laboratorio",
            username = "alumno",
            password = "WifiLab2026",
            url = "",
            notes = "Edificio de Informática",
            category = CredentialCategory.WIFI,
            createdAtEpochMillis = 50L,
            updatedAtEpochMillis = 60L
        )
    )

    @Test
    fun `filtra por texto sin distinguir mayusculas en titulo usuario url y notas`() {
        val useCase = ObserveFilteredCredentialsUseCase(mockk())

        assertEquals(listOf(credentials[0]), useCase.filter(credentials, "github", null))
        assertEquals(listOf(credentials[1]), useCase.filter(credentials, "MARCOS@", null))
        assertEquals(listOf(credentials[1]), useCase.filter(credentials, "banco.ejemplo", null))
        assertEquals(listOf(credentials[2]), useCase.filter(credentials, "informática", null))
    }

    @Test
    fun `nunca busca dentro del campo password`() {
        val useCase = ObserveFilteredCredentialsUseCase(mockk())

        val result = useCase.filter(credentials, "SuperPasswordUnica999!", null)

        assertTrue(result.isEmpty())
    }

    @Test
    fun `combina filtro de categoria y busqueda en flujo reactivo`() = runTest {
        val repository = mockk<VaultRepository>()
        every { repository.observeCredentials() } returns flowOf(credentials)
        val useCase = ObserveFilteredCredentialsUseCase(repository)

        val onlyBanking = useCase(query = "", category = CredentialCategory.BANKING).first()
        assertEquals(listOf(credentials[1]), onlyBanking)

        val mismatch = useCase(query = "github", category = CredentialCategory.BANKING).first()
        assertTrue(mismatch.isEmpty())
    }
}
