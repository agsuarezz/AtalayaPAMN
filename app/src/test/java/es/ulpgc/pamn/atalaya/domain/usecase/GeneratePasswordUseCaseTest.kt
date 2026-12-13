package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.domain.model.PasswordCharacterGroup
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import kotlin.math.log2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratePasswordUseCaseTest {

    private val useCase = GeneratePasswordUseCase(EvaluatePasswordStrengthUseCase())

    @Test
    fun `genera en ambos limites con al menos un caracter de cada conjunto seleccionado`() {
        val groups = PasswordCharacterGroup.entries.toSet()
        val alphabet = groups.joinToString(separator = "") { it.characters }
        for (length in listOf(PasswordGeneratorOptions.MIN_LENGTH, PasswordGeneratorOptions.MAX_LENGTH)) {
            repeat(10) {
                val result = useCase(PasswordGeneratorOptions(length = length, groups = groups))
                assertEquals(length, result.password.length)
                assertTrue(result.password.all { it in alphabet })
                assertTrue(groups.all { group -> result.password.any { it in group.characters } })
                assertFalse(result.toString().contains(result.password))
            }
        }
    }

    @Test
    fun `excluye conjuntos desactivados y estima la entropia segun el alfabeto`() {
        for (group in PasswordCharacterGroup.entries) {
            val options = PasswordGeneratorOptions(groups = setOf(group))
            val result = useCase(options)
            assertTrue(result.password.all { it in group.characters })
            assertEquals(
                options.length * log2(group.characters.length.toDouble()),
                result.strength.estimatedEntropyBits,
                0.0001
            )
        }
    }

    @Test
    fun `estima una cota conservadora cuando se exigen varios conjuntos`() {
        val options = PasswordGeneratorOptions(
            length = 10,
            groups = setOf(PasswordCharacterGroup.LOWERCASE, PasswordCharacterGroup.DIGITS)
        )
        val result = useCase(options)
        val validCount = Math.pow(36.0, 10.0) - Math.pow(26.0, 10.0) - Math.pow(10.0, 10.0)
        val estimate = result.strength.estimatedEntropyBits
        assertTrue(estimate > 0.0 && estimate < log2(validCount))
    }

    @Test
    fun `rechaza longitud fuera de rango y seleccion vacia`() {
        assertThrows(IllegalArgumentException::class.java) {
            useCase(PasswordGeneratorOptions(length = PasswordGeneratorOptions.MIN_LENGTH - 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            useCase(PasswordGeneratorOptions(length = PasswordGeneratorOptions.MAX_LENGTH + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            useCase(PasswordGeneratorOptions(groups = emptySet()))
        }
    }
}
