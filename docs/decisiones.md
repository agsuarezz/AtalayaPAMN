# Decisiones técnicas y modelo de amenazas — Atalaya

Registro de decisiones de arquitectura (ADR) y análisis de amenazas del proyecto **Atalaya** (PAMN — ULPGC).

---

## ADR-001: Persistencia cifrada con Room + AES-GCM por campo y derivación PBKDF2

- **Estado:** Aceptada  
- **Contexto:** Atalaya debe almacenar credenciales offline en Android (API 26+) con desbloqueo por contraseña maestra y por biometría ligada a Android Keystore mediante `CryptoObject`.
- **Opciones evaluadas:**
  1. **Opción A — Room estándar + cifrado por campo con AES-GCM (`AES/GCM/NoPadding`)**: una clave de datos (`DEK`) cifra los campos sensibles de cada registro con IV único por cifrado. La `DEK` se guarda envuelta (cifrada) por dos vías independientes: una clave derivada de la contraseña maestra (`PBKDF2WithHmacSHA256` + sal aleatoria) y, si el usuario activa la biometría, una clave simétrica protegida en Android Keystore que requiere autenticación biométrica (`CryptoObject`).
  2. **Opción B — Room + SQLCipher**: cifra el fichero SQLite completo (incluidos nombres de tablas e índices), pero introduce dependencias binarias nativas (`.so`), aumenta el tamaño del APK y complica la integración directa con `BiometricPrompt` + `CryptoObject`.
- **Decisión:** Se elige la **Opción A (Room + cifrado por campo con AES-GCM)** y derivación con **`PBKDF2WithHmacSHA256`** nativo en Android (API 26+).
- **Parámetros criptográficos fijados (Paso 2):**
  - **Derivación (KDF):** `PBKDF2WithHmacSHA256`, sal aleatoria (`SecureRandom`) de 16 bytes (128 bits), `310.000` iteraciones por defecto (alineado con recomendación OWASP), clave derivada de 256 bits. La entrada se recibe en `CharArray` y se limpia en `finally` con `PBEKeySpec.clearPassword()`.
  - **Clave de datos (`DEK`) y cifrado simétrico:** `DEK` aleatoria de 256 bits (`32` bytes), cifrado `AES/GCM/NoPadding` con IV aleatorio de 12 bytes (96 bits) en cada cifrado, tag de autenticación de 128 bits y soporte de AAD.
  - **Keystore biométrico (`AndroidKeyStore`):** clave AES-256 hardware con `setUserAuthenticationRequired(true)`, `AUTH_BIOMETRIC_STRONG` en API 30+ (y `-1` en API 26–29) y `setInvalidatedByBiometricEnrollment(true)` para revocar la clave si se añaden o cambian huellas del sistema.
  - **Gestión en memoria (`VaultSessionManager`):** copia defensiva de la `DEK` en sesión y borrado explícito con ceros (`fill(0)`) al bloquear o al finalizar `withDek`.
  - **Persistencia Room y protección de columnas (Paso 3):** esquema con `credentials` y `vault_metadata`. Cada columna sensible (`title`, `username`, `password`, `url`, `notes`, `category`) se cifra vinculada a un AAD fijo por columna (`credential:<campo>`) para detectar intercambio de columnas en SQLite. Se omite intencionadamente `fallbackToDestructiveMigration()` en `DatabaseModule` para no destruir datos ante inconsistencias o corrupción de la BD.
  - **Alta de maestra y biometría hardware (Paso 4):** la `DEK` envuelta con la KEK derivada por PBKDF2 (`masterWrappedDek`) usa el AAD fijo `"vault:master_wrapped_dek"`. El acceso biométrico utiliza `androidx.biometric:biometric:1.1.0` restringido a `BIOMETRIC_STRONG` con `BiometricPrompt.CryptoObject` (sin fallback a PIN/patrón del dispositivo). `MainActivity` hereda de `FragmentActivity` con tema padre `Theme.AppCompat.NoActionBar` para garantizar la compatibilidad del diálogo biométrico desde API 26 (`FingerprintDialogFragment`). Ante `KeyPermanentlyInvalidatedException` o metadatos huérfanos respecto al Keystore, se elimina la clave/metadato biométrico y se degrada automáticamente a contraseña maestra.
  - **Búsqueda en memoria y portapapeles seguro (Paso 5):** al permanecer todas las columnas cifradas con AES-GCM en Room, la búsqueda por texto y el filtrado por categoría se realizan en memoria sobre la lista descifrada (`ObserveFilteredCredentialsUseCase`) excluyendo explícitamente el campo `password` para evitar inferencia. Al copiar contraseñas (`DefaultSecureClipboardManager`), el `ClipData` se marca con `EXTRA_IS_SENSITIVE` (Android 13+ y compat API 26–32) y se programa su borrado a los 30 s solo si el contenido sigue coincidiendo con el secreto copiado; al bloquear la bóveda se limpia el portapapeles de inmediato.
