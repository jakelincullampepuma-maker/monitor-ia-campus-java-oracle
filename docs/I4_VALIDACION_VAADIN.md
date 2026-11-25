# Validación local de la migración I4

Fecha: 23/11/2026. JDK Temurin 21.0.13. Vaadin 25.3.5 y Spring Boot 4.1.2
conservados del POM de I4. No se ejecutó SQL, JDBC ni ningún perfil Oracle.

## Compilación y pruebas Maven

Comando desde la raíz del worktree:

```powershell
.\mvnw.cmd -B -pl web -am -Pproduction verify
```

Resultado: **BUILD SUCCESS**. Tres proyectos del reactor: raíz, contracts y web.
El plugin Vaadin preparó los recursos y usó su bundle de producción compatible;
Spring Boot generó el JAR ejecutable. `vaadin-dev` queda fuera del paquete de
producción. No se ejecuta el prototipo React para servir la aplicación Java.

| Suite XML Surefire | Ejecutadas | Fallos | Errores | Omitidas |
| --- | ---: | ---: | ---: | ---: |
| ContractSafetyTest existente | 2 | 0 | 0 | 0 |
| PreviewSafetyTest nueva | 15 | 0 | 0 | 0 |
| DesignResourcesTest nueva | 3 | 0 | 0 | 0 |
| Total | 20 | 0 | 0 | 0 |

Antes de publicar también se ejecutó `mvnw.cmd -o -B test` en todo el reactor
(ocho módulos más la raíz): **36 pruebas offline**, 0 fallos, 0 errores y 0
omisiones. Incluye las 18 pruebas web anteriores; los resultados no se suman
para inventar un total de 56. Las tres pruebas OracleTransportTest solo validan
configuración y rechazo de URLs inseguras, sin abrir conexiones JDBC.
Los 18 controles estructurales existentes también pasaron.

Cobertura nueva: rol visual inválido, módulos restringidos, curso docente fuera de
ámbito, búsqueda/vacíos, inmutabilidad de fixtures, aislamiento de estado personal,
rechazo de acciones inválidas, calendario por curso, notas pendientes distintas de
cero, avisos por UI, campos de login deshabilitados/sin valor, preview cerrado,
API no conectada sin fallback demo, proyección de cuatro campos, límites y recursos
locales decodificables, fuentes y licencias.

No se presenta esta suite como una prueba de autenticación real o autorización
backend. Los servicios reales siguen sin conectar.

## Navegador y comparación visual

Edge local mediante Playwright, viewport escritorio 1440×1000 y móvil 390×844,
sin servicios públicos ni conexión a Oracle. **44 comprobaciones aprobadas**, sin
errores JavaScript de página. Son comprobaciones de navegador, no 44 tests JUnit.

- Portada sin captura de credenciales, selección manual de escenas y pausa.
- Entrada explícita a preview, menú y URL por rol, búsqueda de cursos, vacío,
  detalle, pestañas y diálogo de notas.
- Cambio personal accesible de Kanban; alcance docente y rechazo de módulos ajenos.
- Pantallas secundarias, calendario, perfil, personas, ayuda y pendientes de IA.
- Fotografías cargadas sin imágenes rotas; fuentes locales y ausencia de overflow
  horizontal de página en las rutas verificadas. Las tablas usan scroll interno.
- Menú móvil, cursos, notas, asistencia, dashboard docente y login móvil.
- Segunda instancia con preview desactivado: bloqueo de URL directa incluso con
  parámetros y headers que intentan cambiar el rol o activar el preview.

Se renderizó también el React extraído en localhost con una configuración Vite
aislada, sin ejecutar los plugins de Figma. Las capturas de referencia usaron las
mismas fotos y fuentes originales, interceptadas localmente para evitar imágenes
remotas rotas. Se compararon portada, dashboard y cursos en escritorio/móvil.
Se corrigieron el reset semántico que proporcionaba Tailwind y el botón flotante
móvil. No se afirma equivalencia pixel a pixel de todo el prototipo.

Las capturas y resultados JSON originales permanecen en la carpeta temporal
`.runtime/figma-vaadin` del workspace principal, fuera de Git. Se incluyen únicamente
cuatro capturas revisadas de la aplicación Java en `docs/capturas/i4/` para el PR,
sin escritorio personal, consola ni datos reales. Las pruebas de
cámara, dispositivos físicos y una sesión académica real no forman parte de esta
validación. Los simuladores, formularios secundarios y paneles aún pendientes
figuran expresamente en la matriz de migración.

## Git y seguridad

- Worktree y rama independientes basados en `origin/i4/web-vaadin` (`477137b`).
- Solo hay cambios en `web/` y documentación I4. No se toca backend, Android,
  contratos compartidos, Oracle ni ramas de compañeros.
- I1 mantiene su HEAD, índice y los 63 archivos locales pendientes: verificación
  de SHA-256 contra la instantánea inicial, sin alteraciones.
- `git diff --check` y revisión de archivos nuevos; sin ZIP original, credenciales,
  claves, truststores, logs ni temporales entre los archivos de la entrega.
- Recursos: cinco fotos originales locales, 19 SVG utilizados y fuentes con licencias.
  Se añadió el aviso ISC/MIT, se retiraron diez iconos sin uso y se excluyó el favicon
  del scaffold sin licencia acreditada. La pestaña utiliza el icono de cursos revisado.
- Publicación autorizada solo en la rama de integración y mediante PR en borrador.
  No se integra automáticamente ningún cambio en I4 ni se toca I1 o main.
- Revisión previa: `origin/i4/web-vaadin` sigue en `477137b`, sin commits nuevos de
  Rose. No hay conflictos con la base y no se ejecuta merge ni rebase.
- Se revisaron los 94 candidatos iniciales. La entrega retira diez SVG sin uso y
  el favicon del scaffold sin licencia acreditada, añade el aviso ISC/MIT y cuatro
  capturas revisadas. El inventario final está en `I4_ARCHIVOS_ENTREGA.md`.
