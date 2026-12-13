# 1. Introducción y objetivos

## 1.1 Descripción de la aplicación y necesidad que resuelve

**Atalaya** es una aplicación móvil nativa para Android desarrollada en **Kotlin** con **Jetpack Compose** cuyo propósito es gestionar contraseñas y secretos personales de forma **100 % local (*offline-first*)**, minimizando la exposición ante terceros y aprovechando las capacidades hardware de seguridad y sensores del propio teléfono.

Frente a los gestores comerciales centrados en la sincronización en la nube —que obligan a confiar el almacén cifrado a servidores externos, mantener cuentas o asumir costes recurrentes—, Atalaya responde a la necesidad de disponer de una bóveda cifrada autónoma bajo control exclusivo del usuario en su dispositivo. La aplicación protege las credenciales incluso si el terminal se pierde o se extrae su base de datos, a la vez que añade mecanismos físicos y de sesión pensados para el uso real en movilidad: desbloqueo biométrico ligado a hardware (`Android Keystore`), bloqueo automático ante gestos físicos (agitar, colocar boca abajo o guardar en el bolsillo), ocultación de pantalla (`FLAG_SECURE`) y limpieza automática del portapapeles.

## 1.2 Público objetivo

Atalaya está orientada a:

- **Estudiantes y profesionales técnicos** que buscan un gestor transparente, auditable y sin dependencia de servicios en la nube ni telemetría.
- **Usuarios preocupados por la privacidad** que prefieren almacenar sus contraseñas únicamente en su dispositivo y trasladarlas entre teléfonos mediante copias cifradas bajo demanda.
- **Usuarios que desean evaluar la higiene de sus claves** (fortaleza, entropía estimada y verificación puntual de filtraciones públicas sin revelar la contraseña real).

## 1.3 Objetivos del proyecto

1. **Seguridad en reposo y en memoria:** almacenar todas las credenciales cifradas por campo con `AES/GCM/NoPadding` usando una clave aleatoria de datos (`DEK`) protegida por `PBKDF2WithHmacSHA256` (310.000 iteraciones) y por el hardware del `Android Keystore`, borrando el material criptográfico de la memoria volátil en cuanto la bóveda se bloquea.
2. **Integración real de capacidades nativas Android:** emplear biometría fuerte (`BIOMETRIC_STRONG`) mediante `BiometricPrompt.CryptoObject` y exponer acelerómetro y sensor de proximidad como flujos reactivos (`callbackFlow`) con degradación elegante si falta algún sensor.
3. **Arquitectura limpia y verificable:** estructurar la aplicación bajo MVVM por capas (`ui`, `domain`, `data`, `core`), con inyección de dependencias mediante Hilt, corrutinas con dispatchers inyectables y pruebas automatizadas de unidad e interfaz.
4. **Identidad visual coherente y accesible:** implementar un tema retro de consola/terminal de los años 90 en Material 3 con la tipografía monoespaciada **JetBrains Mono**, respetando estrictamente contraste WCAG AA (≥ 4,5:1), tamaños táctiles ≥ 48 dp, texto escalable (`sp`), TalkBack y reducción de animaciones.
5. **Trazabilidad y proceso en equipo:** desarrollar incrementalmente mediante ramas, Pull Requests revisadas e integración continua (GitHub Actions).

## 1.4 Alcance y funcionalidades principales

### Dentro del alcance (`v1.0.0`)
- **Inicialización y acceso (`BootScreen`, `AuthScreen`):** alta de contraseña maestra (mínimo 10 caracteres) con indicador de fortaleza, desbloqueo por contraseña maestra y desbloqueo biométrico hardware con degradación ante cancelación o invalidación de clave.
- **Gestión completa de credenciales (`VaultListScreen`, `CredentialDetailScreen`, `CredentialFormScreen`):** creación, consulta con máscara de contraseña, edición, eliminación con confirmación, búsqueda en memoria (excluyendo contraseñas) y filtrado por 7 categorías.
- **Copia segura (`SecureClipboardManager`):** marcado `EXTRA_IS_SENSITIVE` (ocultando previsualizaciones en Android 13+) y borrado automático a los 30 segundos o al bloquear la bóveda.
- **Generador de contraseñas (`GeneratorScreen`):** longitud configurable (10 a 64 caracteres), selección de conjuntos (`A–Z`, `a–z`, `0–9`, símbolos), cálculo de cota inferior de entropía y aplicación directa al formulario.
- **Sensores y autobloqueo (`AndroidVaultSensors`, `VaultAutoLockViewModel`):** bloqueo al pasar a segundo plano, tras tiempo de inactividad configurable (30 s, 1 min, 2 min, 5 min) o mediante gestos configurables (agitar, boca abajo, bolsillo/proximidad).
- **Ajustes avanzados, HIBP y copias de seguridad (`SettingsScreen`):** activación/desactivación de biometría, cambio de contraseña maestra sin re-cifrar Room, comprobación bajo demanda en *Have I Been Pwned* mediante *k-anonymity* (solo los 5 primeros caracteres del SHA-1), exportación/importación cifrada en JSON vía Storage Access Framework (SAF) y superposición opcional CRT (*scanlines*).

### Fuera de alcance
- **Sincronización en la nube o backend propio:** descartada deliberadamente para preservar el modelo *offline-first* y evitar almacenar datos sensibles en servidores de terceros.
- **Autocompletado del sistema (`AutofillService`) y extensión de navegador:** quedan planteados como líneas de evolución futura tras consolidar el núcleo de seguridad.
