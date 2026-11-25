# Contratos académicos y decisiones para cerrar I1

## Enmienda técnica del 25/11/2026

El resto del documento conserva el inventario y resultados históricos de la
entrega inicial. La implementación offline posterior y el estado Git actual
no se deducen de ese inventario. Véase [los seis bloqueos](REVISION_SEIS_BLOQUEOS_I1.md)
para la revisión actual: BCrypt real $2b$/12, límite de 72 bytes UTF-8 y
preflight de metadatos. Se corrige expresamente el contrato compartido de
password de maxLength 128 a 72, tanto en JSON Schema como en api/openapi.json,
sin cambiar campos Java ni respuestas. Los clientes deben aplicar el límite
en bytes; x-max-utf8-bytes es una anotación y no lo valida por sí sola.
Login y rutas académicas continúan cerrados en producción. No hay SQL aprobado.

El alcance es autenticación, cursos, notas, asistencia y su seguridad e
integración. Estos entregables son propuestas revisables, sin publicación,
sin cambios Oracle y sin sincronizar la divergencia Git pendiente.

## Cuatro contratos funcionales

| Contrato | Operaciones propuestas | Archivo y estado |
| --- | --- | --- |
| Autenticación | POST /api/v1/auth/login | api/proposals/auth-v1.openapi.json; sin implementación |
| Mis cursos | GET /api/v1/me/cursos | api/proposals/my-courses-v1.openapi.json; implementación offline bloqueada |
| Notas | GET /api/v1/me/cursos/{courseId}/notas y GET /api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas | api/proposals/academic-records-v1.openapi.json; servicios internos, sin JDBC/HTTP |
| Asistencia | GET /api/v1/me/cursos/{courseId}/asistencias y GET /api/v1/cursos/{courseId}/estudiantes/{studentUserId}/asistencias | Mismo archivo de registros, sin duplicar esquemas o rutas |

Las seis operaciones son propuestas: un POST de autenticación sin escritura
Oracle y cinco GET académicos. No se cambia api/openapi.json ni los contratos
compartidos vigentes. El login nuevo reutiliza nombres de LoginRequest mediante
allOf y límites específicos de la nueva ruta. TokenResponse anterior requiere
nombre: el nuevo esquema separado lo omite y añade expires_in. No se inventa
un nombre para aparentar compatibilidad; Rose y Jesús deben aprobar la versión.
No se crean DTO Java nuevos antes de aprobar estos contratos.

## Datos y visibilidad

Cursos conserva exclusivamente id, codigo, nombre y activo. Estudiante activo
lee matrículas propias; profesor activo lee cursos asignados. No hay rol admin
en Mis cursos. El SQL paginado nuevo todavía necesita ensayo Oracle autorizado;
las cuatro pruebas JDBC históricas no acreditan ese recorrido con actores reales.

Notas propone id, evaluacionId y nota decimal nullable, compatible con
GradeQueries. No convierte null en cero, calcula promedios o inventa evaluaciones.
Falta acordar pendientes/publicadas e histórico. Las proyecciones candidatas
actuales no contienen un campo de publicación. El DDL versionado sí contiene
NOTAS.ESTADO VARCHAR2(20 CHAR) NOT NULL, pero no define qué literal significa
publicada. Jesús debe verificarlo en Oracle y el equipo aprobar su semántica y
proyección interna antes de implementar un filtro. No se propone alterar NOTAS
ni añadir un estado público al DTO para resolver esta incertidumbre.

Asistencia propone id, sesionId y estado, compatible con AttendanceQueries.
Conserva PRESENTE, TARDANZA, AUSENTE y TARDE. La equivalencia entre los dos
estados de tardanza no está aprobada. No incluye biometría, fechas, períodos
ni filtros que las vistas candidatas no proporcionan.

Las rutas propias usan readOwn y obtienen el estudiante de la identidad
verificada. Las de profesor usan readAssignedStudent: studentUserId selecciona
un destino que debe estar matriculado en un curso asignado al actor. No autentica
al profesor ni es el ID de ESTUDIANTES. Nunca usar execute para ampliar estas
rutas con administración interna. Cada consulta futura revalidará alcance en SQL.

