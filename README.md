# Atalaya — Gestor de contraseñas offline-first para Android

Aplicación nativa para Android desarrollada en Kotlin con Jetpack Compose como trabajo final de la asignatura **Programación de Aplicaciones Móviles Nativas (PAMN)** en la Universidad de Las Palmas de Gran Canaria (ULPGC).

## Autores
- **Álvaro García Suárez** (Integrante A)
- **Marcos González Gómez** (Integrante B)

Repositorio oficial: https://github.com/agsuarezz/AtalayaPAMN.git

---

## Objetivos y funcionalidades

Atalaya ofrece una bóveda de contraseñas **100 % local (offline-first)** con identidad visual retro de terminal/hacker de los años 90 y medidas reales de seguridad hardware y física:

- **Cifrado en reposo:** Room + cifrado por campo mediante `AES/GCM/NoPadding`, con clave de datos (`DEK`) protegida por `PBKDF2WithHmacSHA256` (contraseña maestra) y Android Keystore.
- **Biometría real:** Desbloqueo con `BiometricPrompt` ligado a una clave hardware del Keystore mediante `CryptoObject`.
- **Protección de sesión y pantalla:** `FLAG_SECURE`, limpieza de la clave de sesión al bloquear, `allowBackup="false"` y borrado del portapapeles sensible programado a los 30 s.
- **Sensores y autobloqueo:** Bloqueo al pasar a segundo plano, tras un periodo de inactividad o al detectar un gesto habilitado en Ajustes. El acelerómetro detecta el agitado y la posición boca abajo. El sensor de proximidad detecta que el teléfono está cubierto. Cada opción indica si falta el sensor correspondiente.
- **Generador de contraseñas:** Consola sin conexión con longitud de 10 a 64 caracteres, selección de conjuntos y estimación de entropía y fortaleza. Permite copiar de forma segura o rellenar el campo de contraseña al crear o editar una credencial.
- **Auditoría de filtraciones (HIBP):** Consulta bajo demanda mediante *k-anonymity* (solo se envían los 5 primeros caracteres del hash SHA-1).
- **Copia de seguridad cifrada:** Exportación e importación mediante Storage Access Framework (SAF).
- **Accesibilidad:** Contraste WCAG AA, áreas táctiles ≥ 48 dp, texto escalable (`sp`), etiquetas limpias para TalkBack y respeto al ajuste de animaciones reducidas.

> **Estado actual:** Implementación completa de los 9 pasos (esqueleto, cifrado AES-GCM + PBKDF2 + Keystore, Room cifrado, biometría `CryptoObject`, CRUD con búsqueda/filtros y portapapeles a 30 s, generador de contraseñas, sensores y autobloqueo, ajustes completos con HIBP k-anonymity y copia cifrada SAF, y pulido de UI/accesibilidad con tests finales). El registro de pruebas y validaciones en dispositivo físico se mantiene en [Pruebas](docs/pruebas.md).

---

## Tecnologías y versiones principales

| Tecnología | Versión | Uso |
| :--- | :---: | :--- |
| Kotlin | `2.2.10` | Lenguaje principal |
| Android Gradle Plugin (AGP) | `9.5.2` | Sistema de construcción (`compileSdk` / `targetSdk 37`, `minSdk 26`) |
| Gradle | `9.6.0` | Wrapper y caché de configuración |
| Jetpack Compose BOM | `2026.02.01` | UI declarativa + Material 3 |
| Navigation Compose | `2.10.2` | Navegación entre pantallas |
| Dagger Hilt + KSP | `2.60.1` / `2.3.12` | Inyección de dependencias |
| Room | `2.8.5` | Persistencia SQLite local |
| AndroidX DataStore Preferences | `1.3.0` | Preferencias locales de autobloqueo |
| AndroidX Biometric | `1.1.0` | Autenticación biométrica ligada a Android Keystore (`CryptoObject`) |
| AndroidX Lifecycle | `2.11.1` | ViewModels y observabilidad de ciclo de vida |
| Kotlinx Coroutines | `1.11.0` | Asincronía y `Flow` |
| JUnit / MockK / Turbine | `4.13.2` / `1.14.12` / `1.2.1` | Tests unitarios y de flujos |

---

## Arquitectura

La aplicación sigue **MVVM + Clean Architecture por capas** en un único módulo Gradle (`es.ulpgc.pamn.atalaya`):

- `ui/`: Pantallas Compose, componentes reutilizables retro (`RetroButton`, `RetroTextField`, `RetroCard`, `RetroTopBar`), tema Material 3 (`ui/theme`), navegación y `ViewModels` exponiendo `StateFlow<UiState>`.
- `domain/`: Modelos de dominio, interfaces de repositorio y casos de uso en Kotlin puro.
- `data/`: Persistencia local (Room, DataStore), sensores (`callbackFlow`), cliente de red (HIBP) y gestor de copias cifradas (SAF).
- `core/`: Cifrado, Keystore, biometría, portapapeles seguro y `DispatcherProvider` inyectable.
- `di/`: Módulos de Hilt.

Más detalle sobre requisitos, decisiones técnicas y trazabilidad en [`docs/`](docs/):
- [`docs/requisitos.md`](docs/requisitos.md)
- [`docs/decisiones.md`](docs/decisiones.md)
- [`docs/uso-ia.md`](docs/uso-ia.md)

---

## Configuración, compilación y tests

### Requisitos previos
- Android Studio actualizado con JDK 25 (gestionado mediante Gradle Toolchain / `gradle-daemon-jvm.properties`) y Android SDK con API 37.

### Comandos principales
```bash
# Ejecutar tests unitarios
./gradlew testDebugUnitTest

# Compilar APK de depuración
./gradlew assembleDebug
```

En Windows (PowerShell):
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

---

## Servicios externos utilizados

- **Have I Been Pwned — Pwned Passwords API v3** (`https://api.pwnedpasswords.com/range/{prefix}`): usada opcionalmente bajo demanda del usuario mediante *k-anonymity* (solo envía 5 caracteres hexadecimales del SHA-1). La aplicación funciona por completo sin conexión cuando no se invoca esta comprobación.

---

## Licencias de librerías y recursos

- **Fuente tipográfica:** [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) — Licencia **SIL Open Font License 1.1 (OFL-1.1)**. Ficheros incluidos en `app/src/main/res/font/`.
- **Librerías AndroidX, Compose, Kotlin, Coroutines y Hilt:** Licencias **Apache License 2.0**.
- **MockK / Turbine / JUnit:** Apache 2.0 / Eclipse Public License 1.0.