- **Consecuencias:**
  - *Positivas:* Arquitectura 100 % explicable y defendible sin cajas negras nativas; integración limpia con `BiometricPrompt.CryptoObject`; permite cambiar la contraseña maestra re-cifrando únicamente la `DEK` envuelta sin re-cifrar toda la base de datos.
  - *Negativas:* Los metadatos estructurales de SQLite (número aproximado de filas o marcas temporales no cifradas si las hubiera) no están cifrados; se mitiga cifrando todo campo identificativo o sensible (título, usuario, contraseña, URL, notas) y bloqueando backups del sistema.

---

## ADR-002: Identidad visual retro años 90 en Material 3 y límites de accesibilidad

- **Estado:** Aceptada  
- **Contexto:** La aplicación requiere una identidad visual de terminal/hacker de los años 90 manteniendo usabilidad real y cumplimiento estricto de accesibilidad móvil (WCAG AA y TalkBack).
- **Opciones evaluadas:**
  1. Tema oscuro Material 3 personalizado con paleta fija (`#0A0F0A` de fondo, `#00FF41` verde fósforo principal, `#FFB000` ámbar de aviso, rojo `#FF5252` para errores), `RectangleShape`, bordes de `1.dp`, fuente monoespaciada **JetBrains Mono** (licencia SIL OFL 1.1) y Material You desactivado.
  2. Estilizado ad-hoc por pantalla o tipografías pixeladas tipo CRT (p. ej. VT323) difíciles de leer con escalado grande del sistema.
- **Decisión:** Se adopta la **Opción 1** centralizada en `ui/theme/` y `ui/components/` usando **JetBrains Mono** (SIL OFL 1.1), pantalla inicial *boot* breve y efecto *scanlines* opcional sutil.
- **Consecuencias:**
  - *Positivas:* Contraste superior a 4,5:1 garantizado (verificado automáticamente en `WcagContrastTest`), lectura clara incluso con tamaño de texto ampliado (`sp`), botones de al menos `48.dp` y adornos visuales (`>`, `[ ]`, `[OK]`, `[INFO]`, `[ERROR]`, `[AVISO]`) ocultos o sustituidos en TalkBack mediante `RetroLogText` y `semantics`.
  - *Compromiso obligatorio:* La pantalla *boot* y la superposición opcional `ScanlineOverlay` (desactivada por defecto en Ajustes y marcada `clearAndSetSemantics {}`) se saltan o desactivan automáticamente cuando `ANIMATOR_DURATION_SCALE == 0f` en el sistema. La contraseña enmascarada anuncia «Contraseña oculta» en lugar de leer viñetas repetidas.

---

## ADR-003: Alcance v1.0.0 offline-first con HIBP k-anonymity y backup cifrado SAF

- **Estado:** Aceptada  
- **Contexto:** El proyecto debe funcionar completamente sin conexión, pero aportar valor real frente a contraseñas comprometidas y cambio de dispositivo sin introducir sincronización en la nube.
- **Decisión:** Incluir en la `v1.0.0`:
  1. **Have I Been Pwned (Pwned Passwords)** mediante modelo *k-anonymity*: el cliente calcula SHA-1 localmente y solo envía los primeros 5 caracteres del hash por HTTPS; la comprobación se lanza bajo demanda del usuario y falla de forma segura si no hay conexión.
  2. **Copia de seguridad cifrada local mediante Storage Access Framework (SAF)**: el usuario elige dónde guardar/abrir un archivo JSON cifrado con una clave derivada, evitando permisos amplios de almacenamiento y sin nube.

