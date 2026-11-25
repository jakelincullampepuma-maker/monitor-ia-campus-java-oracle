# Contratos compartidos

Estado actual I1: [integración preparada y condiciones de activación](../docs/CIERRE_I1_INTEGRACION_PREPARADA.md).
Los controladores de registros se validan offline sin abrir rutas. El esquema
[AcademicWriteIntentV1](proposals/schemas/AcademicWriteIntentV1.schema.json) es
solo una propuesta de planes internos, sin endpoint, permisos o escritor.

`openapi.json` es la referencia inicial y `schemas/` contiene JSON Schema 2020-12.
Solo GET `/api/v1/status` es operativo; el resto tiene `PROPOSED_NOT_IMPLEMENTED`.
No presentar esas rutas como migradas desde FastAPI. El backend deniega su acceso
mientras no exista autenticación Java revisada. Los DTO adicionales se incorporan
junto con su implementación y pruebas; `contracts/` conserva los iniciales y los
DTO aditivos de preparación descritos abajo.
Los nombres y los conceptos de cursos/notas/chat conservan compatibilidad de diseño,
pero los nuevos tokens, errores y respuestas completos todavía requieren paridad.
Cambiar contratos requiere revisión de I1, I4 e I5; ML/DL usan snapshots versionados.
No publicar ejemplos con passwords, JWT o datos individuales reales.

## Fase 2: Mis cursos, preparación offline

La propuesta aditiva está en `proposals/my-courses-v1.openapi.json`. Los nuevos
`CourseSummaryV1` y `MyCoursesPageV1` conservan Java 17 y no dependen de Spring,
Oracle o Vaadin. No se cambia `openapi.json`, `Course.schema.json`, los DTO previos
ni el estado PREPARATION que espera el cliente Android actual.

Cada curso contiene solo id, codigo, nombre y activo. La página separa items,
limit, hasNext y nextAfterId; no inventa descripción, período ni un total.
El cursor es el último ID devuelto cuando hay otra página. El orden es ID
ascendente, el límite predeterminado 20 y el máximo 100; se lee una fila adicional
para detectar continuidad. No garantiza un snapshot entre peticiones concurrentes.
El filtro activo es opcional; su ausencia conserva ambos estados.

El recorrido preparado es controlador REST -> MyCoursesService -> MyCourses -> PagedCourseQueries /
AcademicActorQueries -> JdbcCourseQueries. Se conserva CourseQueries.visibleTo(long)
y su SQL original; la nueva variante paginada ejecuta los filtros y límites en SQL,
con las mismas seis vistas y restricciones por matrícula/asignación. Los atributos
de usuario se vuelven a comprobar en SQL. El nuevo caso de uso incluye solo
estudiantes/profesores activos y no amplía la rama administrativa anterior.

`AuthenticatedActorProvider` es un puerto sin una fuente de autenticación registrada.
El perfil `academic-courses` está desactivado por defecto y no puede arrancar
esta funcionalidad sin una fuente real de identidad y adaptadores de lectura.
Además, Spring Security sigue denegando las rutas académicas incluso si hubiera
un controlador registrado: no se añadió autenticación simulada ni se habilitó GET.
No se aceptan IDs de usuarios/perfiles ni roles del cliente como autorización.

El adaptador `SpringSecurityActorProvider` proyecta únicamente un
`AcademicPrincipal` de un contexto ya autenticado. No es un bean ni autentica
usuarios; exige un futuro mapeo verificado a un usuario académico existente.
No interpreta nombres, autoridades ni la cuenta técnica como identidad académica.

Pendiente de acuerdo I1-I4-I5 antes de publicar: nueva ruta `/api/v1/me/cursos`,
cuatro campos de curso, envoltorio/cursor de paginación, filtro activo y estados
400/401/403/500/503. La fuente de identidad y su vínculo con un usuario existente
son un requisito independiente; no se implementa login ni emisión de tokens.

Las pruebas de SQL usan H2 únicamente en memoria y con dependencia de alcance test.
Los registros artificiales existen solo en las pruebas, nunca en Oracle. Esto no
certifica sintaxis/permisos Oracle ni reemplaza OracleReadOnlyIT. No se han repetido
las cuatro pruebas JDBC reales durante esta preparación; la corrección TLS se conserva.

La [propuesta de autenticación y endpoints](../docs/PROPUESTA_AUTENTICACION_MIS_CURSOS.md)
detalla las decisiones pendientes para integrar el backend con Vaadin y Android.

