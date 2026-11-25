# Preparación interna de notas y asistencia

Actualización 25/11: [integración preparada I1](CIERRE_I1_INTEGRACION_PREPARADA.md)
registra los controladores y servicios HTTP deshabilitados, la dependencia de
PublishedGradeQueries y el adaptador de vínculos sobre las seis vistas existentes.
La evidencia del 21/11 que sigue no acredita vistas nuevas ni JDBC de registros.

21 de noviembre de 2026. Backend de Jakelin en la rama i1/backend-oracle-integracion.

El backend puede avanzar offline con servicios de lectura y reglas de acceso
independientes de Oracle. ReadGrades y ReadAttendance están implementados como
servicios internos; ahora tienen preparación HTTP opcional, sin adaptadores JDBC
de registros ni contratos REST publicados. Las seis vistas de cursos siguen siendo el único
alcance Oracle autorizado; esta preparación no solicita ni aplica permisos.

## Servicios y autorización

AcademicReadAuthorizer toma la identidad exclusivamente de AuthenticatedActorProvider.
Verifica que AcademicActorQueries devuelva ese mismo usuario activo con un rol
conocido. Los identificadores de curso y estudiante seleccionan el destino de
una consulta interna; nunca establecen la identidad de quien consulta.

AcademicRecordAccessQueries debe resolver matrícula y asignación con información
académica del servidor. Si no existe el destino matriculado, falta el vínculo
o sus identificadores no coinciden, el servicio deniega la lectura antes de
consultar registros. Un estudiante que solicita otro usuario se rechaza antes
de consultar sus vínculos.

| Rol | Regla interna de lectura |
| --- | --- |
| estudiante | Solo sus propios registros y con matrícula en el curso |
| profesor | Solo un estudiante matriculado en un curso asignado al profesor |
| admin | Conserva la regla de lectura de AcademicAccess; además exige actor activo y destino matriculado |
| Sin identidad, inactivo o rol desconocido | Denegado |

AcademicAccess.mayReadGrade conserva su comportamiento anterior. La regla nueva
mayReadAttendance reutiliza esa misma política de lectura. El acceso administrativo
es una regla interna existente; no habilita administración ni cambia Mis cursos,
que sigue limitado a estudiantes y profesores. No se añade ningún servicio de
escritura ni se usa mayWriteGrade para ejecutar operaciones.

AcademicReadScope tiene un constructor accesible solo desde el paquete de aplicación y
transporta actor, curso y estudiante al puerto de lectura. No es un DTO de
petición ni se deserializa desde el cliente. Cada llamada vuelve a comprobar
identidad y autorización, sin almacenar permisos entre solicitudes.

## Registros y paginación internos

GradeQueries devuelve ID de nota, evaluación, curso, usuario del estudiante y
nota decimal. La nota puede ser nula; no se convierte en cero. Se preserva el
valor y se rechazan datos fuera de 0 a 20 o con más de dos decimales, conforme
al rango y precisión del esquema local. No se calculan promedios, pesos, notas
faltantes ni estados de publicación.

AttendanceQueries devuelve ID de asistencia, sesión, curso, usuario del estudiante
y estado. AttendanceStatus conserva exactamente PRESENTE, TARDANZA, AUSENTE y
TARDE, los valores admitidos por el CHECK local. La coexistencia de TARDE y
TARDANZA debe resolverse con el equipo; el código no los transforma. No se leen
rostros, confianza, liveness, imágenes ni otros datos biométricos.

Estos registros son modelos internos. No sustituyen MyGrades.schema.json ni
constituyen contratos acordados con Vaadin o Android.

La [propuesta OpenAPI de registros académicos](../api/proposals/academic-records-v1.openapi.json)
describe una posible respuesta pública compatible con estos servicios. Omite los
IDs internos de curso/estudiante de cada elemento y no agrega controladores ni
DTO al módulo compartido. Su publicación y los filtros de notas publicadas siguen
pendientes de acuerdo; la propuesta no sustituye el esquema MyGrades vigente.

AcademicRecordPageRequest exige cursor de ID no negativo y límite de 1 a 100,
con referencia predeterminada de 20. Los puertos reciben hasta `limit + 1` como
límite de lectura. AcademicRecordPage valida orden ascendente, ausencia de
duplicados y alcance de curso/estudiante de todas las filas, incluida la fila
adicional, antes de devolver una página inmutable. No inventa totales.

Un futuro adaptador deberá aplicar esos límites dentro de SQL y volver a
comprobar estado, matrícula y asignación en la misma consulta. La autorización
previa no sustituye ese filtro: pueden cambiar los vínculos entre consultas.
Los errores de los puertos se propagan; no se convierten en listas vacías.

## Proyecciones Oracle que habría que acordar

El esquema versionado contiene NOTAS, EVALUACIONES, ASISTENCIAS y SESIONES_CLASE,
pero CAMPUS_APP no está autorizado a leerlas directamente. Las siguientes son
proyecciones mínimas candidatas, no vistas existentes ni SQL listo para ejecutar:

| Proyección candidata | Columnas mínimas según los puertos actuales | Relación |
| --- | --- | --- |
| V_NOTAS_LECTURA | ID, EVALUACION_ID, ESTUDIANTE_ID, NOTA; ESTADO interno pendiente de aprobación | Perfil de estudiante y evaluación; filtro de publicación acordado |
| V_EVALUACIONES_LECTURA | ID, CURSO_ID | Curso de la evaluación |
| V_ASISTENCIAS_LECTURA | ID, USUARIO_ID, SESION_ID, ESTADO | Usuario académico y sesión |
| V_SESIONES_LECTURA | ID, CURSO_ID | Curso de la sesión |

