# I1: integración funcional offline y activación pendiente

24 de noviembre de 2026. Rama `i1/backend-oracle-integracion`.
Alcance de cierre: autenticación, cursos, notas, asistencia y su seguridad.
No comprende perfil, chatbot, materiales, recomendaciones ni alertas.

## Auditoría y trabajo reutilizado

El punto de partida tiene 63 archivos pendientes, HEAD `81fd49e`, índice vacío
y divergencia local 2 delante / 1 detrás. Se conserva una instantánea local de
rutas y contenido en `.runtime/i1-functional-offline/baseline.json`, ignorada.
No se sincronizan ramas ni se modifica el worktree de Vaadin o el PR #1.

Los 145 tests de `AUTENTICACION_I1_IMPLEMENTACION_OFFLINE.md` son un resultado
histórico. Su ampliación `AUTENTICACION_I1_CONFIGURACION_Y_HTTP.md` documenta
162 pruebas. Ya estaban implementados y no se reimplementan:

- Configuración externa RS256, custodia/ACL del archivo externo, parser acotado
  de JWK, validación de la pareja RSA y fallo seguro sin configuración completa.
- BCrypt, login HTTP estricto y sanitización 400/401/413/415/429/500/503.
- Limitador con reserva atómica global/origen/identificador y claves opacas;
  puerto obligatorio de infraestructura, sin fallback productivo en memoria.
- Verificación de firma, algoritmo, emisor, audiencia, expiración, estado activo
  y versión actual de credencial. El cambio de versión depende de una lectura
  viva futura, no demuestra revocación inmediata contra Oracle.
- `VerifiedAcademicContextFilter` → `SpringSecurityActorProvider` →
  `MyCoursesService` → `MyCourses` → `PagedCourseQueries`, con identidad del
  servidor, paginación estable y los cuatro campos de curso.
- `ReadGrades` y `ReadAttendance`: entradas `readOwn` para estudiantes y
  `readAssignedStudent` para profesores; autorización por matrícula/asignación
  y comprobación de alcance, orden y límite de todas las filas, incluida la extra.

Las pruebas previas ya cubren usuarios inactivos/ausentes, identidad falsificada,
profesor sin asignación, matrícula ausente, listas vacías, datos cruzados,
errores del repositorio y tokens vencidos/manipulados. No se añaden otras copias
de esas pruebas unitarias.

## Implementación añadida

### Conversión preparada para futuros adaptadores de registros

`AcademicRecordRowMappers` prepara dos `RowMapper` sin bean, conexión ni SQL.
Consume únicamente modelos internos existentes; no crea vistas o contratos
compartidos ni decide cómo se consultarán notas aún no publicadas.

| Modelo | Alias del resultado propuesto, pendiente de aprobar con el SQL futuro |
| --- | --- |
| GradeQueries.Grade | ID, EVALUACION_ID, CURSO_ID, USUARIO_ID, NOTA |
| AttendanceQueries.Attendance | ID, SESION_ID, CURSO_ID, USUARIO_ID, ESTADO |

Estos alias no afirman que las vistas actuales tengan esas columnas. El futuro
SELECT deberá obtener `CURSO_ID` mediante evaluación/sesión y `USUARIO_ID` del
usuario académico del estudiante, convirtiendo explícitamente el ID de perfil
cuando corresponda. No se sustituye `USUARIO_ID` por `ESTUDIANTE_ID`.

Los IDs se leen como decimal y se convierten con `longValueExact`: SQL NULL,
fracciones, negativos, cero y overflow fallan; no se truncan. NOTA conserva null
y su precisión, aplicando las reglas internas existentes. Los cuatro estados
de asistencia mantienen exactamente su valor; no se recortan ni normalizan.
Datos inválidos o columnas ausentes producen `DataIntegrityViolationException`
con mensaje fijo, sin valores, SQL o causa del driver.

Esto completa la conversión, no un adaptador JDBC operativo. Los puertos
`AcademicRecordAccessQueries`, `GradeQueries` y `AttendanceQueries` ya existen
y siguen sin implementación conectada. El SQL futuro deberá volver a comprobar
estado, rol, matrícula y asignación en la misma lectura acotada y ordenada.
Una fila mapeada por sí sola nunca constituye autorización.

