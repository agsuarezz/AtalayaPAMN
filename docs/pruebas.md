# Plan y registro de pruebas — Atalaya

Documento vivo de verificación funcional, criptográfica, de accesibilidad y en dispositivo físico (**PAMN — ULPGC**).

---

## 1. Entorno de pruebas

| Tipo | Entorno / Herramienta | Detalles |
| :--- | :--- | :--- |
| **Tests unitarios JVM** | JUnit 4 + Turbine + MockK + `kotlinx-coroutines-test` | Ejecutados en local (`./gradlew.bat testDebugUnitTest`) y en CI (GitHub Actions Ubuntu + JDK 25). |
| **Dispositivo físico** | Móvil Android 15 (API 35) | Biometría hardware, acelerómetro, sensor de proximidad/orientación y TalkBack (pruebas de campo en Hitos 2 y 3). |
| **Emuladores** | Android Emulator API 26 / API 35+ | Validación de `minSdk = 26` y degradación ante ausencia de hardware biométrico o sensores. |

---

## 2. Casos de prueba automatizados (Unit Tests)

### Paso 1 — Esqueleto base, Dispatchers, UiState y Navegación
| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-01** | `DispatcherProviderTest` | Instancia de `DefaultDispatcherProvider` | Consultar `main`, `io`, `default` | Coinciden con `Dispatchers.Main`, `IO` y `Default` | Pasado (1/1) |
| **UT-02** | `AtalayaDestinationTest` | Enum `AtalayaDestination` | Inspeccionar rutas | Todas son no vacías y sin duplicados | Pasado (1/1) |
| **UT-03** | `UiStateTest` | `MutableStateFlow<UiState<String>>` | Emitir `Loading` → `Success` → `Error` | Turbine recibe los 3 estados en orden exacto | Pasado (1/1) |

### Paso 2 — Capa de cifrado, Keystore y sesión
| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-04** | `EncryptedPayloadTest` | Payloads válidos y corruptos | Serializar/deserializar `v1:iv:ct` y llamar `toString()` | Round-trip exacto; formatos inválidos lanzan `CryptoOperationException`; `toString()` no filtra bytes | Pasado (4/4) |
| **UT-05** | `Pbkdf2KeyDerivationTest` | Contraseña en `CharArray`, sal 16B | Derivar con 1.000 y 310.000 iteraciones y probar entradas inválidas | Clave determinista de 32B, distinta por sal/clave; entradas inseguras rechazadas | Pasado (5/5) |
| **UT-06** | `DefaultAesGcmCipherTest` | Claves de 32B, texto Unicode y AAD | Cifrar, descifrar, alterar 1 bit en IV/ciphertext/AAD o usar clave errónea | Round-trip correcto, IV único por cifrado y `AuthenticationFailedException` ante manipulación | Pasado (6/6) |
| **UT-07** | `VaultSessionManagerTest` | Sesión inicial bloqueada | Observar `isUnlocked`, llamar `unlock`, `withDek` y `lock` | `false -> true -> false`; `withDek` limpia copia temporal; tras `lock` lanza `VaultLockedException` | Pasado (4/4) |
| **UT-08** | `AndroidKeystoreManagerCipherOpsTest` | `Cipher` AES/GCM/NoPadding real | Envolver/desenvolver `DEK` y manipular ciphertext | `DEK` recuperada idéntica; manipulación lanza `AuthenticationFailedException` | Pasado (2/2) |

### Paso 3 — Room y repositorios cifrados
| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-09** | `CredentialCryptoMapperTest` | Credencial completa con Unicode | Mapear `toEntity` / `toDomain`, intercambiar columnas y llamar `toString()` | Ningún texto en claro en entidad; intercambio lanza `AuthenticationFailedException`; `toString()` sin secretos | Pasado (3/3) |
| **UT-10** | `VaultRepositoryImplTest` | DAO mockeado + `VaultSessionManager` real | Guardar/leer con bóveda cerrada y abierta; observar `observeCredentials()` con Turbine | Bloqueada lanza `VaultLockedException` sin tocar DAO; `observeCredentials()` emite `[] -> [credencial] -> []` | Pasado (4/4) |
| **UT-11** | `VaultMetaRepositoryImplTest` | `VaultMetaDao` mockeado | Consultar inicialización, guardar/leer metadatos, actualizar biometría y `toString()` | Delegación correcta en `dispatchers.io` y `toString()` sin sal ni claves | Pasado (3/3) |

