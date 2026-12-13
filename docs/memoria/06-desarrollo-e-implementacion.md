# 6. Desarrollo e implementación

## 6.1 Estructura de carpetas y paquetes

Todo el código fuente reside en un único módulo Gradle (`:app`) bajo el espacio de nombres `es.ulpgc.pamn.atalaya`:

```text
es.ulpgc.pamn.atalaya/
├── AtalayaApp.kt               # @HiltAndroidApp
├── MainActivity.kt             # FragmentActivity, FLAG_SECURE, ScanlineOverlay
├── core/
│   ├── dispatchers/            # DispatcherProvider e implementación
│   └── security/               # PBKDF2, AES-GCM, Keystore, Session, Portapapeles
├── di/                         # AppModule, DatabaseModule, Repository, Security
├── domain/
│   ├── model/                  # Credential, VaultMetadata, AutoLockSettings, etc.
│   ├── repository/             # Interfaces Vault, VaultMeta, AutoLock, Hibp
│   ├── sensor/                 # VaultSensors y AccelerationSample
│   └── usecase/                # Auth, Biometría, CRUD, Generador, Sensores, HIBP, SAF
├── data/
│   ├── local/{db,dao,entity}/  # AtalayaDatabase, DAOs y entidades cifradas Room
│   ├── backup/                 # BackupJsonCodec (JSON RFC 8259 en Kotlin puro)
│   ├── remote/                 # HibpApiClient (HttpsURLConnection)
│   ├── repository/             # Implementaciones y CredentialCryptoMapper
│   └── sensor/                 # AndroidVaultSensors (callbackFlow)
└── ui/
    ├── theme/                  # Color, Type (JetBrains Mono), Shape (0 dp), Theme
    ├── components/             # RetroButton, TextField, Card, TopBar, LogText, CRT
    ├── state/                  # UiState (Loading / Success / Error)
    ├── navigation/             # AtalayaDestination, NavGraph, VaultAutoLockVM
    └── screens/                # boot, auth, vault, generator, settings
```

## 6.2 Stack tecnológico y librerías principales

| Tecnología / Librería | Versión | Función en Atalaya |
| :--- | :---: | :--- |
| **Kotlin / AGP / Gradle** | `2.2.10` / `9.5.2` / `9.6.0` | Lenguaje principal y compilación (`minSdk = 26`, `targetSdk = 37`). |
| **Jetpack Compose BOM + Material 3** | `2026.02.01` | UI declarativa y sistema de diseño retro personalizado. |
| **Navigation Compose** | `2.10.2` | Grafo de 7 pantallas con limpieza de pila al bloquear. |
| **Dagger Hilt + KSP** | `2.60.1` / `2.3.12` | Inyección de dependencias en `SingletonComponent` y `ViewModel`. |
| **Room (`runtime`, `ktx`, `compiler`)** | `2.8.5` | Persistencia SQLite local cifrada por campo. |
| **DataStore Preferences** | `1.3.0` | Almacenamiento asíncrono de ajustes de sensores, inactividad y *scanlines*. |
| **AndroidX Biometric** | `1.1.0` | Autenticación `BIOMETRIC_STRONG` con `BiometricPrompt.CryptoObject`. |
| **AndroidX Lifecycle + Coroutines** | `2.11.1` / `1.11.0` | `StateFlow`, `SharedFlow`, `collectAsStateWithLifecycle` y `callbackFlow`. |
| **JUnit / MockK / Turbine** | `4.13.2` / `1.14.12` / `1.2.1` | Pruebas unitarias deterministas y verificación de `Flow`. |

## 6.3 Programación asíncrona y gestión del estado

1. **Dispatchers inyectables (`DispatcherProvider`):** toda derivación PBKDF2, cifrado AES-GCM, generación uniforme de contraseñas, cálculo SHA-1 y parseo JSON corre en `dispatchers.default`, mientras que Room, DataStore y HTTPS se ejecutan en `dispatchers.io`, manteniendo el hilo principal libre de bloqueos.
2. **Reactividad con `Flow` y `StateFlow`:**
   - `VaultListViewModel` combina el flujo reactivo cifrado de Room (`observeCredentials()`) con los flujos locales de búsqueda, categoría y avisos mediante `combine` + `stateIn(SharingStarted.WhileSubscribed(5_000L))`.
   - `VaultAutoLockViewModel` combina `inForeground` e `isUnlocked` con `collectLatest` para abrir en paralelo las corrutinas de escucha de sensores (`watchSensors()`) y temporizador de inactividad (`watchInactivity()`), cancelándolas automáticamente al bloquear o salir de primer plano.

## 6.4 Sensores nativos mediante `callbackFlow`

[`AndroidVaultSensors`](../../app/src/main/java/es/ulpgc/pamn/atalaya/data/sensor/AndroidVaultSensors.kt) envuelve `SensorManager` en un `callbackFlow` que registra el `SensorEventListener` solo mientras existe un colector activo y garantiza su desregistro en `awaitClose`:

```kotlin
private fun <T> events(sensor: Sensor?, delay: Int, sample: (SensorEvent) -> T): Flow<T> =
    callbackFlow {
        val sensorManager = manager
        if (sensorManager == null || sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) { trySend(sample(event)) }
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        if (!sensorManager.registerListener(listener, sensor, delay)) close()
        awaitClose { sensorManager.unregisterListener(listener) }
    }
```

Sobre estos flujos, `ObserveSensorAutoLockUseCase` distingue gestos reales de falsos positivos:
- **Agitado (`SHAKE`):** exige dos picos con módulo de aceleración ≥ `22 m/s²` (bajando antes por debajo de `15 m/s²`) separados entre `100 ms` y `700 ms`.
- **Boca abajo (`FACE_DOWN`):** exige `z` entre `-12` y `-8 m/s²` con `|x|, |y| < 3.5 m/s²` mantenido durante al menos `400 ms`.
- **Bolsillo (`POCKET`):** reacciona al sensor de proximidad cuando la distancia es menor que `min(maximumRange, 5 cm)`.

## 6.5 Funciones críticas de seguridad y servicios externos

- **Biometría ligada a hardware (`BiometricPromptHelper`):** limita `setAllowedAuthenticators` a `BIOMETRIC_STRONG` y exige un `CryptoObject(cipher)` inicializado desde `AndroidKeystoreManager`. Si el usuario añade una huella nueva, Keystore lanza `KeyPermanentlyInvalidatedException`, se limpia la clave/metadato biométrico y se degrada a contraseña maestra.
- **Portapapeles sensible (`DefaultSecureClipboardManager`):** añade `EXTRA_IS_SENSITIVE` al `ClipData`, programa limpieza a los `30 s` verificando el token de copia actual para no borrar texto ajeno copiado después, y reintenta limpiar al recuperar el foco en `onWindowFocusChanged` si Android restringió el acceso en segundo plano.
- **Auditoría HIBP (*k-anonymity*):** `CheckPasswordBreachUseCase` calcula `SHA-1` en local y `HibpApiClient` valida por expresión regular (`^[0-9A-F]{5}$`) que solo se envían 5 caracteres hexadecimales a `https://api.pwnedpasswords.com/range/{prefix}` con cabecera `Add-Padding: true` y `usesCleartextTraffic="false"`.
- **Copia cifrada SAF (`BackupJsonCodec`):** serializa/deserializa JSON RFC 8259 en Kotlin puro (testable en JVM sin dependencias externas) y `VaultAutoLockViewModel.suspendLockForSystemPicker()` evita que el selector de documentos del sistema dispare el bloqueo por `onStop()` únicamente durante esa transición controlada.
