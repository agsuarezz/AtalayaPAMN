# 7. Pruebas y validación

La estrategia de verificación combina **pruebas unitarias deterministas en JVM** (ejecutadas también en GitHub Actions), **pruebas instrumentadas en emulador Android 15** y **validación manual completa en dispositivo físico** (`Samsung Galaxy A55`, modelo `SM-A556B`, Android 15). El registro detallado se mantiene en [`docs/pruebas.md`](../pruebas.md).

## 7.1 Pruebas unitarias automatizadas (JVM)

En la compilación final (`./gradlew.bat testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin --no-daemon`) pasaron **115 pruebas unitarias distribuidas en 34 suites**, con **0 fallos, 0 errores, 0 omitidos y 0 warnings de Kotlin**:

| Bloque | Suites representativas | Qué verifican | Total tests |
| :--- | :--- | :--- | :---: |
| **Base y UI/Estado** | `DispatcherProviderTest`, `AtalayaDestinationTest`, `UiStateTest`, `WcagContrastTest`, `RetroLogTextTest` | Dispatchers, rutas únicas, flujo `Loading/Success/Error`, contraste WCAG ≥ 4,5:1 en 15 pares y limpieza de prefijos TalkBack. | **5** |
| **Criptografía y sesión** | `EncryptedPayloadTest`, `Pbkdf2KeyDerivationTest`, `DefaultAesGcmCipherTest`, `VaultSessionManagerTest`, `AndroidKeystoreManagerCipherOpsTest`, `DefaultSecureClipboardManagerTest` | Round-trip AES-GCM, fallo por manipulación de IV/ciphertext/AAD, PBKDF2 310.000 iteraciones, limpieza `DEK` y token de portapapeles a 30 s. | **28** |
| **Persistencia Room** | `CredentialCryptoMapperTest`, `VaultRepositoryImplTest`, `VaultMetaRepositoryImplTest` | Cifrado por columna, fallo AAD ante intercambio de columnas, `observeCredentials()` emite `[]` al bloquear y `toString()` sin secretos. | **10** |
| **Autenticación y biometría** | `EvaluatePasswordStrengthUseCaseTest`, `CreateMasterPasswordUseCaseTest`, `UnlockVaultWithPasswordUseCaseTest`, `BiometricAuthUseCasesTest`, `AuthViewModelTest` | Validación de maestra ≥ 10 chars, limpieza de `CharArray`, manejo de `KeyInvalidatedException`, errores y cancelación biométrica. | **27** |
| **CRUD y Generador** | `ObserveFilteredCredentialsUseCaseTest`, `VaultCrudUseCasesTest`, `VaultListViewModelTest`, `CredentialDetailViewModelTest`, `CredentialFormViewModelTest`, `GeneratePasswordUseCaseTest`, `GeneratorViewModelTest` | Búsqueda sin leer `password`, validaciones, borrado confirmado, generación uniforme con `SecureRandom` y aplicación al formulario. | **20** |
| **Sensores, HIBP, Backup y E2E** | `ObserveSensorAutoLockUseCaseTest`, `VaultAutoLockViewModelTest`, `HibpApiClientTest`, `CheckPasswordBreachUseCaseTest`, `BackupUseCasesTest`, `ChangeMasterPasswordUseCaseTest`, `SettingsViewModelTest`, `VaultEndToEndFlowTest` | Umbrales de agitado/boca abajo/proximidad, inactividad y SAF, prefijo HIBP de 5 chars y modo offline, round-trip backup cifrado, rotación de maestra y flujo E2E real. | **25** |

## 7.2 Pruebas instrumentadas (`androidTest`)

Con `connectedDebugAndroidTest` en emulador Android 15 (API 35, `x86_64`) se ejecutaron con éxito las pruebas de interfaz Compose y persistencia real (`AuthScreenTest`, `VaultScreensTest`, `GeneratorScreenTest`, `SettingsScreenTest`, `DataStoreAutoLockSettingsRepositoryTest` y `ExampleInstrumentedTest` verificando `FLAG_SECURE` al reanudar), además de validarse la compilación tras la ampliación de `scanlinesEnabled` en el Paso 9 (`compileDebugAndroidTestKotlin`).

## 7.3 Validación en dispositivo físico (Samsung Galaxy A55 — Android 15)

| ID | Área probada | Acción ejecutada en `SM-A556B` | Resultado obtenido (13/12/2026) |
| :--- | :--- | :--- | :--- |
| **PT-01** | Keystore + Biometría | Alta, desbloqueo con huella y eliminación de 1 de 3 huellas (con app cerrada vs en segundo plano). | Desbloqueo correcto; al borrar huella con app en segundo plano impidió el acceso biométrico. Al cerrar completamente y dejar 2 de 3 huellas válidas, Android Keystore mantuvo la clave porque `setInvalidatedByBiometricEnrollment(true)` invalida al *añadir* nuevas huellas, no al borrar dejando otras válidas. |
| **PT-02** | Sensores físicos | Activar y probar agitado, boca abajo y proximidad; repetir con los gestos desactivados en Ajustes. | Los tres sensores bloquearon la bóveda inmediatamente al activarse y dejaron de bloquear al desactivarlos. |
| **PT-03** | Accesibilidad TalkBack | Activar TalkBack en el terminal y recorrer pantallas principales y sistema. | Lectura limpia sin deletrear adornos (`>`, `[ ]`, `[OK]`), máscara anunciada como «Contraseña oculta» y control correcto con animaciones reducidas. |
| **PT-04** | Recorrido E2E y fugas | Alta maestra, CRUD, copia 30 s, intento de captura/`Recientes`, HIBP (Wi-Fi y Modo avión), cambio maestra, export/import SAF y CRT. | Todo el flujo funcionó correctamente: captura bloqueada, miniatura oculta en recientes, limpieza a 30 s, aviso HIBP offline/comprometida y restauración íntegra vía SAF. |

## 7.4 Errores detectados y correcciones relevantes

- **INC-01 (Paso 1):** `Shape.kt` no compilaba con Material 3 de Compose BOM `2026.02.01` porque el constructor de 8 parámetros de `Shapes` es `internal` y `RectangleShape` no implementa `CornerBasedShape`. Se corrigió usando `RoundedCornerShape(0.dp)` en los 5 argumentos públicos.
- **INC-02 (Paso 4):** `coVerify` en `AuthViewModelTest` fallaba por milisegundos en el timestamp por defecto `nowEpochMillis`; se parametrizó el verificador con `any()`.
- **INC-03 (Paso 7):** la prueba de persistencia DataStore fallaba al reemplazar el archivo temporal en JVM sobre Windows; se trasladó a `androidTest` sobre el sistema de archivos real de Android.
- **INC-04 (Paso 9):** se eliminaron los avisos de compilación Kotlin `KT-73255` aplicando `@param:ApplicationContext` en `AndroidBiometricAvailabilityChecker` y `AndroidClipboardBackend`.
