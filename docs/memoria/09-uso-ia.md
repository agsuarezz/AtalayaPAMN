# 9. Uso de herramientas de IA generativa

De acuerdo con el Proyecto Docente de la asignatura, se declara de forma expresa el uso de herramientas de IA generativa como apoyo durante el desarrollo, manteniendo el registro cronológico detallado en [`docs/uso-ia.md`](../uso-ia.md).

## 9.1 Herramientas empleadas y finalidad

- **Antigravity (asistente IA de desarrollo):** utilizado en el análisis y reparto inicial de tareas, configuración del esqueleto Gradle/Hilt compatible con AGP `9.5.2`, diseño del tema Material 3 accesible, implementación de la capa criptográfica, persistencia Room, autenticación biométrica, CRUD, ajustes completos (HIBP y backup SAF), auditoría WCAG/TalkBack y redacción de documentación y pruebas unitarias/UI.
- **Codex (asistente IA de desarrollo):** utilizado en la implementación de los pasos 6 y 7 (generador de contraseñas uniforme con `SecureRandom`, envoltorio de sensores `callbackFlow`, DataStore de preferencias, `VaultAutoLockViewModel` y pruebas instrumentadas en emulador API 35).

## 9.2 Ejemplos representativos de instrucciones y resultados

| Etapa | Instrucción representativa | Resultado generado | Revisión, adaptación y comprobación del equipo |
| :--- | :--- | :--- | :--- |
| **Análisis y Paso 1** | Definir backlog equilibrado para 2 integrantes, arquitectura por capas, plantillas `.github/` y esqueleto Gradle + tema retro accesible. | Estructura de paquetes, `libs.versions.toml`, `AtalayaTheme`, componentes `Retro*`, `android-ci.yml` y tests base. | Se eligió Room + AES-GCM por campo (Opción A), se ajustó `Shape.kt` al constructor público de Material 3 `Shapes` (`RoundedCornerShape(0.dp)`) y se validó compilación y CI. |
| **Pasos 2–4 (Seguridad y Biometría)** | Implementar derivación PBKDF2, AES-GCM, Keystore con `CryptoObject`, Room con AAD por columna y flujo de alta/desbloqueo. | Primitivas en `core/security/`, `AtalayaDatabase`, `CredentialCryptoMapper`, casos de uso y `AuthScreen`. | Se verificaron parámetros OWASP (`310.000` iteraciones, IV de 12 B), limpieza de `CharArray`/`ByteArray` en `finally`, `Theme.AppCompat` para API 26 y degradación ante `KeyInvalidatedException`. |
| **Pasos 6–7 (Generador y Sensores)** | Implementar RF-07 (generador) y RF-08 a RF-10 (sensores `callbackFlow` y autobloqueo transversal) siguiendo el estilo del proyecto. | `GeneratePasswordUseCase`, `AndroidVaultSensors`, `DataStoreAutoLockSettingsRepository` y `VaultAutoLockViewModel`. | Se probaron umbrales físicos reales en el móvil (`22 m/s²`, `400 ms` boca abajo, proximidad), se trasladó la prueba DataStore a `androidTest` por bloqueo de archivo en Windows y se ejecutaron 97 tests unitarios + 13 instrumentados. |
| **Pasos 8–9 (HIBP, SAF y Accesibilidad)** | Completar ajustes (maestra, HIBP *k-anonymity*, backup SAF) y pulir accesibilidad WCAG AA / TalkBack. | `HibpApiClient`, `BackupJsonCodec`, `SettingsScreen` ampliada, `RetroLogText`, `ScanlineOverlay`, `WcagContrastTest` y `VaultEndToEndFlowTest`. | Se corrigió `checkAvailability()` en `SettingsViewModel`, se añadió `suspendLockForSystemPicker()` para evitar bloqueo al abrir SAF, se validó el contraste ≥ 4,5:1 y se verificó todo en el Galaxy A55 físico (115/115 tests unitarios sin warnings). |

## 9.3 Criterio de supervisión y autoría

Todas las propuestas generadas fueron **revisadas línea a línea, corregidas cuando presentaron errores o avisos, probadas mediante tests automatizados y validadas manualmente en dispositivo real** antes de integrarse mediante Pull Request en `main`. Ambos integrantes comprenden y asumen la responsabilidad técnica sobre la totalidad del código entregado.
