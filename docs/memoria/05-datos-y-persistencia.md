# 5. Gestión y persistencia de datos

## 5.1 Estrategia general de datos y seguridad

Atalaya separa estrictamente el **material sensible** (credenciales y claves), las **preferencias no sensibles** (sensores, tiempo de inactividad y *scanlines*) y el **estado volátil de sesión**:

1. **Base de datos Room cifrada por campo (`atalaya_vault.db`):** se descartó SQLCipher (ADR-001) en favor de Room `2.8.5` estándar con cifrado individual por columna mediante `AES/GCM/NoPadding` (clave de 256 bits, IV aleatorio de 96 bits generado con `SecureRandom` en cada cifrado y tag de autenticación de 128 bits). Esto permite integrar directamente `BiometricPrompt.CryptoObject` sin librerías nativas `.so` ni cajas negras.
2. **Esquema de dos claves (`DEK` + `KEK`):** las credenciales se cifran con una clave aleatoria de datos (`DEK`, 32 bytes) y la `DEK` se almacena envuelta en dos copias independientes: `master_wrapped_dek`, cifrada con la clave derivada de la contraseña maestra mediante `PBKDF2WithHmacSHA256` (`310.000` iteraciones, sal aleatoria de 16 bytes) y AAD `"vault:master_wrapped_dek"`; y `biometric_wrapped_dek` (opcional), cifrada directamente con una clave simétrica hardware en `AndroidKeyStore` (`setUserAuthenticationRequired(true)`, `AUTH_BIOMETRIC_STRONG` en API 30+ y `setInvalidatedByBiometricEnrollment(true)`). Al cambiar la contraseña maestra (`ChangeMasterPasswordUseCase`) solo se re-envuelve la `DEK` con una sal nueva, sin re-cifrar las filas de Room ni invalidar la biometría.
3. **Preferencias DataStore (`auto_lock`):** guarda exclusivamente las banderas booleanas de sensores, el enumerado `InactivityTimeout` y `scanlinesEnabled`, sin ningún secreto.

## 5.2 Modelo relacional en Room

```text
+-----------------------------------+       +--------------------------------------+
|          vault_metadata           |       |             credentials              |
+-----------------------------------+       +--------------------------------------+
| PK id : Int = 1 (singleton)       |       | PK id : Long (autoGenerate)          |
|    salt_base64 : String           |       |    encrypted_title : String (AAD)    |
|    kdf_iterations : Int           |       |    encrypted_username : String (AAD) |
|    master_wrapped_dek : String    |       |    encrypted_password : String (AAD) |
|    biometric_wrapped_dek : String?|       |    encrypted_url : String (AAD)      |
|    created_at : Long              |       |    encrypted_notes : String (AAD)    |
|    updated_at : Long              |       |    encrypted_category : String (AAD) |
+-----------------------------------+       |    created_at : Long                 |
                                            |    updated_at : Long                 |
                                            +--------------------------------------+
```

### Protección contra intercambio de columnas (AAD) y serialización
Cada valor cifrado se guarda con formato `"v1:<Base64(iv)>:<Base64(ciphertext)>"` (`EncryptedPayload`). [`CredentialCryptoMapper`](../../app/src/main/java/es/ulpgc/pamn/atalaya/data/repository/CredentialCryptoMapper.kt) vincula cada columna con un AAD fijo (`"credential:title"`, `"credential:username"`, `"credential:password"`, etc.), de modo que copiar el contenido cifrado de una columna a otra en SQLite provoca un `AEADBadTagException` al descifrar. Asimismo, `DatabaseModule` omite intencionadamente `fallbackToDestructiveMigration()` para no destruir silenciosamente los datos del usuario ante inconsistencias.

## 5.3 Gestión de la sesión en memoria y prevención de fugas

[`VaultSessionManager`](../../app/src/main/java/es/ulpgc/pamn/atalaya/core/security/VaultSessionManager.kt) mantiene la `DEK` únicamente en RAM mientras `isUnlocked` es `true`:

```kotlin
fun <T> withDek(block: (ByteArray) -> T): T {
    val dekCopy = synchronized(lockObj) {
        val current = activeDek ?: throw CryptoException.VaultLockedException()
        current.copyOf()
    }
    return try {
        block(dekCopy)
    } finally {
        dekCopy.fill(0)
    }
}
```

- **Protección frente a autenticación tardía:** `beginUnlock()` genera un identificador `lockGeneration`; si el usuario pasa la app a segundo plano mientras se ejecuta PBKDF2 o el diálogo biométrico, `lock()` incrementa la generación y deshabilita el desbloqueo pendiente, impidiendo abrir la sesión al terminar la operación en curso.
- **Cierre reactivo de flujos:** `VaultRepositoryImpl.observeCredentials()` usa `sessionManager.isUnlocked.flatMapLatest`, emitiendo inmediatamente `emptyList()` cuando la sesión se bloquea.
- **Copias de seguridad del sistema deshabilitadas:** `AndroidManifest.xml` fija `android:allowBackup="false"` y tanto `backup_rules.xml` como `data_extraction_rules.xml` excluyen `root`, `database` y `sharedpref`.
- **Portabilidad controlada (SAF):** `ExportVaultBackupUseCase` e `ImportVaultBackupUseCase` generan e interpretan un JSON externo cifrado con contraseña elegida por el usuario (`PBKDF2WithHmacSHA256` + `AES/GCM/NoPadding`, AAD `"atalaya:backup:v1"`, límite de 5 MiB al importar).