### Paso 4 — Alta de contraseña maestra y desbloqueo biométrico
| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-12** | `EvaluatePasswordStrengthUseCaseTest` | Claves vacías, < 10 chars y mixtas largas | Evaluar fortaleza y entropía | `< 10` caracteres queda acotado a `WEAK`/`VERY_WEAK`; claves largas con varias clases alcanzan `STRONG`/`VERY_STRONG` | Pasado (5/5) |
| **UT-13** | `CreateMasterPasswordUseCaseTest` | Contraseña válida ≥ 10 chars, corta o bóveda ya creada | Ejecutar alta de maestra | Rechaza `< 10` o duplicado; guarda sal 16B + `310.000` iteraciones + `DEK` envuelta con AAD, abre sesión y limpia `CharArray` | Pasado (3/3) |
| **UT-14** | `UnlockVaultWithPasswordUseCaseTest` | Bóveda inicializada, vacía o corrupta | Probar clave correcta, errónea y metadatos rotos | Clave correcta abre sesión y limpia `CharArray`; errónea da `InvalidPassword`; rotos dan `CorruptedVault` | Pasado (4/4) |
| **UT-15** | `BiometricAuthUseCasesTest` | `KeystoreManager`, `VaultMetaRepository` y `VaultSessionManager` | Preparar/completar registro, desbloquear, invalidar clave y desactivar | Enuelve/desenvuelve `DEK`; ante `KeyInvalidatedException` borra clave y metadato; `LockVaultUseCase` cierra sesión | Pasado (6/6) |
| **UT-16** | `AuthViewModelTest` | Casos de uso mockeados + Turbine + `StandardTestDispatcher` | Flujos de setup, error de carga, cancelación biométrica, invalidación, lockout y desbloqueo | Emite `Loading -> Success/Error` y eventos `LaunchBiometricPrompt` / `NavigateToVault` limpiando contraseñas tras éxito | Pasado (9/9) |

### Paso 5 — CRUD de credenciales, búsqueda/filtros y portapapeles seguro
| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-17** | `DefaultSecureClipboardManagerTest` | `FakeClipboardBackend` + `StandardTestDispatcher` | Copiar sensible, avanzar 29.999 ms y 1 ms, simular copia externa, reiniciar timer y limpiar | Marca `sensitive = true`, borra exactamente a los 30 s si no cambió, respeta texto ajeno y `clearClipboard` cancela timer | Pasado (5/5) |
| **UT-18** | `ObserveFilteredCredentialsUseCaseTest` | Lista de 3 credenciales en distintas categorías | Buscar por título/usuario/URL/notas/contraseña y filtrar por categoría | Coincidencia case-insensitive en campos no secretos; nunca busca en `password` | Pasado (3/3) |
| **UT-19** | `VaultCrudUseCasesTest` | `VaultRepository` mockeado | Validar, guardar, consultar por ID, eliminar y simular `VaultLockedException` | Recorta campos salvo `password`, conserva `createdAt` al editar y mapea bloqueo/errores | Pasado (4/4) |
| **UT-20** | `VaultListViewModelTest` | `VaultRepository`, `SecureClipboardManager` y `VaultSessionManager` | Filtrar por categoría y búsqueda, copiar contraseña, bloquear bóveda y simular fallo de BD | Emite `Loading -> Success/Error`, muestra aviso de 30 s y al bloquear limpia portapapeles y sesión | Pasado (3/3) |
| **UT-21** | `CredentialDetailViewModelTest` | `SavedStateHandle` con ID existente e inexistente | Cargar, mostrar/ocultar contraseña, copiar sensible, confirmar borrado | Alterna visibilidad, copia con `copySensitive`, elimina tras confirmación y maneja `NotFound` | Pasado (2/2) |
| **UT-22** | `CredentialFormViewModelTest` | Modo creación (`-1L`) y modo edición (`8L`) | Validar campos vacíos, evaluar fortaleza, precargar y guardar | Muestra errores por campo, calcula fortaleza en vivo y conserva `createdAt` al editar | Pasado (2/2) |

### Paso 6 — Generador de contraseñas

| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-23** | `GeneratePasswordUseCaseTest` | Longitudes límite y distintas selecciones | Generar, comparar la estimación de entropía y probar entradas inválidas | Cubre cada conjunto seleccionado, excluye los desactivados y rechaza longitudes fuera de rango o selección vacía | Pasado (4/4) |
| **UT-24** | `GeneratorViewModelTest` | Generador, portapapeles y dispatcher de prueba | Generar, copiar, cambiar opciones y reintentar tras un error | Emite carga, resultado o error, copia como sensible con retardo de 30 s y descarta el resultado anterior al cambiar opciones | Pasado (3/3) |
| **UT-25** | `CredentialFormViewModelTest` | Borrador con una contraseña visible | Aplicar una contraseña generada | Sustituye y oculta la contraseña, actualiza su fortaleza y conserva los demás campos | Pasado (1/1) |

El 13 de diciembre de 2026 se ejecutaron `testDebugUnitTest`, `assembleDebug` y `compileDebugAndroidTestKotlin` en Windows con JDK 25.0.1, Gradle 9.6.0 y SDK 37.0. Pasaron 88 pruebas unitarias y se compilaron el APK y las pruebas de interfaz.

### Paso 7 — Sensores y autobloqueo

| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-26** | `ObserveSensorAutoLockUseCaseTest` | Acelerómetro y proximidad simulados | Emitir picos, inclinar el dispositivo y simular ausencia de un sensor | Detecta la secuencia de agitado, exige estabilidad boca abajo y sigue recogiendo los sensores disponibles | Pasado (3/3) |
| **UT-27** | `VaultAutoLockViewModelTest` | Bóveda abierta, reloj virtual y sensor simulado | Pasar a segundo plano, interactuar antes del límite y cubrir proximidad | Cierra la sesión al salir o vencer el plazo, reinicia el tiempo con la interacción y retira el sensor al bloquear | Pasado (3/3) |
| **UT-28** | `VaultSessionManagerTest` y `DefaultSecureClipboardManagerTest` | Autenticación pendiente y copia sensible marcada | Bloquear, finalizar el intento y recuperar el foco | El intento previo no reabre la sesión. Al limpiar el portapapeles no se borra un clip ajeno | Pasado (3/3 nuevos) |

El 13 de diciembre de 2026 se ejecutaron `testDebugUnitTest`, `assembleDebug` y `connectedDebugAndroidTest` en Windows con JDK 25.0.1, Gradle 9.6.0 y SDK 37.0. Pasaron 97 pruebas unitarias, compiló el APK y pasaron las 13 pruebas instrumentadas en Android 15 (API 35).

### Paso 8 — Ajustes completos, HIBP (k-anonymity) y copia cifrada SAF

| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-29** | `CheckPasswordBreachUseCaseTest` | `HibpRepository` mockeado + SHA-1 conocido | Consultar `"password"`, respuestas con padding `:0`, sin red (`IOException`) y cadena vacía | Envía exactamente prefijo `5BAA6` (5 chars), detecta filtraciones, ignora `:0` y devuelve `NetworkUnavailable` offline | Pasado (4/4) |
| **UT-30** | `HibpApiClientTest` | Prefijos inválidos (hash completo, 4 chars, no hex, vacío) | Invocar `fetchRangeSuffixes` | Rechaza con `IllegalArgumentException` antes de abrir conexión | Pasado (1/1) |
| **UT-31** | `BackupUseCasesTest` | Credenciales con comillas, saltos de línea, barras y Unicode | Exportar, importar con duplicado existente, contraseña errónea, formato inválido, contraseña corta y bóveda bloqueada | Round-trip íntegro sin texto claro en el fichero, omite duplicados, limpia `CharArray` y distingue errores | Pasado (3/3) |
| **UT-32** | `ChangeMasterPasswordUseCaseTest` | Bóveda abierta con metadatos y copia biométrica | Cambiar maestra y verificar desbloqueo con antigua/nueva; probar errores y bloqueo | Re-envuelve misma `DEK` con nueva sal, conserva `biometricWrappedDek`, invalida clave antigua y limpia `CharArray` | Pasado (2/2) |
| **UT-33** | `SettingsViewModelTest` | Casos de uso y repositorios mockeados + Turbine | Desactivar/reactivar biometría, cambiar maestra y coordinar exportar/importar SAF | Emite eventos de enrolamiento/SAF y mensajes de feedback/error correctos | Pasado (3/3) |
| **UT-34** | `CredentialDetailViewModelTest` y `VaultAutoLockViewModelTest` | HIBP en detalle y `suspendLockForSystemPicker` | Comprobar `Compromised`/`Safe`/`NetworkUnavailable` y ciclo SAF `onBackground` | Actualiza `HibpUiState` y suprime exactamente un bloqueo para SAF manteniendo el bloqueo normal posterior | Pasado (2/2 nuevos) |

