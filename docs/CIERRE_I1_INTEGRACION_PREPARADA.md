# I1: integración preparada y condiciones exactas de activación

25/11/2026. Rama i1/backend-oracle-integracion. Esta actualización sustituye
como inventario actual las descripciones históricas de fases anteriores.
El desarrollo comprobable offline no equivale a autenticación productiva ni
a pruebas de las vistas propuestas en Oracle. No se ejecuta SQL/JDBC real.

## Implementado y preparado

| Componente | Resultado | Límite actual |
| --- | --- | --- |
| Password y contratos | 1–72 bytes UTF-8 exactos, sin transformaciones; JSON Schema/OpenAPI consistentes | Alta y cambio de contraseña todavía no tienen flujo aprobado |
| BCrypt | Spring Security 7.1.2, 2b, coste 12, hash crudo de 60 bytes; pruebas reales en memoria | No aprovisiona usuarios ni guarda hashes |
| JWT e identidad | RS256, claves externas, firma/issuer/audience/expiración estrictos, estado/rol/versión en cada petición | No hay claves de producción ni filtro registrado; no se promete revocación real sin Oracle |
| CAMPUS_AUTH | JdbcAcademicAuthQueries implementa los puertos existentes de credenciales, estado y actor | Solo las tres proyecciones propuestas; ausencia/fallo impide autenticar; SQL real pendiente DBA |
| DataSource de autenticación | Pool independiente y diferido, TCPS y verificación de identidad; cuenta exacta CAMPUS_AUTH | Perfil opcional apagado; no se crea cuenta ni se cambia CAMPUS_APP |
| Mis cursos | Flujo HTTP → servicio → caso de uso → repositorio, cuatro campos, autorización y paginación | Cadena denyAll; recorrido con actor/datos Oracle reales pendiente |
| Matrícula y asignación | JdbcAcademicRecordAccessQueries sobre las seis vistas ya autorizadas; parámetros y comprobación de alcance | No consulta notas ni asistencia; semántica SQL pendiente de ensayo real |
| Notas y asistencia | Servicios internos reutilizados, cuatro métodos GET, modelos HTTP locales y errores sanitizados | academic-records-preparation apagado; faltan adaptadores JDBC de registros y aprobación de vistas |
| Publicación de notas | El servicio HTTP exige PublishedGradeQueries; GradeQueries sin ese contrato no sirve como sustituto | No existe implementación productiva ni decisión de estados visibles; no hay fallback |
| Escrituras | Planes internos de docente, validación de valores, matrícula/asignación y relación evaluación/sesión–curso | Sin escritor, transacción, endpoint, privilegios o auditoría ejecutable; solo propuesta |
| Limitador | Puerto compartido, reservas atómicas, claves seudónimas, expiración y fallo cerrado | Ninguna tecnología persistente/compartida está autorizada; no se instala memoria local como alternativa |

La consulta de credenciales usa USERNAME exacto con NLSSORT binario y binds;
lee hasta dos filas y rechaza ambigüedad. Estado conserva habilitación, bloqueo
y versión; el caso de uso compara versión/ID y comprueba vigencia. Actor lee rol
y estado de servidor. No se consulta USUARIOS.PASSWORD_HASH ni se almacena una
segunda fuente. Fallos de conexión, timeout o proyección devuelven error de
identidad sanitizado, sin SQL, parámetros, hash ni excepción original pública.
La validez de esos nombres/tipos de proyección sigue siendo propuesta, no un
hecho obtenido del servidor. No hay escrituras ni ALTER SESSION en el pool auth.

## Configuración preparada, sin activación

OracleAuthPreparationConfiguration solo se carga bajo oracle-auth-preparation.
Declara campusAuthDataSource y campusAuthQueries, no login, usuarios ni permisos.
No abre el pool al construirlo; el primer uso autorizado de JDBC sería el que
intentaría conectar. Las pruebas nunca llaman a Oracle. Se mantienen los
timeouts existentes de transporte y verificación TLS; no se añade keystore.

