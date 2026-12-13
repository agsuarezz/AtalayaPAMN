package es.ulpgc.pamn.atalaya.data.backup

import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory

/** Envoltorio JSON externo (no contiene secretos en claro) del archivo de copia cifrada. */
data class EncryptedBackupEnvelope(
    val format: String,
    val version: Int,
    val kdf: String,
    val iterations: Int,
    val saltBase64: String,
    val encryptedPayload: String
)

/** Carga útil descifrada de una copia de seguridad de Atalaya. */
data class BackupVaultPayload(
    val exportedAtEpochMillis: Long,
    val credentials: List<Credential>
)

/** Excepción de formato al leer un fichero de copia de seguridad no válido o corrupto. */
class BackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Codificador y decodificador JSON en Kotlin puro (RFC 8259) para copias de seguridad cifradas.
 * No depende de `org.json` de Android, lo que permite probar el ciclo completo en tests JVM puros.
 */
object BackupJsonCodec {

    const val FORMAT_ID = "atalaya-backup"
    const val FORMAT_VERSION = 1
    const val KDF_NAME = "PBKDF2WithHmacSHA256"

    fun encodeEnvelope(envelope: EncryptedBackupEnvelope): String = buildString {
        append('{')
        appendField("format", envelope.format); append(',')
        appendNumberField("version", envelope.version.toLong()); append(',')
        appendField("kdf", envelope.kdf); append(',')
        appendNumberField("iterations", envelope.iterations.toLong()); append(',')
        appendField("salt", envelope.saltBase64); append(',')
        appendField("payload", envelope.encryptedPayload)
        append('}')
    }

    fun decodeEnvelope(json: String): EncryptedBackupEnvelope {
        val root = parseJsonObject(json)
        return EncryptedBackupEnvelope(
            format = root.requireString("format"),
            version = root.requireLong("version").toInt(),
            kdf = root.requireString("kdf"),
            iterations = root.requireLong("iterations").toInt(),
            saltBase64 = root.requireString("salt"),
            encryptedPayload = root.requireString("payload")
        )
    }

    fun encodePayload(payload: BackupVaultPayload): String = buildString {
        append('{')
        appendNumberField("exportedAt", payload.exportedAtEpochMillis); append(',')
        append("\"credentials\":[")
        payload.credentials.forEachIndexed { index, credential ->
            if (index > 0) append(',')
            append('{')
            appendField("title", credential.title); append(',')
            appendField("username", credential.username); append(',')
            appendField("password", credential.password); append(',')
            appendField("url", credential.url); append(',')
            appendField("notes", credential.notes); append(',')
            appendField("category", credential.category.name); append(',')
            appendNumberField("createdAt", credential.createdAtEpochMillis); append(',')
            appendNumberField("updatedAt", credential.updatedAtEpochMillis)
            append('}')
        }
        append("]}")
    }

    fun decodePayload(json: String): BackupVaultPayload {
        val root = parseJsonObject(json)
        val exportedAt = root.requireLong("exportedAt")
        val rawCredentials = root.requireList("credentials")
        val credentials = rawCredentials.map { element ->
            @Suppress("UNCHECKED_CAST")
            val map = element as? Map<String, Any?>
                ?: throw BackupFormatException("Elemento de credencial no válido")
            val categoryName = map.requireString("category")
            val category = CredentialCategory.entries.firstOrNull { it.name == categoryName }
                ?: CredentialCategory.OTHER
            Credential(
                id = 0L,
                title = map.requireString("title"),
                username = map.requireString("username"),
                password = map.requireString("password"),
                url = map.optionalString("url"),
                notes = map.optionalString("notes"),
                category = category,
                createdAtEpochMillis = map.requireLong("createdAt"),
                updatedAtEpochMillis = map.requireLong("updatedAt")
            )
        }
        return BackupVaultPayload(exportedAtEpochMillis = exportedAt, credentials = credentials)
    }

    private fun StringBuilder.appendField(name: String, value: String) {
        append('"').append(escapeJson(name)).append("\":\"")
            .append(escapeJson(value)).append('"')
    }

    private fun StringBuilder.appendNumberField(name: String, value: Long) {
        append('"').append(escapeJson(name)).append("\":").append(value)
    }

    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(ch.code))
                } else {
                    append(ch)
                }
            }
        }
    }

    private fun parseJsonObject(json: String): Map<String, Any?> {
        val parser = SimpleJsonParser(json)
        val value = parser.parseRoot()
        @Suppress("UNCHECKED_CAST")
        return value as? Map<String, Any?>
            ?: throw BackupFormatException("Se esperaba un objeto JSON raíz")
    }

    private fun Map<String, Any?>.requireString(key: String): String =
        this[key] as? String ?: throw BackupFormatException("Falta el campo de texto '$key'")

    private fun Map<String, Any?>.optionalString(key: String): String =
        (this[key] as? String) ?: ""

    private fun Map<String, Any?>.requireLong(key: String): Long =
        (this[key] as? Number)?.toLong()
            ?: throw BackupFormatException("Falta el campo numérico '$key'")

    private fun Map<String, Any?>.requireList(key: String): List<Any?> =
        this[key] as? List<Any?> ?: throw BackupFormatException("Falta el array '$key'")

    private class SimpleJsonParser(private val input: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos != input.length) {
                throw BackupFormatException("Contenido inesperado al final del JSON")
            }
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) throw BackupFormatException("Fin inesperado del JSON")
            return when (input[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw BackupFormatException("Carácter JSON no válido en posición $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek('}')) {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek('}') -> {
                        pos++
                        return map
                    }
                    else -> throw BackupFormatException("Se esperaba ',' o '}' en posición $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek(']')) {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek(']') -> {
                        pos++
                        return list
                    }
                    else -> throw BackupFormatException("Se esperaba ',' o ']' en posición $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw BackupFormatException("Escape incompleto")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) {
                                    throw BackupFormatException("Escape unicode incompleto")
                                }
                                val hex = input.substring(pos, pos + 4)
                                pos += 4
                                val code = hex.toIntOrNull(16)
                                    ?: throw BackupFormatException("Escape unicode no válido")
                                sb.append(code.toChar())
                            }
                            else -> throw BackupFormatException("Escape no soportado: \\$esc")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw BackupFormatException("Cadena JSON sin cierre")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek('-')) pos++
            while (pos < input.length && input[pos].isDigit()) pos++
            var isDecimal = false
            if (pos < input.length && input[pos] == '.') {
                isDecimal = true
                pos++
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            val token = input.substring(start, pos)
            return if (isDecimal) {
                token.toDoubleOrNull() ?: throw BackupFormatException("Número inválido: $token")
            } else {
                token.toLongOrNull() ?: throw BackupFormatException("Entero inválido: $token")
            }
        }

        private fun parseBoolean(): Boolean = when {
            input.startsWith("true", pos) -> {
                pos += 4
                true
            }
            input.startsWith("false", pos) -> {
                pos += 5
                false
            }
            else -> throw BackupFormatException("Booleano inválido en posición $pos")
        }

        private fun parseNull(): Any? {
            if (!input.startsWith("null", pos)) {
                throw BackupFormatException("Valor null inválido en posición $pos")
            }
            pos += 4
            return null
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(expected: Char): Boolean = pos < input.length && input[pos] == expected

        private fun expect(expected: Char) {
            if (!peek(expected)) {
                throw BackupFormatException("Se esperaba '$expected' en posición $pos")
            }
            pos++
        }
    }
}