`AcademicRecordRowMappersTest` usa filas sintéticas desconectadas del JDK:
ningún DataSource, driver, consulta o motor SQL. Verifica precisión/nulls,
identificadores, rangos, estados y fallos sanitizados.

### Recorrido HTTP de dos solicitudes

`AcademicLoginCoursesHttpTest` añade un login HTTP de test que delega en la
preparación real existente. Usa BCrypt y firma/verificación RS256 reales, claves
y contraseña efímeras en memoria, y repositorios/almacenamiento solo de test.
No escribe material privado. Su controlador está en `src/test`, con perfil
exclusivo; no se registra en producción.

1. POST JSON sobre HTTPS simulado → validación estricta → reserva de intentos →
   credencial BCrypt → usuario académico → emisión de JWT.
2. El JWT devuelto se envía en otro GET → firma/estado/versión → identidad
   académica → servicio/caso de uso → repositorio simulado → página JSON.
3. Se verifica aislamiento entre dos estudiantes y profesores, profesor sin
   cursos asignados, cursor y cuatro campos, ausencia de identidad de cookie,
   headers de identidad ignorados, y contexto de seguridad limpiado.
4. Entre ambas solicitudes se simulan versión cambiada, cuenta inactiva,
   dependencia no disponible y expiración: ninguna alcanza las lecturas de cursos.
5. Solicitud inválida no consume presupuesto; 429 del almacenamiento compartido
   impide nuevas lecturas de credenciales y conserva Retry-After y error detail.

No son ensayos de autenticación Oracle, proxy HTTPS, concurrencia distribuida,
Vaadin o Android. Complementan, no reemplazan, los ensayos reales pendientes.
Una expectativa inicial de Cache-Control sobre un manejador aislado de cursos
se corrigió en el test: ese contrato no define la cabecera y el harness no monta
la cadena Spring Security completa. No se cambió producción para pasar el test.

## Estado real de disponibilidad

| Funcionalidad | Implementado offline | Pendiente de infraestructura/aprobación |
| --- | --- | --- |
| Login | Validación, BCrypt, RS256, fachada HTTP, composición explícita | Adaptadores CAMPUS_AUTH, almacén compartido real, secretos/custodia y registro de endpoint |
| JWT → identidad | Firma/claims, estado y versión por petición, filtro no registrado | Lecturas Oracle reales y ensayos de cambios concurrentes/latencia |
| Mis cursos | Controlador, servicio, caso de uso, paginación, JDBC sobre seis vistas y flujo HTTP offline | Autenticación real validada y apertura deliberada de seguridad |
| Notas/asistencia | Puertos, reglas, paginación, comprobación de alcance y conversión preparada | Vistas/grants aprobados, consultas/adaptadores, visibilidad y API aprobada |
| Clientes | Propuestas OpenAPI y pruebas Jackson/Gson existentes | Aprobación y pruebas Vaadin/Android con la API realmente desplegada |

La cadena de producción solo permite GET `/api/v1/status`; sigue `denyAll` para
el resto. No se añade login, bean de autenticación ni endpoint de registros.
El perfil opcional del controlador de cursos tampoco habilita la seguridad.
`/api/v1/status`, sus contratos y comportamiento no se cambian.

## Integración Oracle: lista precisa y orden

### 1. Aprobación de Jesús/DBA con I1

Revisar `database/oracle/proposals/academic-auth-v1/` sin tratarlo como migración
aprobada. Los scripts conservan su barrera REVIEW_ONLY. Confirmar tipos reales,
PK/FK a USUARIOS.ID, unicidad/comparación binaria de USERNAME, estado/roles,
semántica de bloqueo anterior, única fuente de credenciales y aprovisionamiento
privado BCrypt. No reutilizar USUARIOS.PASSWORD_HASH por defecto.

Propuesta actual: propietario schema-only `MONITOR_AUTH_OWNER`, tabla nueva
`CREDENCIALES_ACADEMICAS`, vistas propias `V_CREDENCIALES_LOGIN` y
`V_CREDENCIALES_ESTADO`, y `MONITOR_IA_V2.V_USUARIOS_AUTH`. CAMPUS_AUTH tiene
CREATE SESSION y SELECT únicamente sobre esas tres vistas, sin DML, tablas
base, roles, ANY o GRANT OPTION. Sus nombres y despliegue necesitan aprobación.