Variables privadas exclusivas: ORACLE_AUTH_JDBC_URL, ORACLE_AUTH_DB_USER,
ORACLE_AUTH_DB_PASSWORD, ORACLE_AUTH_TRUSTSTORE_PATH,
ORACLE_AUTH_TRUSTSTORE_PASSWORD y ORACLE_AUTH_TRUSTSTORE_TYPE (PKCS12 por defecto).
Sin valores por defecto para endpoint, cuenta o secretos. La cuenta debe ser
CAMPUS_AUTH; CAMPUS_APP y propietarios/DBA se rechazan. La URL exige TCPS,
FREEPDB1 y ninguna credencial o sobreescritura mediante query. Usar el DNS del
certificado. No reutilizar ORACLE_DB_USER/PASSWORD para autenticación. El bean
de cursos usa explícitamente oracleDataSource por @Qualifier, evitando tomar
el pool de autenticación si existen ambos. Ambos pools tienen ciclo de cierre.

AcademicAuthenticationPreparation ya compone los puertos de
JdbcAcademicAuthQueries con BCrypt, claves externas, limitador y JWT. El test
JdbcAuthenticationFlowTest ejercita esa composición y el paso a Mis cursos
mediante una identidad firmada, usando dobles JDBC exclusivamente. No añade
beans ni un login simulado. No hay propiedad que abra SecurityConfiguration:
continúa permitiendo solo GET /api/v1/status y denegando todo lo demás.

| Ruta preparada | Condiciones que faltan antes de abrir |
| --- | --- |
| POST /api/v1/auth/login | Aprobar/desplegar credenciales y vistas; probar CAMPUS_AUTH; implementar almacenamiento atómico autorizado; configurar claves/issuer/HTTPS/origen confiable; registrar frontera HTTP y filtro solo después de revisión |
| GET /api/v1/me/cursos | Identidad anterior verificada, pruebas Oracle con matrícula/asignación y paginación, contrato/clientes aprobados y revisión explícita de reglas Security |
| GET /api/v1/me/cursos/{courseId}/notas | Publicación, proyecciones y SELECT aprobados; adaptador PublishedGradeQueries con filtro en SQL antes de paginar; ensayo de aislamiento y apertura revisada |
| GET /api/v1/me/cursos/{courseId}/asistencias | Proyecciones/SELECT aprobados y adaptador AttendanceQueries con alcance repetido en SQL; semántica de estados y pruebas reales |
| GET /api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas o asistencias | Lo anterior y docente activo asignado, destino matriculado y revalidación SQL; studentUserId selecciona destino, nunca autentica |
| Escrituras académicas | Acordar si forman parte de la entrega funcional, contrato HTTP, reglas, concurrencia, auditoría y permisos independientes; no hay ruta ni implementación de persistencia preparada para activar |

Los modelos HTTP de registros solo devuelven id/evaluacionId/nota o
id/sesionId/estado, más items/limit/hasNext/nextAfterId. Se conserva nota null,
orden por ID, lookahead autorizado y límite 1–100. No se exponen IDs de alcance,
biometría ni datos de perfil. TARDE y TARDANZA siguen siendo distintos.
El controlador rechaza cuerpos GET, filtros desconocidos, repetidos o inválidos.
Las identidades solo llegan desde AcademicPrincipal verificado en servidor.

## Qué depende de Jesús/DBA

- Contrastar ID/USERNAME, PK/unicidad, tipos, rango, collation y usuarios cortos;
  revisar la transición de PASSWORD_HASH NOT NULL sin claves ficticias ni fallback.
- Aprobar y desplegar fuera de este trabajo el SQL revisado: propietario separado,
  credenciales, proyecciones y cuenta técnica bloqueada hasta provisión privada.
  CAMPUS_APP conserva las seis concesiones actuales.
