package es.ulpgc.pamn.atalaya.domain.model

/** Conjuntos ASCII disponibles en el generador de contraseñas. */
enum class PasswordCharacterGroup(val characters: String) {
    UPPERCASE("ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
    LOWERCASE("abcdefghijklmnopqrstuvwxyz"),
    DIGITS("0123456789"),
    SYMBOLS("!\"#\$%&'()*+,-./:;<=>?@[\\]^_`{|}~")
}

data class PasswordGeneratorOptions(
    val length: Int = DEFAULT_LENGTH,
    val groups: Set<PasswordCharacterGroup> = PasswordCharacterGroup.entries.toSet()
) {
    companion object {
        const val MIN_LENGTH = 10
        const val MAX_LENGTH = 64
        const val DEFAULT_LENGTH = 20
    }
}

/** Resultado temporal que omite la contraseña de su representación textual. */
class GeneratedPassword(
    val password: String,
    val strength: PasswordStrengthResult
) {
    override fun toString(): String = "GeneratedPassword(strength=$strength)"
}