El 13 de diciembre de 2026 se ejecutaron `testDebugUnitTest`, `assembleDebug` y `compileDebugAndroidTestKotlin`: pasaron las **112 pruebas unitarias** en 31 suites (15 nuevas) y compilaron el APK Debug y los tests instrumentados (`SettingsScreenTest` y `VaultScreensTest` ampliados).

### Paso 9 — Pulido de UI, accesibilidad (WCAG AA, TalkBack) y tests finales

| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **UT-35** | `WcagContrastTest` | Todos los pares texto/fondo de `Color.kt` (incluyendo deshabilitado al 85 %) | Calcular relación de contraste W3C WCAG 2.1 | Todos los pares cumplen `>= 4.5:1` | Pasado (1/1) |
| **UT-36** | `RetroLogTextTest` | Mensajes con `[OK]`, `[INFO]`, `[ERROR]`, `[AVISO]` y texto plano | Invocar `stripTerminalPrefix` | TalkBack recibe el texto limpio sin corchetes ni prefijos decorativos | Pasado (1/1) |
| **UT-37** | `VaultEndToEndFlowTest` | Criptografía real (PBKDF2 310.000 iteraciones + AES-GCM + AAD + sesión + portapapeles 30 s + backup SAF) | Recorrido completo: maestra → alta/edición → búsqueda → copia 30 s → exportar → cambiar maestra → bloquear → desbloquear → borrar → importar | Todo el ciclo extremo a extremo pasa íntegro con datos cifrados en reposo | Pasado (1/1) |

El 13 de diciembre de 2026 se ejecutaron `testDebugUnitTest`, `assembleDebug` y `compileDebugAndroidTestKotlin` sin warnings de compilación Kotlin: pasaron las **115 pruebas unitarias** en 34 suites (0 fallos, 0 omitidos) y compilaron el APK Debug y todas las pruebas instrumentadas (`DataStoreAutoLockSettingsRepositoryTest` y `SettingsScreenTest` ampliados con `scanlinesEnabled`).

### Pruebas de interfaz Compose (`androidTest`)
| ID | Caso | Condición | Acción | Resultado esperado | Estado |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **IT-01** | `AuthScreenTest` | `AuthScreenContent` en modo Setup, Unlock (con/sin biometría) y Error | Renderizar y pulsar acciones con `createComposeRule()` | Muestra campos/fortaleza/opción biométrica, oculta botón biométrico si no disponible y dispara callbacks | Pasado (4/4, API 35) |
| **IT-02** | `VaultScreensTest` | `VaultListScreenContent`, `CredentialDetailScreenContent` y `CredentialFormScreenContent` | Renderizar lista, detalle con diálogo de borrado y formulario de alta | Muestra credenciales, máscara de contraseña, diálogo de confirmación y dispara callbacks accesibles, incluida la apertura del generador | Pasado (3/3, API 35) |
| **IT-03** | `GeneratorScreenTest` | Consola con y sin conjuntos seleccionados | Generar, copiar y aplicar | Sin conjuntos se deshabilita la generación. Al generar se muestra el resultado y se invocan las acciones de copia y aplicación desde los botones | Pasado (2/2, API 35) |
| **IT-04** | `SettingsScreenTest` | Ajustes con sensor de proximidad ausente | Seleccionar un gesto y un tiempo de inactividad | La opción de proximidad se deshabilita con explicación. Las opciones disponibles emiten el cambio seleccionado | Pasado (1/1, API 35) |
| **IT-05** | `ExampleInstrumentedTest` | Actividad real iniciada con Hilt | Pasar la actividad a segundo plano y volver | Arranca y se reanuda con `FLAG_SECURE` activo | Pasado (1/1 nuevo, API 35) |
| **IT-06** | `DataStoreAutoLockSettingsRepositoryTest` | Fichero temporal nuevo en Android | Cambiar un gesto y el tiempo a la vez. Volver a abrir el almacén | Los dos ajustes persisten y los valores iniciales coinciden con los configurados | Pasado (1/1, API 35) |