- Verificar vistas y permisos efectivos, transporte TCPS y estado académico;
  proporcionar una ventana de ensayo y datos/identidades autorizados.
- Revisar las nuevas proyecciones de notas/asistencia y referencias a curso/usuario
  antes de permitir adaptadores. No existen scripts aprobados de esas vistas.

## Qué requiere equipo u operación, y qué Java quedará después

- Aprobar USERNAME, publicación de NOTAS.ESTADO (incluyendo histórico/nulos),
  equivalencia o permanencia de TARDE/TARDANZA, y fuente única de credenciales.
- Elegir infraestructura para el limitador atómico compartido. Después I1 debe
  implementar su adaptador y probar TTL, cardinalidad, concurrencia, denegación
  e indisponibilidad en esa infraestructura; esto no es una tarea solo del DBA.
- Aprobar custodia/rotación de claves RS256 externas, issuer, relojes, despliegue
  HTTPS, proxy/origen confiable, CORS/CSRF y manejo de tokens de cada cliente.
- Después de aprobar las vistas y publicación, I1 debe implementar los JDBC de
  notas/asistencia con esas proyecciones exactas y alcance atómico en SQL. No se
  inventa ahora un adaptador de tablas sin permiso ni un nombre de estado visible.
- Registrar la composición y las rutas con reglas de seguridad revisadas, tras
  pruebas reales autorizadas. Abrir primero autenticación, luego cursos y por
  último cada lectura de registros; no abrir un comodín /api/**.
- Si se aprueba escritura: resolver FK de objetivos mediante proyecciones
  autorizadas, privilegios mínimos, estado de publicación, reglas de creación/
  corrección, concurrencia/idempotencia y auditoría en la transacción. Los planes
  internos actuales no son capacidades transferibles ni sustituyen revalidación
  al escribir. No hay SQL ni escritor que pueda ejecutarlos.

## Compatibilidad leída, sin incorporar ramas

PR #1 sigue en borrador hacia i4/web-vaadin, head 3f60a40. Los puertos locales
AcademicAuthentication.Access y AcademicRecordsBackend de Rose coinciden con
las formas propuestas; su UI conserva demos y login visual sin autenticación.
Rose debe revisar el límite real en bytes UTF-8, recordarme=false, expiración,
401/403/429/503 y token solo en servidor Vaadin. No se modifica su código.

PR #2 sigue abierto hacia main, head 6609bde. Sus 114 archivos pertenecen a dl/;
no se importan sus POM, motores ni modelos. dl/INTEGRACION-I1.md propone un puerto
y transporte de laboratorio aún no aprobados, separados del núcleo académico.
Su referencia histórica a I1 en 3531841 está desactualizada: esta revisión no
certifica un merge futuro ni pruebas conjuntas del laboratorio.

Android solo tiene StatusClient implementado en la base inspeccionada. Se
conservan /api/v1/status y DTO Java 17; la autenticación y consumo de estas rutas
requieren implementación del cliente con Jesús y pruebas de contrato acordadas.
El ML local mantiene ModelAvailability(EXPERIMENTAL,false), sin integración
académica ni activación; sus modelos y permisos no se deducen de un JWT.
No se modifica ML, DL, Vaadin, Android ni contratos compartidos en esta entrega.

## Evidencia y criterio de cierre

Las correcciones previas quedaron publicadas en 9689c32 y d739d65. El inventario
exacto de archivos nuevos de esta preparación se obtiene de los commits de
adaptadores, lecturas HTTP, planes propuestos y este informe; sin artefactos privados.
La validación final real del 25/11/2026 con Java Temurin 21.0.13 terminó en
BUILD SUCCESS. Comando raíz: mvnw.cmd -o -B -P!oracle-readonly-it verify.
Inicio 16:12:03 y fin 16:14:43, America/Lima. Los XML nuevos confirman:

| Módulo | Ejecutadas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 47 | 0 | 0 | 0 |
| oracle-adapter | 40 | 0 | 0 | 0 |
| backend | 99 | 0 | 0 | 0 |
| ml | 3 | 0 | 0 | 0 |
| Total | 203 | 0 | 0 | 0 |

DL y web compilaron, sin tests definidos en esta rama. No se suman las
ejecuciones parciales anteriores al total. El contenido histórico de Failsafe
permaneció intacto. BCrypt real siguió produciendo 2b/coste 12/60 bytes.
Los tests nuevos cubren adaptadores, configuración sin conexión, flujo firmado
desde JDBC simulado a cursos, HTTP de registros, ausencia de fuente de notas
publicadas, datos cruzados y planes no ejecutables. Se conservan los casos de
firma manipulada, expiración, contraseña incorrecta, usuario ausente/inactivo,
roles insuficientes, versión cambiada, Oracle simulado caído y limitador caído.
Las identidades, claves y datos de pruebas son exclusivamente sintéticos/efímeros.

Pasaron además 885 controles API, 65 de revisión SQL/auth, 1151 de metadatos
versionados, 106 de alcance de cursos, 11 de acceso privado y 24 estructurales.
Son controles de sintaxis/referencias/invariantes, no validación del motor Oracle.
git diff --check y la revisión heurística de secretos deben permanecer limpios
antes de cada commit; no se publican .runtime, XML, logs, claves o truststores.

Archivos de implementación y pruebas añadidos:

~~~text
application/src/main/java/pe/monitorcampus/application/PublishedGradeQueries.java
application/src/main/java/pe/monitorcampus/application/AcademicWritePreparation.java
application/src/main/java/pe/monitorcampus/application/AcademicWriteTargetQueries.java
application/src/test/java/pe/monitorcampus/application/AcademicWritePreparationTest.java
oracle-adapter/src/main/java/pe/monitorcampus/oracleadapter/JdbcAcademicAuthQueries.java
oracle-adapter/src/main/java/pe/monitorcampus/oracleadapter/JdbcAcademicRecordAccessQueries.java
oracle-adapter/src/main/java/pe/monitorcampus/oracleadapter/OracleAuthPreparationConfiguration.java
oracle-adapter/src/test/java/pe/monitorcampus/oracleadapter/JdbcAcademicAuthQueriesTest.java
oracle-adapter/src/test/java/pe/monitorcampus/oracleadapter/JdbcAcademicRecordAccessQueriesTest.java
oracle-adapter/src/test/java/pe/monitorcampus/oracleadapter/OracleAuthPreparationTest.java
backend/src/main/java/pe/monitorcampus/backend/AcademicRecordsController.java
backend/src/main/java/pe/monitorcampus/backend/AcademicRecordsService.java
backend/src/main/java/pe/monitorcampus/backend/AcademicRecordsPreparationConfiguration.java
backend/src/test/java/pe/monitorcampus/backend/AcademicRecordsHttpTest.java
backend/src/test/java/pe/monitorcampus/backend/security/JdbcAuthenticationFlowTest.java
api/proposals/schemas/AcademicWriteIntentV1.schema.json
~~~

Cambios en fuentes existentes: BackendApplication importa la configuración
auth opcional; OracleConfiguration califica el pool de cursos y ofrece consultas
de vínculos; AcademicApiExceptionHandler abarca los dos controladores conservando
errores de cursos. Se amplían BackendBoundaryTest, MyCoursesSecurityTest y
ProposedApiCompatibilityTest. Se actualizan la propuesta OpenAPI de registros,
api/README y los tres documentos históricos que enlazan este estado.

I1 no puede declararse funcional al 100 % hoy. Los componentes independientes
descritos están preparados, pero quedan decisiones de equipo, adaptadores que
dependen de esas decisiones, despliegue DBA, activación revisada y ensayos reales
con clientes. Las cuatro pruebas JDBC históricas acreditan la conexión de
lectura original, no esta autenticación, las nuevas vistas o escrituras.
