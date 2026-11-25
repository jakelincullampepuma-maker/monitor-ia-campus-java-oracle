# Migración progresiva Figma Make → Vaadin Flow

Trabajo aislado en `integracion/i4-figma-vaadin`, basado en I4 remoto `477137b`.
La revisión completa del ZIP precedió a los cambios Java; ver
[inventario del original](I4_INVENTARIO_FIGMA_MAKE.md).
La base de Rose se conserva; `PreparationView` cambia únicamente su ruta a
`/preparacion`. El POM web añade la dependencia opcional Vaadin dev para el trabajo
local. No se cambian main, backend, contratos compartidos, Android ni Oracle.

## Pantallas migradas y funcionalidad verificable

| Pantalla | Java / interacción local | Pendiente frente al original |
| --- | --- | --- |
| Portada de acceso | Diseño fotográfico, dos escenas manuales, pausa, acceso a preparación, selector explícito de preview | Autenticación, recuperación y facial reales; no se copia el login de contraseña fija |
| Layout principal | Menú por rol, navegación con URL, búsqueda de módulos, contraer sidebar, menú móvil, salida de preview | Sesión y permisos reales; herramientas secundarias administrativas del original |
| Dashboards de los tres roles | Métricas y accesos demo, cursos, gráfico o recomendación, próxima sesión docente | Datos reales y algunos paneles secundarios del dashboard administrativo |
| Mis cursos / catálogo | Filtros por nombre/código y estado, vacío real del filtro, tarjetas y alcance visual docente | API, cursor real, periodos/gestión de catálogo no acordados |
| Detalle del curso | Hero, pestañas, unidades desplegables, cursos fuera de ámbito rechazados | Contenido completo, materiales y descargas pendientes |
| Notas propias | Promedios sintéticos del original, pendiente sin cero, filtro y diálogo de evaluaciones | Notas reales, visibilidad/publicación y proyección Oracle |
| Notas docentes | Tabla de ejemplo del curso asignado, detalles de solo lectura | Edición, guardado y publicación del libro docente |
| Asistencia | Tabla de registros demo, filtros, alcance por curso | Registro facial/manual, incidencias, API y estados definitivos |
| Kanban / actividades | Búsqueda, instrucciones, cambio personal por selector accesible y aislado por UI | Drag and drop, borradores/publicación docente, entregas y adjuntos |
| Calendario / sesiones | Navegación mensual, fecha demo, detalle de evento y ámbito por curso | Semana, agenda, filtros completos y alta/edición local de eventos |
| Personas | Búsqueda, vacío y perfil sintético en diálogo | CRUD demo completo, matrículas y API administrativa |
| Evaluaciones / anuncios | Tarjetas y detalles de ejemplo | Formularios, borradores y publicación local del original |
| Notificaciones | Filtro y marcar leídas por UI | Avisos reales y servicio push |
| Perfil / configuración | Pestañas académicas y seguridad con estado pendiente | Edición, cambio de contraseña y biometría |
| Ayuda | FAQ desplegables | Canal de soporte real |
| Indicadores | Catálogo de los seis módulos con detalle pendiente | Gráficas específicas y simuladores matemáticos del original; modelos I2/I3 |
| Recomendaciones | Tarjeta visual del original | Motor de recomendación y métricas reales |
| Asistente / EmoScan / auditoría | Vistas honestas de integración pendiente, sin recolectar mensajes/imágenes | Chat preprogramado, cámara, fixtures analíticos y CSV del original; servicios reales |

Esta entrega no declara migrado el 100% del prototipo. Conserva su estructura visual
y una primera aplicación Java navegable; la tabla permite continuar sin confundir
los módulos pendientes con funciones terminadas.

## Seguridad y separación de datos

- El flag de preview es del servidor y está desactivado por defecto. Ningún header,
  parámetro o selector crea una identidad. No hay login falso de producción.
- Los datos de `DemoCatalog`, `DemoRecords` y `DemoCalendar` son exclusivamente
  fixtures. Nunca se usan como sustitución de una respuesta vacía/error de API.
- `PreviewState` tiene ámbito Vaadin UI, no es singleton ni sesión académica.
  El estado personal no modifica el estado docente/oficial de actividades.
- Los puertos `AcademicBackend`, `AcademicAuthentication` y `AcademicRecordsBackend`
  no tienen clientes HTTP activos. No hay SQL, JDBC, tokens ni credenciales.
- Los campos extra del prototipo no se añaden a los contratos reales de cursos.
- No se habilitan escrituras académicas, cargas de archivos, cámara ni biometría.

## Continuación para Rose

1. Revisar este worktree y la propuesta de PR antes de incorporarlo a I4.
2. Priorizar fidelidad de los paneles secundarios y las interacciones demo pendientes
   usando los componentes separados; conservar la etiqueta de demostración.
3. Aprobar con I1/I5 los contratos y los estados de autenticación/errores.
4. Implementar un cliente REST servidor a servidor con identidad verificada;
   separar las vistas autenticadas futuras de `/preview/`.
5. Vincular únicamente datos disponibles, sin crear periodos, promedios ni docentes
   para rellenar campos ausentes. Comprobar autorización en I1 en cada lectura.
6. Ejecutar pruebas de integración con backend y usuarios autorizados después de
   coordinar Oracle, sin reutilizar fixtures como datos reales.

Las evidencias de compilación y navegador se documentan en
[validación](I4_VALIDACION_VAADIN.md). Las capturas/logs se mantienen localmente,
fuera de Git, salvo las cuatro capturas revisadas que acompañan el PR en
`docs/capturas/i4/`. La publicación se limita a la rama de integración y a un PR
en borrador; la incorporación a I4 requiere la revisión de Rose.
