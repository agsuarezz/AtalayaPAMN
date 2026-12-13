# 8. Proceso de desarrollo y gestión del proyecto

## 8.1 Organización del equipo y reparto equilibrado

El desarrollo se llevó a cabo por un equipo de **2 personas** (**Integrante A — `agsuarezz`** e **Integrante B — `mgz00`**) con el objetivo explícito de que ambos participantes trabajaran tanto en capas de **seguridad y datos** como en **interfaz y capacidades nativas**, garantizando la capacidad de defender todo el proyecto:

- **Integrante A (`agsuarezz`):** esqueleto CI y plantillas `.github/`, capa criptográfica y Keystore (`core/security`), alta de contraseña maestra y desbloqueo biométrico (`AuthScreen` / casos de uso), HIBP y copia cifrada SAF, pulido de accesibilidad WCAG/TalkBack y documentación continua.
- **Integrante B (`mgz00`):** revisión cruzada de Pull Requests, coautoría en diseño de persistencia Room cifrada, CRUD de credenciales y portapapeles a 30 s, generador de contraseñas, integración de sensores `callbackFlow` + DataStore + autobloqueo global, y validación conjunta.

## 8.2 Etapas e hitos seguidos

1. **Hito 1 — Análisis y diseño:** definición de requisitos (`docs/requisitos.md`), decisiones de arquitectura y modelo de amenazas (`docs/decisiones.md`), estructura de paquetes, tema retro Material 3 con JetBrains Mono, plantillas `.github/` y workflow `Android CI`.
2. **Hito 2 — Implementación incremental:** construcción verificable en 8 incrementos progresivos (criptografía → Room cifrado → autenticación/biometría → CRUD/portapapeles → generador → sensores/autobloqueo → ajustes/HIBP/SAF).
3. **Hito 3 — Pruebas y accesibilidad:** auditoría WCAG AA, `RetroLogText`, `ScanlineOverlay` respetuoso con animaciones reducidas, prueba E2E real y validación física en Samsung Galaxy A55 (`Android 15`).
4. **Hito 4 — Preparación de la entrega:** consolidación de `README.md`, memoria técnica en `docs/memoria/` y etiquetado de versión entregable.

## 8.3 Trazabilidad en GitHub: ramas, commits, PRs y CI

El repositorio siguió el flujo **GitHub Flow** con `main` protegida por compilación y tests automáticos en cada Pull Request ([`.github/workflows/android-ci.yml`](../../.github/workflows/android-ci.yml): `./gradlew testDebugUnitTest` y `./gradlew assembleDebug` con JDK 25):

| PR | Rama | Contenido principal | Estado |
| :---: | :--- | :--- | :---: |
| **#1** | `feature/crypto-keystore` | Capa AES-GCM, PBKDF2, Android Keystore, `VaultSessionManager` y tests | Fusionada |
| **#2** | `feature/room-repository` | Capa `domain/`, Room `2.8.5`, mapper con AAD por columna y repositorios | Fusionada |
| **#3** | `feature/master-password-biometrics` | Alta de maestra, `BiometricPrompt.CryptoObject`, `AuthScreen` y casos de uso | Fusionada |
| **#4** | `feature/vault-crud` | CRUD de credenciales, búsqueda/filtros y portapapeles sensible a 30 s | Fusionada |
| **#5** | `feature/password-generator` | Generador uniforme con `SecureRandom`, entropía y aplicación al formulario | Fusionada |
| **#6** | `feature/sensor-autolock` | Sensores `callbackFlow`, DataStore y `VaultAutoLockViewModel` transversal | Fusionada |
| **#7** | `feature/settings-hibp-backup` | Ajustes completos, HIBP *k-anonymity*, cambio de maestra y copia cifrada SAF | Fusionada |
| **#8** | `feature/ui-accessibility-polish` | Pulido TalkBack, `ScanlineOverlay`, `WcagContrastTest`, E2E y pruebas físicas | Fusionada |

*Nota sobre gestión de seguimiento:* aunque inicialmente se redactaron los textos de issues y plantillas en `.github/ISSUE_TEMPLATE/`, el seguimiento se articuló finalmente mediante el backlog documentado, ramas por tarea vinculadas por identificador (`#1`–`#15`), mensajes *Conventional Commits* y las 8 Pull Requests revisadas e integradas progresivamente en `main`.
