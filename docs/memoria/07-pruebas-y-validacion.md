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

El grupo registró los siguientes resultados el 13/12/2026 en el modelo `SM-A556B`.

| Caso | Condición inicial | Acción ejecutada | Resultado esperado | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- |
| **PT-01. Biometría** | Tres huellas registradas en Android y biometría habilitada en la bóveda tras el alta. | Desbloquear con huella. Comparar el siguiente acceso tras borrar una huella con la app en segundo plano y con la app cerrada. | Una huella válida permite el desbloqueo. Si el acceso biométrico falla, la bóveda permanece bloqueada y ofrece el acceso con la contraseña maestra. | El desbloqueo inicial funcionó. Con la app en segundo plano, el acceso biométrico se bloqueó al borrar una huella. Tras cerrar la app y conservar dos huellas válidas, el acceso siguió disponible. |
| **PT-02. Sensores** | Bóveda desbloqueada y gestos activados en Ajustes. | Agitar, poner el teléfono boca abajo y cubrir el sensor de proximidad. Repetir con los gestos desactivados. | Cada gesto bloquea la bóveda si está habilitado. Con los gestos desactivados la bóveda sigue abierta. | El bloqueo se produjo con los tres gestos habilitados. Al desactivarlos dejaron de provocar el bloqueo. |
| **PT-03. TalkBack** | TalkBack activo en Android 15. | Recorrer las pantallas principales, los campos de contraseña y los diálogos del sistema. Probar también con animaciones reducidas. | Las etiquetas, alertas y estados de campos se anuncian con claridad. Los adornos quedan excluidos de la lectura. | TalkBack omitió los adornos y anunció «Contraseña oculta». Los controles siguieron funcionando con animaciones reducidas. |
| **PT-04. Recorrido completo** | Instalación de demostración, credenciales ficticias y selector de documentos disponible. | Dar de alta la bóveda, crear, editar y borrar datos, copiar una contraseña, probar capturas y Recientes, consultar HIBP con y sin Wi-Fi, cambiar la maestra y exportar e importar una copia. | La bóveda permite el CRUD. El portapapeles se limpia a los 30 s. Android oculta el contenido privado. HIBP informa del resultado o de la falta de conexión y la copia restaura los datos guardados. | El flujo se completó. La captura se bloqueó, la miniatura quedó oculta y el portapapeles se limpió a los 30 s. HIBP mostró el aviso correspondiente en ambos escenarios y la copia se restauró mediante SAF. |

## 7.4 Errores detectados y correcciones relevantes

- **INC-01 (Paso 1):** `Shape.kt` no compilaba con Material 3 de Compose BOM `2026.02.01` porque el constructor de 8 parámetros de `Shapes` es `internal` y `RectangleShape` no implementa `CornerBasedShape`. Se corrigió usando `RoundedCornerShape(0.dp)` en los 5 argumentos públicos.
- **INC-02 (Paso 4):** `coVerify` en `AuthViewModelTest` fallaba por milisegundos en el timestamp por defecto `nowEpochMillis`; se parametrizó el verificador con `any()`.
- **INC-03 (Paso 7):** la prueba de persistencia DataStore fallaba al reemplazar el archivo temporal en JVM sobre Windows; se trasladó a `androidTest` sobre el sistema de archivos real de Android.
- **INC-04 (Paso 9):** se eliminaron los avisos de compilación Kotlin `KT-73255` aplicando `@param:ApplicationContext` en `AndroidBiometricAvailabilityChecker` y `AndroidClipboardBackend`.