Las vistas candidatas de notas/asistencia siguen en
[preparación de registros](PREPARACION_NOTAS_ASISTENCIA.md#proyecciones-oracle-que-habría-que-acordar).
No forman parte del nuevo SQL de credenciales ni reciben concesiones.

## Paginación y errores

Los GET mantienen orden ID ascendente, cursor afterId >= 0, limit 1 a 100 y
default 20. El servidor lee como máximo limit+1 dentro del alcance y valida
incluso la fila extra. Respuesta: items, limit, hasNext, nextAfterId nullable.
Sin total ni snapshot entre peticiones. Conservar filtros al continuar.
Solo cursos admite activo=true/false. No se añaden filtros de identidad.

Rechazar parámetros desconocidos, vacíos, repetidos, cuerpos GET y valores
ambiguos. IDs y cursores usan int64 en el contrato existente; Java/Android
deben usar long/Long. Los atributos numéricos de Oracle mantienen sus propios
límites al validar sujetos y vínculos.

| HTTP | Significado acordable y tratamiento |
| --- | --- |
| 200 | Resultado válido, incluida página vacía si el actor está autorizado |
| 400 | Solicitud inválida; no reflejar sus valores |
| 401 | JWT ausente/inválido/expirado o login rechazado; sin distinguir existencia de cuenta |
| 403 | Actor autenticado sin autorización sobre el destino; no revelar si existe |
| 413 / 415 | Solo login: cuerpo excesivo / tipo distinto de JSON |
| 429 | Solo login: rate limit, con Retry-After; sin reintento automático de contraseña |
| 500 | Error interno sanitizado |
| 503 | Identidad/Oracle temporalmente indisponibles; nunca lista vacía ni JWT emitido como fallback |

Todos los errores conservan {detail}. El futuro 401 de rutas Bearer debe añadir
WWW-Authenticate apropiado sin mensajes internos; el login no pide un token
previo. Esta entrega no cambia los handlers actuales ni abre rutas.

## SQL revisable y seguridad

[Diseño de seguridad](AUTENTICACION_ACADEMICA_JWT_REVISION.md) especifica
credenciales, JWT, aprovisionamiento, bloqueo y logout sin sesiones.
Los cuatro scripts están en database/oracle/proposals/academic-auth-v1:
010_credentials, 020_verify, 030_runtime_queries y 090_rollback, todos review.sql.
Cada script se detiene antes de su cuerpo en SQL*Plus/SQLcl. No se llama desde
un instalador. No ejecutar fragmentos seleccionados ni quitar la barrera como
parte de esta revisión; preparar después una migración aprobada.

La validación offline comprueba JSON, referencias, estructura de contratos y
límites de seguridad del SQL como texto. No equivale a un parser Oracle ni
demuestra que el DDL funcione en FREEPDB1. Esa validación se reserva al DBA
en un entorno/ventana posteriormente autorizados.

## Aprobaciones exactas

| ID | Decisión propuesta pendiente | Revisión |
| --- | --- | --- |
| A1 | USUARIOS.USERNAME exacto como identificador, sin alias email ni normalización | I1, Jesús y Rose |
| A2 | Nueva tabla como única fuente del nuevo login, sin fallback anterior; comprobar consumidores y bloqueos legacy de USUARIOS | I1 y Jesús, con equipo |
| A3 | Propietario schema-only, tres proyecciones, cuenta CAMPUS_AUTH, tablespace/cuota y administración privada | Jesús/DBA e I1 |
| A4 | BCrypt 2b, coste inicial 12, rango almacenado 12–14; política y canal de aprovisionamiento/cambio | I1, Jesús y Rose |
| A5 | RS256, RSA >=3072, TTL 300 s, reloj estricto, issuer HTTPS, audience y custodia/rotación de claves | I1 y responsables del despliegue |
| A6 | Revalidación por petición de VERSION_CREDENCIAL; logout local sin revocación individual ni refresh | I1, Jesús y Rose |
| A7 | Nuevo TokenResponse sin nombre, con expires_in y rol para UI; recordarme solo false; tamaños/rate limiter | I1, Rose y Jesús |
| A8 | Cuatro campos y paginación de cursos; versiones, errores y navegación de clientes | I1, Rose y Jesús |
| A9 | Visibilidad de notas y campos autorizados necesarios para imponerla | I1, Jesús y Rose |
| A10 | Semántica de asistencia y proyecciones mínimas; ningún campo biométrico | I1, Jesús y Rose |
| A11 | Vistas/SELECT nuevos de registros y revisión futura del test de exactamente seis permisos | Jesús e I1 |
| A12 | HTTPS, sesión Vaadin/token Android, protección CSRF, orígenes, pruebas y activación | Rose, Jesús e I1 |

Los acuerdos base de Spring propio, nueva tabla, BCrypt, cuenta técnica separada
y JWT sin tabla de sesiones no se vuelven a someter como decisiones abiertas.
La matriz concreta los detalles necesarios para implementarlos con seguridad.

## Revisión de Jesús y de Rose

Jesús debe contrastar tipos/PK/USERNAME del esquema real con el versionado,
aprobar propietario, cuota y cuenta bloqueada, revisar REFERENCES y los tres
SELECT, y verificar que ningún permiso de CAMPUS_APP cambie. Revisará DDL con
commit implícito, copia protegida y reversión sin CASCADE, integridad del vínculo,
estado académico y proceso administrativo de contraseñas. No se solicitan aún
usuarios nuevos, datos, credenciales, migraciones ni ampliación de vistas.

Rose debe aprobar ruta/versionado de login, ausencia de nombre/refresh,
caducidad y reautenticación; revisar el flujo server-side de Vaadin, sesión
segura de UI, CSRF y tratamiento de 400/401/403/429/503. Validará cursos y
los dos contratos de registros sin convertir ejemplos en datos reales.
Jesús hará la misma revisión de consumo para Android, incluida precisión
de IDs, nulos, transporte y eliminación del token.

## Orden de implementación después de la revisión

1. Aprobar la matriz y resolver Git mediante autorización separada.
2. Preparar y aprobar migración/provisión DBA; no reutilizar un instalador viejo.
3. Implementar repositorios de autenticación de solo lectura, BCrypt, emisión
   y validación JWT, versión por usuario y adaptador HTTP/Spring real.
4. Probar firma inválida, claims, expiración, bloqueos, versiones, límites,
   aislamiento y fallos de dependencias offline; después ensayos autorizados.
5. Revisar por separado apertura de login y Mis cursos; validar paginación
   Oracle e integración Vaadin/Android.
6. Aprobar visibilidad/vistas de notas y asistencia; implementar sus JDBC y API,
   con autorización repetida en SQL. Ensayar e integrar cada servicio.

GET /api/v1/status conserva su comportamiento. No hay commits, push, merge,
rebase, JDBC real o SQL ejecutado como parte de estos entregables.

## Validación offline de esta entrega

BUILD SUCCESS con Java 21.0.13. Ejecución terminada el 21 de noviembre de 2026
a las 22:10 de Lima: Maven offline, reactor backend con dependencias y perfil
oracle-readonly-it explícitamente desactivado. Variables Oracle retiradas del
proceso de pruebas. Los XML nuevos de Surefire confirman:

| Módulo | Ejecutadas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 43 | 0 | 0 | 0 |
| oracle-adapter | 24 | 0 | 0 | 0 |
| backend | 42 | 0 | 0 | 0 |
| Total | 123 | 0 | 0 | 0 |

Las cuatro pruebas añadidas cubren contrato de solicitud, respuesta versionada,
JWT sin sesiones ficticias y denegación del POST propuesto con la cadena real.
La comprobación existente de bytecode Java 17 ahora incluye LoginRequest,
además de los DTO de cursos. No se añade un DTO compartido de autenticación
antes de su aprobación. El XML histórico de Failsafe permanece sin cambios.

Pasaron 873 controles de propuestas y referencias, 59 del diseño SQL/auth,
1151 de metadatos previos, 106 de acceso a cursos, 11 de plantillas privadas y
24 de estructura. Son controles estáticos, no consultas Oracle ni JUnit.
La revisión heurística de Git examinó 198 candidatos, con cero hallazgos y
cero archivos preparados en el índice; no certifica todo el historial ni
el contenido de registros privados ignorados.

## Archivos de la entrega

Doce nuevos, con rutas relativas al repositorio:

~~~text
api/proposals/auth-v1.openapi.json
api/proposals/schemas/AcademicLoginRequestV1.schema.json
api/proposals/schemas/AcademicTokenResponseV1.schema.json
backend/src/test/java/pe/monitorcampus/backend/AcademicAuthProposalTest.java
database/oracle/proposals/academic-auth-v1/010_credentials.review.sql
database/oracle/proposals/academic-auth-v1/020_verify.review.sql
database/oracle/proposals/academic-auth-v1/030_runtime_queries.review.sql
database/oracle/proposals/academic-auth-v1/090_rollback.review.sql
database/oracle/proposals/academic-auth-v1/README.md
docs/AUTENTICACION_ACADEMICA_JWT_REVISION.md
docs/REVISION_CONTRATOS_ACADEMICOS_I1.md
scripts/verify-academic-auth-review.ps1
~~~

Diez modificados:

~~~text
api/README.md
api/proposals/academic-records-v1.openapi.json
api/proposals/my-courses-v1.openapi.json
backend/src/test/java/pe/monitorcampus/backend/MyCoursesSecurityTest.java
backend/src/test/java/pe/monitorcampus/backend/ProposedApiCompatibilityTest.java
docs/AUTENTICACION_I1_PREPARACION.md
docs/INTEGRACION_I1_API_DESPLIEGUE.md
docs/PROPUESTA_AUTENTICACION_MIS_CURSOS.md
scripts/verify-api-proposals.ps1
scripts/verify-structure.ps1
~~~

No se modifican código Java de producción, DTO compartidos, contratos vigentes,
scripts de las 38 tablas, seis vistas actuales, TLS o módulos de compañeros.
Los auxiliares de ejecución e informes de esta revisión permanecen ignorados
en .runtime. La rama continúa ahead 2, behind 1 y sin sincronización.