### 2. Adaptadores I1 para CAMPUS_AUTH

- `AcademicCredentials.findByIdentifier`: identificador exacto y lectura
  acotada para detectar ambigüedad; hash solo en memoria del verificador.
- `CredentialStateQueries.findByUserId`: estado, habilitación, bloqueo y versión
  actuales, después de BCrypt y en cada petición firmada.
- `AcademicActorQueries.findByUserId`: estado y rol académico por identidad
  verificada. Aprobar cómo se obtiene de V_USUARIOS_AUTH para autenticación,
  conservando las comprobaciones académicas del adaptador de cursos.

Se necesitan pool/DataSource, credenciales técnicas, TCPS, DNS y timeout propios
de CAMPUS_AUTH, separados del pool CAMPUS_APP. No registrar aún esos beans.
Las consultas de `030_runtime_queries.review.sql` son diseño para revisión,
no consultas aprobadas ni ejecutadas. Revisar su proyección de estado antes
de mapear los puertos; no asumir que el archivo despliega esas proyecciones.

### 3. Mantener la frontera CAMPUS_APP

El único alcance de lectura Oracle validado previamente para CAMPUS_APP es:

- MONITOR_IA_V2.V_USUARIOS_CURSOS
- MONITOR_IA_V2.V_ESTUDIANTES_CURSOS
- MONITOR_IA_V2.V_PROFESORES_CURSOS
- MONITOR_IA_V2.V_CURSOS_LECTURA
- MONITOR_IA_V2.V_MATRICULAS_CURSOS
- MONITOR_IA_V2.V_ASIGNACIONES_CURSOS

`JdbcCourseQueries` conserva esas lecturas y sus parámetros de identidad,
cursor/filtro/límite. El uso de esa consulta paginada en esta etapa solo se
comprueba offline; no se afirma una nueva validación real de Oracle.

Tras despliegue autorizado, comprobar identidad de cada conexión, grants
exactos, acceso negativo de CAMPUS_APP a credenciales y acceso negativo de
CAMPUS_AUTH a tablas/proyecciones académicas no autorizadas. Ningún cliente
recibe contraseñas técnicas, truststore, hashes o claves de firma.

### 4. Infraestructura de seguridad y primer flujo real

I1/operación deben aprobar emisor HTTPS, audiencia, custodia externa/ACL,
rotación/kid y reloj; seleccionar e implementar el backend atómico compartido,
límites, TTL, timeout y origen confiable. Aprobar CORS/CSRF, proxy y logout:
sin sesiones persistentes, borrar el token local no revoca por jti.

Después de autorización separada: probar login correcto/incorrecto, bloqueo,
inactividad, cambio de versión, dependencia caída y separación de cuentas;
repetir el mínimo JDBC y los cuatro OracleReadOnlyIT antes de abrir cursos,
con informes nuevos sin omisiones. Añadir ensayos específicos CAMPUS_AUTH y
de atomicidad/concurrencia del almacén; los cuatro IT históricos no los cubren.
Solo entonces registrar componentes y habilitar explícitamente login/cursos.

### 5. Notas y asistencia

Las cuatro proyecciones candidatas documentadas en
`PREPARACION_NOTAS_ASISTENCIA.md` siguen pendientes; no existen scripts nuevos
de implementación de esas vistas en esta entrega:

| Candidata, no vista aprobada | Columnas mínimas propuestas |
| --- | --- |
| V_NOTAS_LECTURA | ID, EVALUACION_ID, ESTUDIANTE_ID, NOTA |
| V_EVALUACIONES_LECTURA | ID, CURSO_ID |
| V_ASISTENCIAS_LECTURA | ID, USUARIO_ID, SESION_ID, ESTADO |
| V_SESIONES_LECTURA | ID, CURSO_ID |