El DDL local ya declara NOTAS.ESTADO VARCHAR2(20 CHAR) NOT NULL. Eso no
confirma su presencia ni los valores existentes en Oracle, ni determina qué
significa publicada. El DBA debe verificar metadatos y el equipo acordar los
estados visibles para estudiante/profesor, nulos e histórico. Solo entonces se
podrá filtrar en servidor mediante una proyección autorizada; el campo interno
no se añade automáticamente al contrato público. No hay nuevo SQL de estas
vistas ni autorización para consultar las tablas base. TARDE y TARDANZA siguen
sin transformación hasta un acuerdo explícito.

La conversión entre ESTUDIANTE_ID y el usuario académico usaría la vista de
estudiantes ya autorizada. La matrícula, asignación, rol y estado seguirían
utilizando las seis vistas de cursos. Los puertos no permiten confundir el ID
de perfil de estudiante con el ID de usuario.

Una futura revisión con Jesús e I1 deberá decidir las vistas definitivas y
SELECT únicamente sobre las proyecciones aprobadas, manteniendo denegadas las
tablas base. Se necesitan pruebas negativas y revisión de privacidad antes
de ampliar el alcance. OracleReadOnlyIT verifica exactamente los seis permisos
actuales: si algún día se aprueban otros, su expectativa deberá revisarse de
forma explícita junto con esa nueva política. Ahora permanece intacta.

## Estado HTTP y errores

GET `/api/v1/status` sigue operativo en PREPARATION. GET `/api/v1/me/cursos`
permanece como propuesta cerrada, con controlador, servicio HTTP, caso de uso
y repositorio preparados. Las cuatro rutas propuestas de notas/asistencia tienen
un controlador bajo academic-records-preparation; permanece denegado incluso
activando el perfil y requiere un adaptador de publicación aprobado, hoy ausente.

Los errores preparados de cursos mantienen `{detail}` para 400, 401, 403, 500
y 503. El manejador está limitado a los controladores académicos; no cambia la respuesta
de estado. Las excepciones no exponen mensajes SQL ni detalles internos. La
cadena de seguridad deniega las rutas académicas también ante una identidad
autenticada; sus respuestas 401 y 403 usan JSON sanitizado.

Las pruebas MockMvc del flujo usan identidades fijas y repositorios en memoria
exclusivamente en src/test. No representan un login de producción. Otra prueba
conserva los filtros reales de seguridad e inserta únicamente una identidad de
test después de cargar el contexto, para comprobar la denegación sin reemplazar
la regla denyAll. Las fixtures no se empaquetan en el backend.

## Próximos cambios que necesitan acuerdo

La [propuesta de autenticación de Mis cursos](PROPUESTA_AUTENTICACION_MIS_CURSOS.md)
recoge la fuente de identidad, el vínculo con usuarios existentes y los contratos
que deben acordar I1, Rose y Jesús. Para notas y asistencia también falta definir
campos públicos, visibilidad de notas pendientes o publicadas, cálculo de promedios,
tratamiento de matrículas históricas, alcance administrativo y semántica de estados.

Estos acuerdos y las proyecciones Oracle condicionan la conexión futura y la
publicación de endpoints. No impiden continuar con validaciones, servicios internos
y pruebas offline del backend. Los registros sintéticos de las pruebas existen
solo en memoria y no se insertan en Oracle.

## Archivos de la preparación interna

- AcademicRecordAccessQueries define el puerto de vínculos académicos.
- AcademicReadAuthorizer y AcademicReadScope resuelven y transportan la autorización.
- GradeQueries y AttendanceQueries definen las lecturas y sus registros internos.
- ReadGrades y ReadAttendance implementan los servicios de aplicación.
- AcademicRecordPageRequest y AcademicRecordPage acotan y validan las páginas.
- AcademicAccess añade la regla de lectura de asistencia y AttendanceStatus define estados.
- AcademicRecordsTest prueba identidad, reglas, alcance, paginación y fallos con fixtures.

La compilación se verifica con Java 21 y `mvnw.cmd -o -B -pl backend -am verify`,
sin el perfil oracle-readonly-it. Las cuatro pruebas JDBC históricas y su
corrección TLS_VERSION se conservan; no se repiten durante esta fase offline.

## Entradas específicas de lectura preparadas en fase 7

ReadGrades y ReadAttendance incorporan `readOwn(courseId, page)`, que exige rol
estudiante y deriva el destino de la identidad confiable, y
`readAssignedStudent(courseId, studentUserId, page)`, que exige rol profesor,
matrícula del destino y asignación al curso. Comparten la autorización, lectura
acotada y comprobaciones de alcance existentes; no crean una segunda política.

Un estudiante no puede usar el método de profesor ni siquiera con su propio ID.
Un profesor no puede usar la lectura propia de estudiante. El rol administrativo
tampoco accede por estas entradas. El método `execute` conserva su política
interna anterior y no debe utilizarse para implementar estas futuras rutas.
Cada llamada resuelve una sola vez la identidad antes de comprobar sus vínculos.

Las pruebas AcademicRecordRoutesTest verifican esa selección de rol y destino,
la separación entre actor y estudiante, matrícula y asignación. Siguen vigentes
las pruebas existentes de estado, paginación, filas cruzadas y errores. No se
crearon beans, SQL ni controladores adicionales.
