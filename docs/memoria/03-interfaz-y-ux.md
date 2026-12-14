# 3. Diseño de la interfaz y experiencia de usuario

## 3.1 Identidad visual retro años 90 en Material 3

Atalaya adopta una estética de terminal CRT de los años 90 implementada de forma centralizada mediante un tema único en Jetpack Compose (`ui/theme/`), desactivando expresamente el color dinámico de Android 12+ (Material You) para preservar la legibilidad y el contraste en todo momento:

- **Paleta cromática ([`Color.kt`](../../app/src/main/java/es/ulpgc/pamn/atalaya/ui/theme/Color.kt)):**
  - Fondo principal `TerminalBlack` (`#0A0F0A`), superficies `TerminalSurface` (`#0F180F`) y `TerminalSurfaceVariant` (`#142214`).
  - Color principal `PhosphorGreen` (`#00FF41`) y atenuado `PhosphorGreenDim` (`#33C759`).
  - Secundario de aviso `TerminalAmber` (`#FFB000`), error `TerminalRed` (`#FF5252`) y bordes `TerminalOutline` (`#1E6B2E`).
- **Tipografía ([`Type.kt`](../../app/src/main/java/es/ulpgc/pamn/atalaya/ui/theme/Type.kt)):** **JetBrains Mono** (`Regular` y `Bold`, licencia SIL OFL 1.1) en `res/font/`, dimensionada en `sp` para escalar con la configuración del usuario.
- **Geometría ([`Shape.kt`](../../app/src/main/java/es/ulpgc/pamn/atalaya/ui/theme/Shape.kt)):** esquinas rectas (`RoundedCornerShape(0.dp)`) y bordes finos de `1.dp` sin sombras ni degradados.

## 3.2 Biblioteca de componentes reutilizables (`ui/components/`)

Todas las pantallas comparten cinco componentes base para asegurar coherencia visual y accesibilidad:

| Componente | Aspecto visual | Garantía de accesibilidad |
| :--- | :--- | :--- |
| **`RetroButton`** | Botón rectangular (`[ TEXTO ]`) con variantes `PRIMARY`, `SECONDARY`, `WARNING`, `DANGER`. | Altura mínima `48.dp`; `semantics(mergeDescendants = true)` con `contentDescription = text` y texto decorativo oculto (`clearAndSetSemantics`) para que TalkBack no lea corchetes. |
| **`RetroTextField`** | Campo con borde `1.dp` y prefijo `>` en verde o rojo si hay error. | Prefijo `>` marcado con `clearAndSetSemantics {}`; soporte de `supportingText` y `errorMessage` en contraste AA. |
| **`RetroCard`** | Contenedor plano con borde de `1.dp` y elevación `0.dp`. | Agrupa información sin recargar la jerarquía visual ni añadir ruido a lectores de pantalla. |
| **`RetroTopBar`** | Barra superior de consola con divisor inferior `1.dp` y botón de retroceso opcional. | Título marcado con `heading()`, acciones y botón atrás ≥ `48.dp` con descripción en español. |
| **`RetroLogText`** | Líneas de estado con prefijos `[OK]`, `[INFO]`, `[ERROR]`, `[AVISO]`. | `stripTerminalPrefix()` elimina visualmente el prefijo en la descripción hablada para TalkBack y habilita `LiveRegionMode.Polite` en avisos dinámicos. |
| **`RetroToggleRow`** | Fila con borde `1.dp` y `Checkbox` para ajustes y generador. | Toda la fila actúa como único nodo `Role.Checkbox` (`≥ 48.dp`) ocultando el `Checkbox` interno para evitar doble lectura. |
| **`ScanlineOverlay`** | Líneas horizontales negras al 8 % de opacidad cada `4.dp`. | Desactivada por defecto en Ajustes, `clearAndSetSemantics {}` y anulada automáticamente si `ANIMATOR_DURATION_SCALE == 0f`. |

## 3.3 Flujo de pantallas y navegación

El grafo [`AtalayaNavGraph.kt`](../../app/src/main/java/es/ulpgc/pamn/atalaya/ui/navigation/AtalayaNavGraph.kt) coordina 7 destinos reactivos al estado `isUnlocked` de `VaultSessionManager`:

```text
[Boot] ──(animación breve o salto inmediato si scale=0)──▶ [Unlock / Setup (AuthScreen)]
                                                                   │
                                               (desbloqueo válido) ▼
  ┌──────────────────┬─────────────────────────┬──────────── [VaultList] ───────────┐
  ▼                  ▼                         ▼                                    ▼
[Settings]      [Generator]           [CredentialDetail]                    [CredentialForm]
                                               │                                    ▲
                                               └──────────(editar / usar)───────────┘
```

Cualquier transición de `isUnlocked` a `false` (bloqueo manual, `onStop`, inactividad o sensores) fuerza la limpieza de la pila de navegación y redirige automáticamente a `Unlock`, impidiendo acceder al contenido privado mediante el botón *Atrás*.

## 3.4 Prototipo inicial frente a resultado final y accesibilidad

El grupo partió de una interfaz de terminal para el acceso, la consulta de la bóveda y la edición de credenciales. El siguiente boceto reconstruye el planteamiento inicial a partir de las decisiones registradas en el ADR-002. Representa la jerarquía de controles y el efecto CRT que el grupo valoró durante el análisis.

![Reconstrucción del boceto inicial con tres pantallas de terminal: acceso con contraseña maestra, lista de credenciales y edición.](prototipo-inicial.png)

Las capturas del apartado 3.5 permiten comparar esas tres pantallas con la aplicación final. El grupo conservó el fondo oscuro, el verde fósforo, los bordes rectos y el recorrido entre acceso, bóveda y formulario. En la revisión de accesibilidad sustituyó la tipografía pixelada prevista, como *VT323*, por **JetBrains Mono** para mejorar la legibilidad con texto grande. Las líneas de escaneo quedaron como opción desactivada por defecto y se omiten cuando Android tiene las animaciones reducidas.

- **Contraste WCAG AA verificado automáticamente:** [`WcagContrastTest`](../../app/src/test/java/es/ulpgc/pamn/atalaya/ui/theme/WcagContrastTest.kt) valida matemáticamente los 15 pares texto/fondo de la paleta, lo que llevó a subir la opacidad del texto deshabilitado de `0.6f` a `0.85f` en `RetroButton` para superar el umbral `4,5:1`.
- **Teclado y fuentes grandes:** todas las pantallas principales emplean `verticalScroll(rememberScrollState())` e `imePadding()` para evitar recortes al ampliar el tamaño de fuente o abrir el teclado.
- **Validación física con TalkBack (`SM-A556B`):** se comprobó la lectura limpia de botones, alertas y de la máscara de contraseña (*«Contraseña oculta»* en lugar de leer doce símbolos de viñeta).

## 3.5 Capturas reales de la aplicación

Las capturas muestran las pantallas de Atalaya en un emulador Android con datos ficticios. Las tres vistas de gestión de credenciales se obtuvieron con los componentes de interfaz de la aplicación en un escenario local de pruebas.

| Arranque (`BootScreen`) | Alta de contraseña maestra | Desbloqueo de bóveda |
| :---: | :---: | :---: |
| ![Arranque de Atalaya](../capturas/01-boot.png) | ![Alta de contraseña maestra](../capturas/02-setup.png) | ![Acceso a bóveda](../capturas/08-unlock.png) |

| Bóveda local y filtros | Detalle de credencial | Formulario de credencial |
| :---: | :---: | :---: |
| ![Lista de bóveda](capturas/03-boveda-lista.png) | ![Detalle de credencial](capturas/04-detalle-credencial.png) | ![Nueva credencial](capturas/05-nueva-credencial.png) |

| Generador (entropía 122 bits) | Ajustes: biometría y sensores | Ajustes: CRT y backup SAF |
| :---: | :---: | :---: |
| ![Generador de claves](../capturas/06-generador.png) | ![Ajustes de seguridad](../capturas/07-ajustes.png) | ![Copia cifrada y CRT](../capturas/07b-ajustes-backup.png) |