Jesús e I1 deben aprobar vistas definitivas (o una proyección equivalente con
igual mínimo), privacidad, visibilidad de notas pendientes/publicadas,
matrículas históricas y significado de TARDE/TARDANZA. Cualquier SELECT nuevo
para CAMPUS_APP requiere aprobación explícita; nunca acceso a tablas base.
Si se aprueban más permisos, habrá que revisar deliberadamente el IT que exige
exactamente seis. Ahora ese test permanece intacto.

Después: implementar consultas parametrizadas con límites y autorización en
la misma sentencia, mapear los resultados preparados y probar aislamiento,
datos nulos/ausentes, asignación revocada y estados; luego aprobar DTO/API y
crear endpoints propios y de profesor. No publicar el método genérico execute
como atajo de rol. No implementar escrituras de notas o asistencia.

### 6. Rose y Jesús como consumidores

- Aprobar OpenAPI propuestos de login/cursos/registros sin cambiar los contratos
  compartidos vigentes. No confundirlos con endpoints desplegados.
- Vaadin: definir custodia del token en el servidor y separación de sesiones de
  navegador; nunca usar la selección visual de rol como identidad. El PR #1
  conserva sus datos de demostración y no se modifica aquí.
- Android: transporte HTTPS, almacenamiento de token aprobado, expiración/401,
  403, Retry-After de 429, 503 y paginación por cursor; no guardar credenciales
  Oracle ni tratar rol recibido como permiso del backend.
- Probar ambos clientes contra el contrato final y luego contra el backend
  autorizado; los tests Jackson/Gson no sustituyen esas pruebas extremo a extremo.

## Archivos y validación de esta entrega

Nuevos: `AcademicRecordRowMappers.java`, `AcademicRecordRowMappersTest.java`,
`AcademicLoginCoursesHttpTest.java` y este documento. No se cambian los 63
archivos iniciales, SQL, contratos compartidos, configuración TLS o prueba JDBC.

Validación final: **BUILD SUCCESS**, Java 21.0.13 y Maven offline. Reactor:

~~~powershell
.\mvnw.cmd -o -B -pl backend -am -P!oracle-readonly-it verify
~~~

Ventana local de Lima: 24/11/2026 08:53:55–08:55:22; Maven finalizó a las
08:55:21. Se retiraron variables Oracle y opciones JVM/Maven heredadas del
proceso y se fijó el perfil preparation. Se leyeron XML nuevos de Surefire:

| Módulo | Pruebas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 43 | 0 | 0 | 0 |
| oracle-adapter | 29 | 0 | 0 | 0 |
| backend | 84 | 0 | 0 | 0 |
| Total | 170 | 0 | 0 | 0 |

Son 162 previas más ocho nuevas (cinco de conversión y tres de HTTP), sin sumar
repeticiones. Los OracleReadOnlyIT se excluyeron deliberadamente mediante su
perfil; no se cuentan como aprobados u omitidos. Su XML histórico no cambió.
Las pruebas existentes con dobles JDBC/H2 son locales; no validan Oracle.
Las advertencias de SLF4J y autoanexado del agente Mockito no causaron fallos.

También pasaron 873 controles de propuestas API, 59 del paquete auth/SQL,
1151 de metadatos, 106 de acceso a cursos, 11 de plantillas privadas y 24 de
estructura. Son controles estáticos distintos del total JUnit.

La revisión heurística de Git examinó 238 candidatos, índice vacío y cero
hallazgos de secretos/archivos privados; no certifica todo el historial ni el
contenido de registros antiguos ignorados. `git diff --check` pasó. La primera
revisión restringida no pudo enumerar un directorio privado ignorado; la
repetición autorizada completó el inventario sin publicar su contenido.

La comparación de contenido confirmó los 63 archivos iniciales intactos. Se
añaden únicamente cuatro archivos: 67 pendientes totales (15 modificados y
52 nuevos), ninguno preparado en el índice. HEAD sigue en `81fd49e`, 2 delante
y 1 detrás, sin operaciones de integración o publicación. El worktree I4 sigue
limpio en `3f60a40`, sin modificaciones al PR #1. No se alteran status,
SecurityConfiguration, OracleConfiguration, OracleReadOnlyIT ni los DTO
compartidos. No se registran beans/rutas productivos nuevos.
