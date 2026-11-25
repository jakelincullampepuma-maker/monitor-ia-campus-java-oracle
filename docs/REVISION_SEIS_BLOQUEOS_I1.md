# Revisión de los seis bloqueos I1

25/11/2026. Rama i1/backend-oracle-integracion. Revisión local para Jesús y
Rose; no autoriza SQL, JDBC, despliegue, nuevas cuentas ni apertura de rutas.

| Punto | Estado | Evidencia y siguiente condición |
| --- | --- | --- |
| 1. Límite de contraseña | RESUELTO | PasswordInput ya rechazaba más de 72 bytes UTF-8 antes de consultar credenciales o invocar BCrypt. Se corrigen los contratos que anunciaban 128 y se refuerza la entrada directa del adaptador. Alta y cambio de contraseña no existen; el cálculo de hash preparado reutiliza la misma validación. |
| 2. BCrypt real y formato SQL | RESUELTO | El adaptador ya estaba configurado explícitamente con BCryptVersion.$2B y coste 12. Las pruebas usan ese mismo adaptador para generar/verificar hashes en memoria, comprobar 60 bytes y el patrón real del CHECK propuesto. El CHECK no necesitó cambios. Esto no certifica su ejecución en Oracle. |
| 3. USUARIOS.ID y USERNAME | PENDIENTE DBA | La referencia versionada es ID NUMBER(10,0) y USERNAME VARCHAR2(50 CHAR), no metadatos de la instancia. El borrador ahora detiene el preflight ante tipos, nulabilidad, PK/unicidad o rango incompatibles. El DBA debe contrastar collation, claves y nombres existentes de menos de tres caracteres. |
| 4. TARDE/TARDANZA | PENDIENTE ACUERDO DEL EQUIPO | Se conservan ambos valores sin equivalencia automática. Aprobar significado, compatibilidad de clientes y eventual estrategia de transición antes de cambiar enum, contrato o CHECK. |
| 5. Notas publicadas | PENDIENTE ACUERDO DEL EQUIPO | NOTAS.ESTADO existe en el DDL versionado como VARCHAR2(20 CHAR) NOT NULL. El DBA debe verificarlo; el equipo debe acordar los valores visibles para cada rol, nulos e histórico. La vista candidata necesitaría ese estado interno o un filtro equivalente aprobado en servidor. Sin ello no se publicará la API. |
| 6. USUARIOS.PASSWORD_HASH NOT NULL | PENDIENTE ACUERDO DEL EQUIPO | El esquema versionado obliga a informar el campo al crear un usuario. No se toca ni se usa como fallback. Acordar una única fuente de autenticación, retirar consumidores antiguos y aprobar con DBA una transición antes de futuras altas. No generar valores ficticios, copiar ni sincronizar contraseñas. |

## Cambios exactos de contraseña y contrato

- api/schemas/LoginRequest.schema.json y su copia en api/openapi.json:
  password.maxLength pasa de 128 a 72; se añaden x-max-utf8-bytes=72,
  x-transformations=NONE y descripción explícita. Los nombres de campos,
  DTO y respuestas no cambian. Es una restricción de entrada más estricta
  que Rose y Jesús deben trasladar a sus formularios.
- AcademicLoginRequestV1 conserva 72 bytes y hereda el esquema compartido
  corregido. maxLength cuenta puntos de código, no bytes; la anotación x-max
  no sustituye la validación del servidor. LoginRequest Java es transporte
  pasivo, compatible con Java 17, no una frontera de confianza.
- PasswordInput valida UTF-8 estricto, rechaza NUL, Unicode mal formado y
  exceso; no recorta, normaliza, transforma, trunca ni prehashea. Se conserva
  el orden de validación del caso de uso antes de reservar intentos, consultar
  credenciales o ejecutar BCrypt. El adaptador aplica la misma política al
  cálculo y a la verificación, incluso si se invoca directamente.
- No existe alta ni cambio de contraseña HTTP/administrativo implementado.
  El método de cálculo preparado no registra ni persiste credenciales. El
  mínimo propuesto de 15 caracteres para futuras altas continúa pendiente.

## Evidencia y alcance de las pruebas

BCryptSqlCompatibilityTest genera hashes con el encoder de producción, verifica
entradas correctas e incorrectas y contrasta el patrón extraído del SQL de
revisión. No imprime hashes, salts ni contraseñas. Comprueba prefijo público
$2b$12$, longitud 60 bytes, sal diferente en cada cálculo y preservación de
espacios y representación Unicode. La columna propuesta sigue siendo
VARCHAR2(60 BYTE), LENGTHB=60 y versión 2b con costes almacenados 12, 13 o 14.
El encoder genera coste 12; admitir 13/14 no cambia automáticamente ese coste.

Los límites se prueban con 72 ASCII, 36 caracteres é y 18 emojis de cuatro
bytes, y con sus excesos de 73 o más bytes. Las pruebas del caso de uso y
HTTP comprueban cero consultas/verificaciones para entradas inválidas. Las
pruebas HTTP usan un controlador exclusivo de test: no abren login real.

La validación Oracle es exclusivamente textual/estructural: no hay motor SQL
ni certificación de gramática, ejecución de CHECK, permisos efectivos o datos
reales. Cada review.sql mantiene EXIT FAILURE ROLLBACK antes del cuerpo;
no se incorpora al instalador ni a sql.init. Una selección manual en un editor
podría eludir esa barrera: siguen siendo archivos para revisión, no migraciones.