---

## ADR-004 — Generación local de contraseñas y entrega al formulario

- **Contexto.** RF-07 requiere contraseñas aleatorias con longitud y conjuntos configurables, copia segura y aplicación directa al formulario.
- **Opciones.** Reservar una posición por conjunto y barajar garantiza su presencia. Generar candidatos completos y descartar los que omiten algún conjunto permite asignar la misma probabilidad a todas las contraseñas válidas.
- **Decisión.** Usar `SecureRandom.nextInt` sobre el alfabeto combinado y repetir la generación hasta cubrir todos los conjuntos seleccionados. La longitud inicial es de 20 caracteres y el intervalo configurable es de 10 a 64.
- **Consecuencias.** La entropía mostrada es una cota inferior. Se calcula contando solo las contraseñas válidas en las que las primeras posiciones cubren los conjuntos en un orden fijo. Se usa el mismo indicador de fortaleza que en el formulario. La contraseña se conserva temporalmente en los ViewModels y se aplica al borrador en memoria. Solo se guarda como credencial al confirmar el formulario. La copia reutiliza el portapapeles sensible con borrado a los 30 s.

---

## ADR-005 — Autobloqueo configurable mediante sensores y ciclo de vida

- **Contexto.** RF-08 a RF-10 requieren cerrar la bóveda por gestos, inactividad y paso a segundo plano, con compatibilidad cuando el dispositivo carece de algún sensor.
- **Opciones.** Una escucha permanente permite observar todos los movimientos del teléfono. Registrar listeners solo mientras la actividad está visible y la sesión abierta limita el consumo y el acceso a datos de sensores.
- **Decisión.** Encapsular `SensorManager` con `callbackFlow` y retirar los listeners al cancelar. El agitado requiere dos picos de al menos 22 m/s² separados entre 100 y 700 ms. La posición boca abajo exige un eje Z negativo estable durante 400 ms. La opción de bolsillo reacciona al sensor de proximidad al cubrirlo. [Sensores de movimiento](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion) · [Sensores de posición](https://developer.android.com/develop/sensors-and-location/sensors/sensors_position)
- **Preferencias.** DataStore Preferences guarda los tres gestos por separado. Empiezan desactivados y cada control refleja si su sensor existe. El tiempo de inactividad puede fijarse en 30 segundos, 1, 2 o 5 minutos, con 2 minutos por defecto. [AndroidX DataStore](https://developer.android.com/jetpack/androidx/releases/datastore)
- **Cierre de sesión.** `MainActivity.onStop` activa el bloqueo al quedar oculta. Un cambio de configuración conserva la sesión. El cierre inutiliza los intentos de autenticación en curso, limpia la DEK de sesión y vacía la navegación privada. El portapapeles se identifica por un marcador en los metadatos. Si Android restringe el acceso al perder el foco, el borrado se reintenta al recuperarlo. [ClipboardManager](https://developer.android.com/reference/android/content/ClipboardManager#getPrimaryClipDescription())
- **Consecuencias.** Los umbrales evitan que un golpe aislado o un giro breve cierre la bóveda. La sensibilidad final depende del hardware y requiere validación con dispositivos físicos.

---

## ADR-006 — Comprobación HIBP (k-anonymity), cambio de maestra y copia cifrada SAF

- **Estado:** Aceptada
- **Contexto:** RF-11, RF-12 y RF-13 requieren gestionar biometría y cambio de contraseña maestra desde Ajustes, auditar contraseñas filtradas con Have I Been Pwned sin exponer secretos y exportar/importar copias cifradas locales sin permisos amplios ni nube.
- **Decisiones:**
  1. **HIBP sin dependencias de red externas (`HibpApiClient` + `CheckPasswordBreachUseCase`):** se añade `INTERNET` con `usesCleartextTraffic="false"` y se consulta `https://api.pwnedpasswords.com/range/{prefix}` mediante `HttpsURLConnection` (timeout de 8 s y cabecera `Add-Padding: true`). El cliente valida por expresión regular que el prefijo tenga exactamente 5 caracteres hexadecimales del SHA-1 calculado localmente; las líneas con conteo `0` (relleno de privacidad) se ignoran.
  2. **Cambio de contraseña maestra (`ChangeMasterPasswordUseCase`):** verifica la contraseña actual desenvolviendo la `DEK`, genera nueva sal aleatoria de 16 bytes y re-envuelve la misma `DEK` con `PBKDF2WithHmacSHA256` (310.000 iteraciones) y `MASTER_WRAP_AAD`, evitando re-cifrar las credenciales de Room y conservando intacta la copia biométrica en Keystore.
  3. **Copia de seguridad cifrada SAF (`BackupJsonCodec` + `Export/ImportVaultBackupUseCase`):** fichero JSON externo con cabecera (`format="atalaya-backup"`, `version=1`, `kdf`, `iterations`, `salt`) y carga útil cifrada con `AES/GCM/NoPadding` + AAD `"atalaya:backup:v1"` derivada de la contraseña de copia (≥ 10 caracteres). Se emplea un códec JSON en Kotlin puro (RFC 8259) para permitir pruebas unitarias JVM completas sin depender de `org.json` de Android ni librerías externas. Al importar se omiten duplicados exactos y se limita el archivo a 5 MiB.
  4. **Compatibilidad SAF con autobloqueo en `onStop`:** `VaultAutoLockViewModel.suspendLockForSystemPicker()` omite únicamente el siguiente bloqueo de `onBackground()` cuando la propia app abre el selector de documentos del sistema, pausando igualmente sensores e inactividad y restableciendo el bloqueo normal al regresar.
- **Consecuencias:** Cero dependencias nuevas en Gradle, privacidad verificable en HIBP y portabilidad segura offline mediante SAF sin romper el autobloqueo general.

---

## Modelo de amenazas breve

### Qué SÍ protege Atalaya
- **Robo o pérdida física del terminal bloqueado:** la base de datos Room solo almacena campos cifrados con AES-GCM; sin la contraseña maestra ni la autenticación biométrica ligada al Keystore no es posible descifrar la `DEK`.
- **Extracción de copia de seguridad o inspección de archivos de la app:** `android:allowBackup="false"` y `dataExtractionRules` excluyen bases de datos y preferencias de copias en la nube o transferencias.
- **Capturas de pantalla, grabación o vista de aplicaciones recientes:** `FLAG_SECURE` bloquea las capturas y oculta la miniatura en el selector de tareas recientes.
- **Fugas a través del portapapeles:** al copiar contraseñas se etiqueta el contenido como sensible (`EXTRA_IS_SENSITIVE`) y se programa su borrado a los 30 segundos. Si Android limita el acceso en segundo plano, se reintenta al recuperar el foco.
- **Acceso casual con el teléfono desbloqueado en la mano:** el bloqueo al pasar a segundo plano y los sensores configurables (agitar, boca abajo/proximidad) cierran la bóveda y limpian las claves de memoria.
- **Exposición de contraseñas al verificar filtraciones:** HIBP recibe únicamente un prefijo de 5 caracteres hexadecimales del SHA-1 (k-anonymity), nunca la contraseña ni el hash completo.

### Qué NO protege Atalaya
- **Dispositivo rooteado o comprometido con la bóveda abierta:** un atacante con privilegios `root`, depuración activa o acceso físico mientras la `DEK` está desbloqueada en memoria podría inspeccionar la RAM del proceso.
- **Malware con permisos abusivos de Accesibilidad o keyloggers:** si el teclado o un servicio malicioso externo captura lo que el usuario teclea al introducir la contraseña maestra.
- **Contraseña maestra débil o compartida:** si el usuario escoge una contraseña corta o predecible frente a un ataque de fuerza bruta offline sobre el fichero cifrado o la BD extraída.
- **Olvido de la contraseña maestra sin copia ni biometría:** al no existir servidor ni recuperación remota, la pérdida de la contraseña maestra hace irrecuperables los datos cifrados.