El 13 de diciembre de 2026, `connectedDebugAndroidTest` pasó las 10 pruebas instrumentadas (9 de interfaz y 1 sobre el identificador de paquete) en un emulador Android 15 (API 35, x86_64).

---

## 3. Pruebas manuales y en dispositivo físico

El grupo realizó las pruebas físicas registradas el 13 de diciembre de 2026 con un Samsung Galaxy A55 (`SM-A556B`, Android 15).

| ID | Área | Condición | Acción | Resultado esperado | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **PT-01** | Keystore y biometría | Tres huellas registradas y biometría habilitada en la bóveda tras el alta. | Desbloquear con huella. Comparar el siguiente acceso tras borrar una huella con la app en segundo plano y con la app cerrada. | La huella válida desbloquea. Si falla el acceso biométrico, queda disponible la contraseña maestra. | El desbloqueo inicial funcionó. Con la app en segundo plano el acceso biométrico se bloqueó al borrar una huella. Tras cerrar la app y conservar dos huellas válidas, siguió disponible. |
| **PT-02** | Sensores físicos | Bóveda desbloqueada y gestos activados en Ajustes. | Agitar, colocar boca abajo y cubrir proximidad. Repetir con los gestos desactivados. | Cada gesto habilitado bloquea al detectarse. Con los gestos desactivados la bóveda sigue abierta. | Los tres gestos bloquearon la bóveda al habilitarlos. Tras desactivarlos dejaron de provocar el bloqueo. |
| **PT-03** | Accesibilidad TalkBack | TalkBack activo en Android 15. | Recorrer pantallas y diálogos, leer el campo de contraseña y probar con animaciones reducidas. | Las etiquetas, alertas y estados de campos se anuncian con claridad y los adornos se omiten. | TalkBack omitió los adornos y anunció «Contraseña oculta». Los controles funcionaron con animaciones reducidas. |
| **PT-04** | Recorrido completo | Instalación de demostración, credenciales ficticias y selector de documentos disponible. | Dar de alta la bóveda, probar el CRUD y el portapapeles, abrir Recientes, intentar una captura, consultar HIBP con y sin Wi-Fi, cambiar la maestra y exportar e importar una copia. | La bóveda permite el CRUD. El portapapeles se limpia a los 30 s. Android oculta el contenido privado. HIBP muestra el resultado o el aviso sin conexión y la copia permite restaurar los datos. | Se completó el CRUD, se limpiaron los datos copiados a los 30 s, se bloqueó la captura y se ocultó la miniatura. HIBP mostró ambos avisos y la copia se restauró mediante SAF. |

El caso planificado de añadir una huella y provocar la invalidación de la clave se registra aparte del escenario físico documentado en PT-01, que compara la eliminación de una huella. La prueba unitaria de biometría cubre el tratamiento de la clave invalidada.

---

## 4. Registro de incidencias detectadas y correcciones

- **INC-01 (Paso 1):** `Shape.kt` no compilaba con Material 3 de Compose BOM `2026.02.01` porque el constructor de 8 argumentos de `Shapes` es `internal` y `RectangleShape` no implementa `CornerBasedShape`. **Corrección:** sustituido por `RoundedCornerShape(0.dp)` en los 5 argumentos públicos de `Shapes`.
- **INC-02 (Paso 4):** En `AuthViewModelTest`, `coVerify { disableBiometricsUseCase() }` fallaba por milisegundos de diferencia en el argumento por defecto `nowEpochMillis = System.currentTimeMillis()`. **Corrección:** verificación mediante `disableBiometricsUseCase(any())`.
- **CI (base del Paso 6).** El [run 9 de Android CI](https://github.com/agsuarezz/AtalayaPAMN/actions/runs/49026235240) ejecutó `testDebugUnitTest` y `assembleDebug` correctamente en `main` (`d154e73`). Quedaron avisos de Kotlin en `BiometricAvailability.kt` y de GitHub Actions sobre Node.js 20 y `setup-java@v4`.
- **INC-03 (Paso 7).** La prueba de persistencia con DataStore para Android falló al sustituir el fichero temporal en la JVM de Windows. Se trasladó a `androidTest` para comprobar los dos guardados y la reapertura sobre el sistema de archivos de Android.