Ejecución actual con Java 21.0.13, 25/11/2026, 11:18:52 a 11:19:54 de Lima:
`mvnw.cmd -o -B -P!oracle-readonly-it verify`, BUILD SUCCESS. Los XML nuevos
de Surefire confirman 177 pruebas, cero fallos, errores y omisiones:

| Módulo | Pruebas |
| --- | ---: |
| contracts | 4 |
| domain | 10 |
| application | 43 |
| oracle-adapter | 29 |
| backend | 88 |
| ml | 3 |
| Total | 177 |

El reactor backend con sus dependencias suma 174; las otras tres pruebas son
las existentes de ML ejecutadas por la compilación raíz. DL y web compilan
sin pruebas definidas: no se cuentan como pruebas aprobadas. Se añaden cuatro
métodos de prueba (tres de BCrypt y uno HTTP) y se amplían casos existentes.
La compatibilidad de bytecode Java 17 de los DTO también pasa.

La evidencia del encoder cargado fue spring-security-crypto=7.1.2, version=2b,
cost=12, hashBytes=60, reviewCheckMatches=true, UTF8Boundary=72. El XML
histórico de Failsafe conserva exactamente su contenido; no se ejecutó JDBC.
Pasaron 873 controles API, 65 de revisión de autenticación/SQL, 1151 de
metadatos versionados, 106 de acceso a cursos, 11 de plantillas privadas y
24 estructurales. No son consultas Oracle ni pruebas JUnit adicionales.
git diff --check pasó y la revisión heurística de los 240 archivos candidatos
no encontró secretos ni archivos privados publicables, con staging vacío.
No constituye una certificación de todo el historial o de artefactos ignorados.

## Inventario de cambios locales

21 archivos modificados y dos nuevos. No se cambian SecurityConfiguration,
OracleConfiguration, OracleReadOnlyIT, tablas/vistas reales ni módulos I4/I5.
El cambio en contracts es únicamente documentación Java del DTO.

~~~text
api/README.md
api/openapi.json
api/proposals/auth-v1.openapi.json
api/proposals/academic-records-v1.openapi.json
api/proposals/schemas/AcademicLoginRequestV1.schema.json
api/schemas/LoginRequest.schema.json
application/src/main/java/pe/monitorcampus/application/auth/PasswordInput.java
backend/src/main/java/pe/monitorcampus/backend/security/AcademicLoginHttpHandler.java
backend/src/main/java/pe/monitorcampus/backend/security/BCryptAcademicPasswordVerifier.java
backend/src/test/java/pe/monitorcampus/backend/AcademicAuthProposalTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AcademicLoginFlowTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AcademicLoginHttpBoundaryTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AuthTestSupport.java
backend/src/test/java/pe/monitorcampus/backend/security/BCryptSqlCompatibilityTest.java (nuevo)
contracts/src/main/java/pe/monitorcampus/contracts/LoginRequest.java
database/oracle/proposals/academic-auth-v1/010_credentials.review.sql
database/oracle/proposals/academic-auth-v1/020_verify.review.sql
database/oracle/proposals/academic-auth-v1/README.md
docs/AUTENTICACION_ACADEMICA_JWT_REVISION.md
docs/PREPARACION_NOTAS_ASISTENCIA.md
docs/REVISION_CONTRATOS_ACADEMICOS_I1.md
docs/REVISION_SEIS_BLOQUEOS_I1.md (nuevo)
scripts/verify-academic-auth-review.ps1
~~~

## Qué debe revisar Jesús antes de aprobar

Revisar 020_verify.review.sql como propuesta: tipos/semántica de caracteres,
PK y unicidad validadas, collation, rango de IDs y conteos de USERNAME fuera del
límite del login. No listar identificadores ni hashes. Confirmar por separado
NOTAS.ESTADO y las reglas publicadas antes de definir nuevas vistas. Los SQL
no contienen scripts de notas, asistencia o datos sintéticos. CAMPUS_APP no
recibe permisos nuevos; CAMPUS_AUTH y MONITOR_AUTH_OWNER no se crean ahora.

Mensaje sugerido: «El backend rechaza contraseñas de más de 72 bytes UTF-8
sin transformarlas; los contratos ya reflejan ese límite. El encoder real es
2b con coste 12 y genera el formato de 60 bytes esperado por el CHECK propuesto.
Los otros cuatro bloqueos siguen pendientes de verificar metadatos y acordar
semántica/fuente única. No se ejecutó SQL ni se habilitó autenticación».

Las carpetas y ZIP anteriores ENTREGA_JESUS_ORACLE_I1 son copias históricas;
esta revisión cambia las fuentes, no los reempaqueta ni declara actualizado
el paquete ya compartido. Tras revisar estos cambios habrá que sustituir
contratos, SQL y documentación de ese paquete antes de una nueva entrega.

Referencias primarias:
[API de BCryptPasswordEncoder](https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/crypto/bcrypt/BCryptPasswordEncoder.html),
[longitud de strings en JSON Schema](https://json-schema.org/understanding-json-schema/reference/string),
[metadatos de columnas Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/refrn/ALL_TAB_COLUMNS.html).
