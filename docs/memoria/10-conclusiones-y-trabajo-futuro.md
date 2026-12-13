# 10. Conclusiones y trabajo futuro

## 10.1 Valoración del cumplimiento de objetivos

Atalaya cumple íntegramente los objetivos planteados al inicio del proyecto y los **14 requisitos funcionales (`RF-01`–`RF-14`)** junto con los **10 requisitos no funcionales (`RNF-01`–`RNF-10`)**:

- **Recorrido completo operativo y *offline-first*:** desde la secuencia inicial de arranque y alta de contraseña maestra hasta la gestión diaria de credenciales, generación de claves fuertes, auditoría opcional HIBP y copia de seguridad cifrada sin dependencia de servidores.
- **Seguridad nativa y física integrada:** combina `PBKDF2WithHmacSHA256`, `AES/GCM/NoPadding` con AAD por columna, `BiometricPrompt.CryptoObject` sobre `AndroidKeyStore`, `FLAG_SECURE`, portapapeles sensible a 30 s, limpieza de `DEK` al bloquear y sensores físicos (`callbackFlow`).
- **Calidad técnica y accesibilidad verificadas:** 115 pruebas unitarias en 34 suites con 0 fallos ni warnings Kotlin, integración continua en GitHub Actions, validación matemática de contraste WCAG AA y pruebas en dispositivo físico Android 15 (incluyendo TalkBack).

## 10.2 Dificultades encontradas y aprendizajes

1. **Compatibilidad de versiones modernas (`AGP 9.5.2` + `Material 3`):** la actualización del constructor de `Shapes` en Compose BOM `2026.02.01` obligó a sustituir `RectangleShape` por `RoundedCornerShape(0.dp)`, y el diálogo biométrico desde API 26 exigió que `MainActivity` heredara de `FragmentActivity` con tema padre `Theme.AppCompat.NoActionBar`.
2. **Interacción entre ciclo de vida Android y funciones del sistema:** abrir el selector de archivos SAF dispara `onStop()` en la actividad anfitriona, lo que provocaba el autobloqueo inmediato antes de completar la exportación o importación. Se resolvió con `suspendLockForSystemPicker()` para suprimir exactamente una transición autorizada.
3. **Comportamiento real de `AndroidKeyStore` en hardware (Galaxy A55):** las pruebas físicas permitieron comprobar en la práctica que `setInvalidatedByBiometricEnrollment(true)` invalida la clave al *añadir* nuevas huellas, pero no al *eliminar* una cuando quedan otras válidas registradas.
4. **Accesibilidad en estéticas temáticas:** mantener una interfaz retro de consola sin perjudicar la lectura en voz alta requirió ocultar adornos decorativos (`>`, `[ ]`, `[OK]`) y verificar matemáticamente el contraste en estados deshabilitados.

## 10.3 Limitaciones actuales

- **Metadatos estructurales en SQLite:** al usar Room estándar con cifrado por campo (en lugar de SQLCipher), un atacante con acceso al fichero `.db` puede conocer el número de registros y las marcas temporales `created_at` / `updated_at`, aunque no su contenido.
- **Ausencia de recuperación de contraseña maestra:** por diseño *zero-knowledge* local, olvidar la contraseña maestra sin tener biometría activa ni copia de seguridad impide descifrar la bóveda.
- **Dependencia del entorno hardware en biometría/sensores:** la sensibilidad de los sensores varía ligeramente entre fabricantes y requiere dispositivos con hardware `BIOMETRIC_STRONG` para habilitar la biometría.

## 10.4 Mejoras y trabajo futuro (fuera de la versión `v1.0.0`)

- Integrar el servicio nativo **`AutofillService`** de Android para rellenar credenciales directamente en navegadores y otras aplicaciones tras autenticar la sesión.
- Añadir **generador TOTP (2FA)** almacenando semillas cifradas en la misma bóveda local.
- Incorporar **migraciones automáticas de Room** con pruebas de migración si en futuras versiones evoluciona el esquema de tablas.
- Evaluar soporte opcional de **Argon2id** nativo (JNI) como alternativa configurable a `PBKDF2WithHmacSHA256` para incrementar la resistencia frente a hardware dedicado.
