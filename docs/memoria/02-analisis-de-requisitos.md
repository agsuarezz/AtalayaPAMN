# 2. Análisis de requisitos

El análisis completo de requisitos se ha mantenido como documento vivo en [`docs/requisitos.md`](../requisitos.md). A continuación se sintetizan los actores, los requisitos funcionales y no funcionales verificables y las historias de usuario que guiaron el desarrollo.

## 2.1 Actores del sistema

| Actor | Descripción | Interacción principal |
| :--- | :--- | :--- |
| **Usuario principal** | Propietario del dispositivo Android que crea la contraseña maestra y gestiona sus credenciales locales. | Inicialización, desbloqueo, CRUD, generador, ajustes, copias SAF y consulta HIBP. |
| **Sistema Android (Keystore / Biometric / Sensores / SAF)** | Plataforma nativa que custodia la clave hardware, valida la huella, entrega eventos físicos y gestiona la selección de archivos. | `BiometricPrompt.CryptoObject`, `SensorManager`, `ClipboardManager`, `CreateDocument`/`OpenDocument`. |
| **API Have I Been Pwned (externa, bajo demanda)** | Servicio REST público *Pwned Passwords v3* consultado opcionalmente mediante *k-anonymity*. | Recibe exclusivamente 5 caracteres hexadecimales del SHA-1 por HTTPS. |

## 2.2 Requisitos Funcionales (RF)

| ID | Título | Criterio de verificación | Estado |
| :--- | :--- | :--- | :---: |
| **RF-01** | Alta de contraseña maestra | Exige ≥ 10 caracteres, confirmación e indicador de fortaleza; nunca almacena la clave en claro. | Entregado |
| **RF-02** | Desbloqueo con contraseña maestra | Deriva KEK con `PBKDF2WithHmacSHA256` + sal de 16 B (`310.000` iteraciones) y valida tag AES-GCM; muestra error claro si falla. | Entregado |
| **RF-03** | Desbloqueo biométrico hardware | Utiliza `BiometricPrompt` con `CryptoObject` (`BIOMETRIC_STRONG`); degrada a maestra ante cancelación, ausencia o invalidación. | Entregado |
| **RF-04** | Listado, búsqueda y filtros | Búsqueda en tiempo real por título, usuario, URL y notas (excluyendo `password`) y filtrado por categoría. | Entregado |
| **RF-05** | CRUD de credenciales | Alta, lectura con máscara/visibilidad, edición y borrado previa confirmación en Room cifrado. | Entregado |
| **RF-06** | Copia segura al portapapeles | Marca `EXTRA_IS_SENSITIVE` y limpia automáticamente a los 30 s si el contenido no ha sido sustituido por el usuario. | Entregado |
| **RF-07** | Generador de contraseñas | Longitud 10–64, 4 conjuntos configurables, distribución uniforme con `SecureRandom`, entropía, copia y aplicación al formulario. | Entregado |
| **RF-08** | Bloqueo por agitado | Acelerómetro vía `callbackFlow` (2 picos ≥ 22 m/s² entre 100 y 700 ms); configurable e informa si falta el sensor. | Entregado |
| **RF-09** | Bloqueo boca abajo / bolsillo | Posición boca abajo estable ≥ 400 ms (acelerómetro) y proximidad cubierta (< 5 cm); configurables por separado. | Entregado |
| **RF-10** | Autobloqueo por ciclo de vida e inactividad | Bloquea en `onStop()` (salvo cambio de configuración o selector SAF autorizado) y tras 30 s / 1 / 2 / 5 min sin interacción, limpiando la `DEK`. | Entregado |
| **RF-11** | Ajustes y cambio de maestra | Configura biometría, sensores, inactividad, *scanlines* y cambia la contraseña maestra re-envolviendo la misma `DEK`. | Entregado |
| **RF-12** | Comprobación HIBP (*k-anonymity*) | Envía solo los 5 primeros caracteres del SHA-1 con `Add-Padding: true`; trata el estado sin conexión explícitamente. | Entregado |
| **RF-13** | Copia de seguridad cifrada (SAF) | Exporta e importa JSON cifrado con PBKDF2 + AES-GCM mediante el selector del sistema, omitiendo duplicados al importar. | Entregado |
| **RF-14** | Pantalla de arranque (*boot*) | Muestra secuencia retro inicial; si `ANIMATOR_DURATION_SCALE == 0f` omite el retardo y pasa directo a autenticación. | Entregado |

