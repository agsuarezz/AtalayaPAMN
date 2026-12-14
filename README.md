# Atalaya — Gestor de contraseñas offline-first para Android

Aplicación nativa para Android desarrollada en Kotlin con Jetpack Compose como trabajo final de la asignatura **Programación de Aplicaciones Móviles Nativas (PAMN)** en la Universidad de Las Palmas de Gran Canaria (ULPGC) — **Grupo de prácticas 30**.

## Autores
- **Álvaro García Suárez** (`@agsuarezz`)
- **Marcos González Gómez** (`@mgz00`)

Repositorio oficial: https://github.com/agsuarezz/AtalayaPAMN.git

## Contribuciones y seguimiento en GitHub

Álvaro preparó la configuración inicial de Gradle, el tema de Compose y la integración continua en el [commit inicial de la aplicación](https://github.com/agsuarezz/AtalayaPAMN/commit/d84625d). La tabla recoge las aportaciones posteriores de Álvaro y Marcos. La autoría y la coautoría se toman de los commits de cada PR.

| PR | Rama | Aportación | Álvaro | Marcos |
| :--- | :--- | :--- | :--- | :--- |
| [#1](https://github.com/agsuarezz/AtalayaPAMN/pull/1) | `feature/crypto-keystore` | PBKDF2, AES-GCM, Android Keystore y gestión de la clave de sesión. | Autor | — |
| [#2](https://github.com/agsuarezz/AtalayaPAMN/pull/2) | `feature/room-repository` | Modelo de dominio, Room y repositorios cifrados. | Autor | Coautor |
| [#3](https://github.com/agsuarezz/AtalayaPAMN/pull/3) | `feature/master-password-biometrics` | Alta de contraseña maestra y desbloqueo biométrico. | Autor | — |
| [#4](https://github.com/agsuarezz/AtalayaPAMN/pull/4) | `feature/vault-crud` | Gestión de credenciales, búsqueda, filtros y portapapeles sensible. | Autor | Coautor |
| [#5](https://github.com/agsuarezz/AtalayaPAMN/pull/5) | `feature/password-generator` | Generador de contraseñas y aplicación al formulario. | Coautor | Autor |
| [#6](https://github.com/agsuarezz/AtalayaPAMN/pull/6) | `feature/sensor-autolock` | Bloqueo por sensores y preferencias de autobloqueo. | Coautor | Autor |
| [#7](https://github.com/agsuarezz/AtalayaPAMN/pull/7) | `feature/settings-hibp-backup` | Ajustes, comprobación HIBP, cambio de maestra y copia cifrada. | Autor | Coautor |
| [#8](https://github.com/agsuarezz/AtalayaPAMN/pull/8) | `feature/ui-accessibility-polish` | Contraste, TalkBack y pruebas del recorrido completo. | Autor | Coautor |
| [#9](https://github.com/agsuarezz/AtalayaPAMN/pull/9) | `docs/memoria` | Redacción de la memoria técnica y primera versión del PDF. | Autor | Coautor |
| [#10](https://github.com/agsuarezz/AtalayaPAMN/pull/10) | `docs/memoria` | Capturas de la aplicación, actualización del README y anonimato del PDF. | Autor | Coautor |
| [#11](https://github.com/agsuarezz/AtalayaPAMN/pull/11) | `docs/memoria-entrega` | Revisión final de la memoria, boceto inicial, documentación de pruebas y trazabilidad en el README. | Coautor | Autor |

Cada PR permite consultar los commits y las revisiones registradas. El [workflow de Android CI](.github/workflows/android-ci.yml) ejecuta las pruebas unitarias y compila el APK de depuración.

### Registro retrospectivo del backlog

Durante el desarrollo, el Grupo 30 hizo el seguimiento con un *backlog* documentado, ramas por tarea, commits descriptivos y PR. Los identificadores de tareas que aparecen en algunos commits corresponden a ese *backlog*.

**Al final del proyecto**, el grupo registró en GitHub las tareas completadas como issues retrospectivos y las agrupó en los cuatro hitos del plan original. Cada issue enlaza los PR correspondientes o el commit inicial como evidencia del trabajo.

| Hito | Issues retrospectivos |
| :--- | :--- |
| [1. Análisis y diseño](https://github.com/agsuarezz/AtalayaPAMN/milestone/1) | [#13](https://github.com/agsuarezz/AtalayaPAMN/issues/13), [#14](https://github.com/agsuarezz/AtalayaPAMN/issues/14) |
| [2. Implementación](https://github.com/agsuarezz/AtalayaPAMN/milestone/2) | [#15](https://github.com/agsuarezz/AtalayaPAMN/issues/15), [#16](https://github.com/agsuarezz/AtalayaPAMN/issues/16), [#17](https://github.com/agsuarezz/AtalayaPAMN/issues/17), [#18](https://github.com/agsuarezz/AtalayaPAMN/issues/18), [#19](https://github.com/agsuarezz/AtalayaPAMN/issues/19), [#20](https://github.com/agsuarezz/AtalayaPAMN/issues/20), [#21](https://github.com/agsuarezz/AtalayaPAMN/issues/21), [#22](https://github.com/agsuarezz/AtalayaPAMN/issues/22), [#23](https://github.com/agsuarezz/AtalayaPAMN/issues/23) |
| [3. Pruebas y validación](https://github.com/agsuarezz/AtalayaPAMN/milestone/3) | [#24](https://github.com/agsuarezz/AtalayaPAMN/issues/24), [#25](https://github.com/agsuarezz/AtalayaPAMN/issues/25) |
| [4. Preparación de la entrega](https://github.com/agsuarezz/AtalayaPAMN/milestone/4) | [#26](https://github.com/agsuarezz/AtalayaPAMN/issues/26), [#27](https://github.com/agsuarezz/AtalayaPAMN/issues/27) |

---

## Capturas de la aplicación

Capturas obtenidas ejecutando Atalaya en emulador Android con datos ficticios de demostración (`FLAG_SECURE` deshabilitado únicamente en local durante la captura):

| Arranque (`BootScreen`) | Alta de contraseña maestra | Desbloqueo de bóveda |
| :---: | :---: | :---: |
| ![Arranque](docs/capturas/01-boot.png) | ![Alta de maestra](docs/capturas/02-setup.png) | ![Acceso a bóveda](docs/capturas/08-unlock.png) |

| Bóveda local y filtros | Detalle y comprobación HIBP | Generador (entropía 122 bits) |
| :---: | :---: | :---: |
| ![Lista de bóveda](docs/capturas/03-boveda-lista.png) | ![Detalle de credencial](docs/capturas/04-detalle-credencial.png) | ![Generador de claves](docs/capturas/06-generador.png) |

| Formulario de credencial | Ajustes: biometría y sensores | Ajustes: CRT y backup SAF |
| :---: | :---: | :---: |
| ![Nueva credencial](docs/capturas/05-nueva-credencial.png) | ![Ajustes de seguridad](docs/capturas/07-ajustes.png) | ![Copia cifrada y CRT](docs/capturas/07b-ajustes-backup.png) |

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

> **Estado actual:** Versión completa de entrega (`115` pruebas unitarias JVM en `34` suites con `0` warnings Kotlin, pruebas instrumentadas `androidTest` en emulador Android 15 y validación física completa en Samsung Galaxy A55 — Android 15). El detalle completo de pruebas está en [Pruebas](docs/pruebas.md).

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

Más detalle sobre requisitos, decisiones técnicas, pruebas, memoria y trazabilidad en [`docs/`](docs/):
- [`docs/requisitos.md`](docs/requisitos.md)
- [`docs/decisiones.md`](docs/decisiones.md)
- [`docs/pruebas.md`](docs/pruebas.md)
- [`docs/uso-ia.md`](docs/uso-ia.md)
- [`docs/memoria/`](docs/memoria/) y PDF de memoria técnica: [`docs/memoria/Atalaya_Memoria_PAMN.pdf`](docs/memoria/Atalaya_Memoria_PAMN.pdf)

---

## Configuración, compilación, ejecución y tests

### Requisitos previos
- Android Studio actualizado con JDK 25 (gestionado mediante Gradle Toolchain / `gradle-daemon-jvm.properties`) y Android SDK con API 37 (compilación compatible desde `minSdk 26`).
- Emulador Android o dispositivo físico con depuración USB activada.

### Comandos principales
```bash
# Ejecutar tests unitarios (JVM)
./gradlew testDebugUnitTest

# Compilar APK de depuración
./gradlew assembleDebug

# Instalar y ejecutar en emulador o móvil conectado
./gradlew installDebug

# Ejecutar pruebas instrumentadas (requiere emulador o dispositivo conectado)
./gradlew connectedDebugAndroidTest
```

En Windows (PowerShell):
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
.\gradlew.bat connectedDebugAndroidTest
```

---

## Servicios externos utilizados

- **Have I Been Pwned — Pwned Passwords API v3** (`https://api.pwnedpasswords.com/range/{prefix}`): usada opcionalmente bajo demanda del usuario mediante *k-anonymity* (solo envía 5 caracteres hexadecimales del SHA-1). La aplicación funciona por completo sin conexión cuando no se invoca esta comprobación.

---

## Licencias de librerías y recursos

- **Fuente tipográfica:** [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) — Licencia **SIL Open Font License 1.1 (OFL-1.1)**. Ficheros incluidos en `app/src/main/res/font/`.
- **Librerías AndroidX, Compose, Kotlin, Coroutines y Hilt:** Licencias **Apache License 2.0**.
- **MockK / Turbine / JUnit:** Apache 2.0 / Eclipse Public License 1.0.
