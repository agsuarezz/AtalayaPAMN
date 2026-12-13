# 4. Arquitectura de la aplicación

## 4.1 Justificación del patrón arquitectónico

Atalaya implementa una arquitectura **MVVM (*Model-View-ViewModel*) estructurada por capas (`ui`, `domain`, `data`, `core`)** dentro de un único módulo Gradle (`:app`). Esta organización se alinea con la guía oficial de arquitectura Android y responde a tres necesidades clave del proyecto:

1. **Aislamiento de la lógica criptográfica y de negocio:** la capa `domain` está escrita en Kotlin puro (salvo anotaciones estándar `@Inject`) y no depende de Compose, Room ni del sistema de sensores.
2. **Flujo unidireccional de datos (*UDF*):** la UI observa `StateFlow<UiState<T>>` (`Loading`, `Success`, `Error`) y consume eventos efímeros (`SharedFlow`) para navegación o diálogos del sistema (`BiometricPrompt`, selector SAF), evitando efectos colaterales duplicados en recomposiciones.
3. **Testabilidad con inyección de dependencias:** Hilt (`2.60.1`) desacopla implementaciones reales (`AndroidKeystoreManager`, `AndroidVaultSensors`, `HibpApiClient`, `DefaultDispatcherProvider`) mediante interfaces, facilitando dobles de prueba y `StandardTestDispatcher` / `UnconfinedTestDispatcher`.

## 4.2 Diagrama de capas y comunicación

```mermaid
flowchart TD
    subgraph UI["Capa UI (Jetpack Compose + Material 3 Retro)"]
        Screens["Pantallas: Boot, Auth, VaultList, Detail, Form, Generator, Settings"]
        Components["Componentes: RetroButton, RetroTextField, RetroCard, RetroLogText, ScanlineOverlay"]
        ViewModels["ViewModels (StateFlow de UiState + SharedFlow de eventos) + VaultAutoLockViewModel"]
        Screens --> Components
        Screens --> ViewModels
    end

    subgraph Domain["Capa Domain (Kotlin puro)"]
        UseCases["Casos de uso: Auth, Biometría, CRUD, Búsqueda, Generador, Sensores, HIBP, Backup SAF"]
        DomainContracts["Modelos de dominio + Interfaces Repository y VaultSensors"]
        UseCases --> DomainContracts
    end

    subgraph Data["Capa Data (Persistencia, Red, Sensores y Backup)"]
        Repositories["VaultRepositoryImpl, VaultMetaRepositoryImpl, DataStoreAutoLockSettingsRepository"]
        RoomDB["Room 2.8.5: AtalayaDatabase + CredentialDao + VaultMetaDao"]
        SensorsImpl["AndroidVaultSensors (callbackFlow sobre SensorManager)"]
        HibpClient["HibpApiClient (HttpsURLConnection, k-anonymity)"]
        BackupCodec["BackupJsonCodec (JSON RFC 8259 en Kotlin puro)"]
        Repositories --> RoomDB
        Repositories --> BackupCodec
    end

    subgraph Core["Capa Core / Seguridad y Concurrencia (Hilt SingletonComponent)"]
        Crypto["Pbkdf2KeyDerivation + DefaultAesGcmCipher + AndroidKeystoreManager"]
        Session["VaultSessionManager (DEK volátil + lockGeneration)"]
        Biometric["BiometricPromptHelper + AndroidBiometricAvailabilityChecker"]
        Clipboard["DefaultSecureClipboardManager (EXTRA_IS_SENSITIVE + 30 s)"]
        Dispatchers["DispatcherProvider / DefaultDispatcherProvider"]
    end

    ViewModels --> UseCases
    Repositories -.-> DomainContracts
    SensorsImpl -.-> DomainContracts
    HibpClient -.-> DomainContracts
    UseCases --> Crypto
    UseCases --> Session
    Repositories --> Crypto
    Repositories --> Session
    ViewModels --> Biometric
    ViewModels --> Clipboard
    UseCases --> Dispatchers
    Repositories --> Dispatchers
```

## 4.3 Responsabilidades por capa y relación con el código

- **`ui/` (`Screens`, `ViewModels`, `AtalayaNavGraph`):** traduce las acciones del usuario en llamadas a casos de uso o repositorios y renderiza `UiState`. Además, `MainActivity` delega el ciclo de vida (`onStart`, `onStop`, `onWindowFocusChanged`, `onUserInteraction`) en `VaultAutoLockViewModel`, que coordina sensores e inactividad de forma transversal a toda la navegación.
- **`domain/` (`model/`, `repository/`, `sensor/`, `usecase/`):** encapsula reglas reutilizables e independientes del framework (validación de formularios, cálculo de fortaleza y entropía, filtrado sin contraseña, protocolo *k-anonymity* HIBP, envoltorio/desenvoltorio de `DEK` y detección de gestos sobre acelerómetro/proximidad).
- **`data/` (`local/`, `remote/`, `backup/`, `repository/`, `sensor/`):** implementa las interfaces de `domain`. Incluye `CredentialCryptoMapper` para cifrar/descifrar columnas de Room, `DataStoreAutoLockSettingsRepository` para preferencias de bloqueo/apariencia, `HibpApiClient` para red HTTPS y `AndroidVaultSensors` para exponer eventos de hardware mediante `callbackFlow`.
- **`core/` (`dispatchers/`, `security/`):** concentra las primitivas de plataforma y seguridad: derivación PBKDF2, cifrado AES-GCM, `AndroidKeystoreManager`, `VaultSessionManager`, `BiometricPromptHelper` y `SecureClipboardManager`.
- **`di/` (`AppModule`, `DatabaseModule`, `RepositoryModule`, `SecurityModule`):** conecta cada interfaz con su implementación en `SingletonComponent`.
