package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.domain.model.GeneratedPassword
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import java.security.SecureRandom
import javax.inject.Inject
import kotlin.math.log2

/** Genera contraseñas uniformes entre las que cumplen los conjuntos seleccionados. */
class GeneratePasswordUseCase @Inject constructor(
    private val evaluatePasswordStrengthUseCase: EvaluatePasswordStrengthUseCase
) {
    private val random by lazy { SecureRandom() }

    operator fun invoke(options: PasswordGeneratorOptions): GeneratedPassword {
        require(options.length in PasswordGeneratorOptions.MIN_LENGTH..PasswordGeneratorOptions.MAX_LENGTH)
        require(options.groups.isNotEmpty())

        val alphabet = options.groups.joinToString(separator = "") { it.characters }
        val candidate = CharArray(options.length)
        try {
            // Descartar candidatos incompletos conserva la misma probabilidad para todos los válidos.
            do {
                for (index in candidate.indices) {
                    candidate[index] = alphabet[random.nextInt(alphabet.length)]
                }
            } while (options.groups.any { group -> candidate.none { it in group.characters } })

            // Fijar un conjunto distinto en cada una de las primeras posiciones cuenta
            // solo una parte de las contraseñas válidas y da una cota inferior de entropía.
            val entropy = options.groups.sumOf { log2(it.characters.length.toDouble()) } +
                (options.length - options.groups.size) * log2(alphabet.length.toDouble())
            return GeneratedPassword(
                password = candidate.concatToString(),
                strength = evaluatePasswordStrengthUseCase.fromEstimatedEntropy(options.length, entropy)
            )
        } finally {
            candidate.fill('\u0000')
        }
    }
}