El manejo de errores de cursos está centralizado y conserva `{detail}`. Las
pruebas HTTP offline cubren el recorrido completo con identidades exclusivas
de test; la cadena de seguridad real continúa denegando las rutas académicas.
Los [servicios internos de notas y asistencia](../docs/PREPARACION_NOTAS_ASISTENCIA.md)
no incorporan SQL, endpoints ni cambios a los contratos compartidos.

El [informe de avance offline](../docs/AVANCE_BACKEND_OFFLINE.md) reúne el inventario
de esta continuación, los resultados por fase y el estado de las rutas.

## Fase 5 de estabilización

La [propuesta de notas y asistencia](proposals/academic-records-v1.openapi.json)
separa las lecturas propias del estudiante de las lecturas del profesor sobre
un destino matriculado. No crea controladores, DTO compartidos, permisos ni
consultas Oracle. Los IDs de alcance internos se omiten de los elementos JSON.
Conserva notas nulas, los cuatro estados de asistencia y páginas acotadas,
sin inventar promedios, períodos, fechas ni atributos biométricos.

El GET de cursos rechaza cuerpos, valores vacíos, aliases booleanos y números
con signos/espacios. Los headers nunca establecen identidad. Estas precisiones
afectan solo a la preparación cerrada; el contrato compartido vigente permanece
intacto. El validador `scripts/verify-api-proposals.ps1` comprueba referencias
y límites de las propuestas durante la verificación estructural offline.

La [auditoría de fase 5](../docs/FASE5_ESTABILIZACION_BACKEND.md) contiene el estado
actual, los riesgos corregidos, la revisión de Git y los acuerdos para I1/I4/I5.

## Preparación de integración de fases 6 a 9

La [guía de integración](../docs/INTEGRACION_I1_API_DESPLIEGUE.md) describe las
operaciones propuestas, paginación, errores y requisitos de despliegue. El
[paquete de ejemplos sintéticos](proposals/examples/academic-read-examples.json)
no representa datos Oracle ni respuestas de endpoints habilitados.

Las pruebas de contrato del backend contrastan el JSON real de cursos con esos
ejemplos, lo consumen con Jackson y Gson 2.13.2 y comprueban Java 17 en los DTO
compartidos. No modifican Vaadin/Android ni equivalen a probar sus aplicaciones.
También verifican notas nulas, estados exactos de asistencia y errores fijos.

Las propuestas de notas/asistencia señalan los métodos de aplicación específicos
de estudiante y profesor. Los servicios y el recorrido de identidad siguen sin
registrarse en producción. El [informe de cierre independiente I1](../docs/CIERRE_I1_FASES6_9.md)
distingue la implementación offline de la autenticación e integración pendientes.

## Contratos académicos para revisión con autenticación propia

Los acuerdos actuales fijan Spring Security propio, BCrypt en una nueva tabla
de credenciales, cuenta técnica separada y JWT sin tabla de sesiones inicial.
El [contrato de login](proposals/auth-v1.openapi.json) se añade como propuesta
de POST /api/v1/auth/login. Cursos y registros conservan sus rutas y proyecciones.
Son cuatro contratos funcionales en tres OpenAPI para evitar duplicar notas
y asistencia, que comparten parámetros y respuestas.

Los dos esquemas de login nuevos están en proposals/schemas. Reutilizan los
nombres de LoginRequest. La revision de BCrypt del 25/11/2026 armoniza la
password del esquema compartido y su copia OpenAPI: maxLength 128 pasa a 72,
con x-max-utf8-bytes=72 y validacion adicional UTF-8 en servidor. No cambia
campos del DTO Java ni TokenResponse.schema.json. Es una restriccion de entrada
que Rose y Jesus deben trasladar a sus clientes; 72 caracteres no garantizan
72 bytes. La nueva respuesta no
inventa nombre ni refresh_token. Antes de aprobar el identificador, comprobar
también que el mínimo heredado de tres caracteres sea compatible con los
USERNAME existentes; esta revisión no cambia usuarios para adaptarlos.

La [matriz de revisión I1](../docs/REVISION_CONTRATOS_ACADEMICOS_I1.md) y el
[diseño de seguridad](../docs/AUTENTICACION_ACADEMICA_JWT_REVISION.md) describen
las decisiones concretas pendientes y el SQL bloqueado para revisión DBA.
No existe login habilitado, JWT emitido ni nuevo acceso Oracle.
