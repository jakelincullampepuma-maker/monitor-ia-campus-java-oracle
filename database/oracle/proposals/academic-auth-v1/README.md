# SQL de credenciales académicas para revisión

Los archivos review.sql son diseños bloqueados, no migraciones instalables.
Todos contienen EXIT FAILURE ROLLBACK antes del cuerpo. Esta barrera sirve
en SQL*Plus/SQLcl, no impide ejecutar una selección manual en un editor.
No se han ejecutado y no deben incluirse en 000_install.sql ni sql.init.

| Archivo | Revisión esperada |
| --- | --- |
| 010_credentials.review.sql | Preflight, propietario schema-only, cuenta bloqueada, tabla, FK y tres vistas/permisos mínimos |
| 020_verify.review.sql | Consultas de metadatos y conteos; no imprime hashes ni filas académicas |
| 030_runtime_queries.review.sql | Dos consultas con binds para futuros adaptadores, no comandos JDBC ejecutados |
| 090_rollback.review.sql | Reversión lógica explícita, no transaccional, solo antes de aprovisionar y tras aprobación |

La creación de una tabla en MONITOR_AUTH_OWNER deja las 38 tablas de
MONITOR_IA_V2 intactas. Se propone una vista privada adicional en el esquema
académico para la cuenta de autenticación; no es una séptima concesión a
CAMPUS_APP. No se crean vistas de notas/asistencia en este paquete.

El ejecutor futuro será un DBA autorizado en FREEPDB1. Sus privilegios de
despliegue no se conceden a las dos cuentas nuevas. MONITOR_AUTH_OWNER no
inicia sesión; la cuota y tablespace USERS/10M son propuestas a revisar.
CAMPUS_AUTH solo tendrá CREATE SESSION y tres SELECT directos sin delegación.
Su secreto técnico se establecerá y custodiará por separado, sin SQL versionado.

El vínculo es PK USUARIO_ID y FK directa a USUARIOS.ID. Se aprovecha el
USERNAME único del esquema versionado, sin presumir que esos metadatos sean
los de Oracle real. El preflight exige ID NUMBER(10,0) NOT NULL con PK simple,
rango Java/JWT positivo hasta 2147483647 y USERNAME VARCHAR2(50 CHAR) NOT NULL
con unicidad simple validada; cualquier diferencia requiere revisar la propuesta
con el DBA, no convertir o modificar la tabla real. 020 permite revisar
metadatos, collation y conteos agregados de nombres fuera del límite del login,
sin listar identificadores ni hashes. La compatibilidad sigue PENDIENTE DBA.

El encoder offline ya usa BCrypt 2b y coste 12. Las pruebas reales en memoria
verifican 60 bytes y el patrón del CHECK, que admite costes 12–14 y no cambió.
La compatibilidad del patrón en Java no demuestra ejecución del CHECK en Oracle.
No hay hashes de ejemplo ni datos semilla.
La lectura de estado no devuelve hash; el SELECT de login no debe registrarse
con parámetros, resultados o diagnóstico del mapper.

El DBA comprobará también roles no predeterminados, privilegios de esquema,
concesiones mediante PUBLIC y accesos indirectos. Los conteos esperados no
justifican un REVOKE automático de permisos existentes. La cuenta de lectura
de cursos debe conservar su allowlist exacta.

La reversión requiere primero detener autenticación y rechazar los JWT,
revisar dependencias nuevas y obtener autorización de pérdida/recuperación
de credenciales. El borrador se niega a continuar si hay filas. No usa CASCADE
ni PURGE; nunca promete que ROLLBACK revierta DDL. Si ya existe información,
preparar primero un plan de copia cifrada y restauración fuera del repositorio.

La validación automática es textual/estructural, sin motor SQL. La gramática
Oracle, privilegios efectivos, collation, validación de FK, capacidad y
rendimiento necesitan revisión DBA y una validación futura autorizada.
Fuentes: [schema-only de Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/schema-only-accounts.html)
y [GRANT de Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/GRANT.html).

La matriz de decisiones y los contratos están en
[revisión I1](../../../../docs/REVISION_CONTRATOS_ACADEMICOS_I1.md).
La [revisión de seis bloqueos](../../../../docs/REVISION_SEIS_BLOQUEOS_I1.md)
explica el límite UTF-8, las evidencias y las decisiones pendientes. En particular,
PASSWORD_HASH NOT NULL en USUARIOS bloquea futuras altas hasta aprobar una
transición de fuente única; no se incluyen contraseñas ficticias ni ALTER de
esa columna. No hay scripts de notas, asistencia o datos sintéticos en este paquete.