## 2.3 Requisitos No Funcionales (RNF)

| ID | Categoría | Requisito verificable |
| :--- | :--- | :--- |
| **RNF-01** | Seguridad en reposo | Room + cifrado por campo `AES/GCM/NoPadding` con AAD por columna y limpieza de `DEK`/`CharArray` en memoria (`fill`). |
| **RNF-02** | Prevención de fugas | `FLAG_SECURE`, `android:allowBackup="false"`, `dataExtractionRules` excluyendo BD y preferencias, `usesCleartextTraffic="false"` y cero logs con secretos. |
| **RNF-03** | *Offline-first* | Funcionamiento íntegro sin red salvo consulta explícita a HIBP (`RF-12`). |
| **RNF-04** | Compatibilidad | `minSdk = 26`, `targetSdk = 37`, validado en dispositivo físico Android 15 (`API 35`) y emuladores. |
| **RNF-05** | Arquitectura y calidad | MVVM por capas, Hilt, corrutinas con `Flow`, `DispatcherProvider` inyectable e integración continua con pruebas automatizadas. |
| **RNF-06** | Accesibilidad | Contraste WCAG AA (≥ 4,5:1), controles ≥ 48 dp, texto en `sp`, etiquetas TalkBack limpias y respeto a animaciones reducidas. |
| **RNF-07** | Rendimiento | KDF, criptografía, BD, DataStore y red ejecutados fuera del hilo principal (`Dispatchers.Default` / `Dispatchers.IO`). |
| **RNF-08** | Idioma y mantenibilidad | Interfaz y documentación en español; todos los literales externalizados en `strings.xml`. |
| **RNF-09** | Identidad visual | Tema Material 3 retro años 90 (`#0A0F0A`, `#00FF41`, `#FFB000`, `#FF5252`, esquinas rectas, bordes `1.dp`, JetBrains Mono OFL). |
| **RNF-10** | Licencias y transparencia | Recursos con licencias libres documentadas y registro explícito del uso de IA generativa. |

## 2.4 Historias de usuario

| ID | Historia de usuario | RF cubiertos |
| :--- | :--- | :--- |
| **HU-01** | *Como usuario nuevo*, quiero definir una contraseña maestra robusta al abrir Atalaya para proteger mi bóveda local sin cuentas externas. | RF-01, RF-14 |
| **HU-02** | *Como usuario recurrente*, quiero desbloquear con huella o contraseña maestra para acceder rápido manteniendo seguridad hardware. | RF-02, RF-03 |
| **HU-03** | *Como usuario de la bóveda*, quiero crear, buscar, filtrar por categoría, editar y borrar credenciales para organizar mis accesos. | RF-04, RF-05 |
| **HU-04** | *Como usuario preocupado por la privacidad*, quiero copiar contraseñas sabiendo que se ocultan al sistema y se borran a los 30 s. | RF-06, RNF-02 |
| **HU-05** | *Como usuario que registra cuentas*, quiero generar claves aleatorias fuertes y aplicarlas al formulario en memoria. | RF-07 |
| **HU-06** | *Como usuario en movilidad*, quiero que la bóveda se bloquee al agitar el móvil, ponerlo boca abajo, meterlo al bolsillo o cambiar de app. | RF-08, RF-09, RF-10 |
| **HU-07** | *Como usuario precavido*, quiero comprobar si una contraseña aparece en filtraciones públicas sin enviarla ni exponer su hash completo. | RF-12 |
| **HU-08** | *Como usuario que cambia de dispositivo*, quiero exportar e importar copias cifradas locales y cambiar mi contraseña maestra. | RF-11, RF-13 |
