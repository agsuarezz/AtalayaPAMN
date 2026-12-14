# 8. Proceso de desarrollo y gestión del proyecto

## 8.1 Organización del grupo

El Grupo 30 partió de un plan de trabajo por funcionalidades. El grupo diseñó y revisó de forma conjunta las decisiones de seguridad, datos e interfaz. Cada incremento pasó por revisión de código y comprobaciones de compilación y pruebas antes de integrarse en la rama principal. El grupo validó los recorridos completos al consolidar la aplicación.

## 8.2 Etapas del proyecto

1. **Análisis y diseño.** El grupo definió los requisitos, el modelo de amenazas, la arquitectura por capas y el tema de terminal. También preparó el entorno de compilación y la integración continua.
2. **Implementación incremental.** El grupo incorporó primero la criptografía y la persistencia, y después la autenticación, la gestión de credenciales, el generador, los sensores, la comprobación de filtraciones y la copia cifrada.
3. **Pruebas y accesibilidad.** El grupo verificó los recorridos de uso, comprobó el contraste y TalkBack y probó la biometría y los sensores en un dispositivo físico.
4. **Preparación de la entrega.** El grupo consolidó las instrucciones de compilación y demostración, el registro de pruebas y esta memoria.

## 8.3 Seguimiento y ajustes de planificación

El plan inicial contemplaba plantillas de incidencias. Durante la implementación, el grupo llevó el seguimiento en una lista de tareas documentada y utilizó ramas de trabajo, commits descriptivos y solicitudes de integración revisadas. La integración continua ejecutaba las pruebas unitarias y compilaba la aplicación con JDK 25 en cada solicitud.

La validación de accesibilidad llevó al grupo a cambiar la tipografía y los efectos decorativos del diseño inicial. El grupo trasladó la prueba de persistencia de preferencias a un entorno Android tras detectar un fallo de reemplazo de archivos en Windows. Estos ajustes se incorporaron a los casos de prueba y a la validación final.
