# Instalación manual de Oracle para Jesús

> Estado del 2026-11-13: el equipo confirma que la instalación y su verificación ya terminaron. Este documento conserva el procedimiento de instalación; no lo repitas. Para la conexión Java actual sigue [MANUAL_CONEXION_JESUS.md](../../MANUAL_CONEXION_JESUS.md), que incluye cuenta, permisos y TCPS. Las instrucciones de conexión de ese manual sustituyen las de la sección 5 de este documento.

Objetivo: crear **38 tablas vacías, 273 columnas y 133 restricciones originales** en `MONITOR_IA_V2`, dentro de `FREEPDB1`, usando Oracle 26ai. Esta entrega prepara la estructura; no importa registros ni ha ejecutado SQL contra tu computadora.

## 1. Inspeccionar el destino sin cambiar nada

En SQL Developer crea una conexión con usuario `MONITOR_IA_V2`, rol `Default` y tipo `Basic`. Usa el host y puerto reales y selecciona **Service name: FREEPDB1**, no SID. Introduce la contraseña en privado; no la escribas en scripts, capturas o Git. La conexión local del operador puede usar el listener local configurado; esto no habilita TCP en el backend Java, que exige TCPS.

Si el esquema no existe, pide al administrador que lo provisione en esa PDB, con tablespace y cuota suficientes, `CREATE SESSION`, `CREATE TABLE` y `CREATE SEQUENCE`. La cuenta propietaria no necesita DBA ni privilegios ANY. No se incluye creación de usuarios con contraseñas ni modificación de usuarios existentes.

Abre `supabase-v2/005_inventory_readonly.sql` y ejecútalo con **F5 / Run Script**. Comprueba:

1. `SESSION_USER` y `CURRENT_SCHEMA`: `MONITOR_IA_V2`; PDB: `FREEPDB1`.
2. Producto Oracle 26ai y juego de caracteres `AL32UTF8`. La numeración interna de 26ai pertenece a la familia 23.x; no busques obligatoriamente un número mayor 26 en `DBMS_DB_VERSION`.
3. Ningún objeto en `USER_OBJECTS`; privilegios y cuota disponibles.

**Todavía no sabemos si tu esquema está vacío.** Si aparecen las 10 tablas del prototipo u otro objeto, detente. Comparte solo el inventario estructural con Jakelin para preparar un plan aprobado de coexistencia o migración. El instalador se negará a continuar. No borres objetos ni cambies el esquema para eludir el control. No ejecutes el prototipo `001_initial.sql`.

## 2. Revisar la ejecución

Lee el [informe de integración](../../docs/ORACLE_26AI_INTEGRACION.md), especialmente las incompatibilidades. Confirma un ensayo autorizado y el respaldo/recuperación con el administrador antes de aplicar DDL. Oracle confirma DDL implícitamente: **ROLLBACK no deshace CREATE TABLE**. Las cláusulas de salida ante error detienen el script; no revierten objetos ya creados.

Copia la carpeta completa `database/oracle/` conservando sus subcarpetas. Los archivos `@@...` se resuelven respecto al script que los incluye. No pegues fragmentos ni ejecutes todos los `.sql` alfabéticamente: hay archivos opcionales e históricos.

Jakelin puede comprobar los archivos desde la raíz, sin Oracle:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File database/oracle/tools/Test-SupabaseMigration.ps1
```

`ExecutionPolicy Bypass` se limita a ese proceso; no cambia la política del sistema.

## 3. Ejecutar la entrada única

En una hoja SQL de la conexión correcta, ejecuta con **F5 / Run Script**, sustituyendo la ruta por tu ubicación real:

```sql
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\000_install.sql"
```

Usa F5, no Ctrl+Enter. El comando `@` conserva el contexto de ruta de los archivos incluidos. Si SQL Developer no encuentra un archivo o informa de una orden incompatible, detente y conserva el error; no retires controles para continuar.

| Etapa | Archivo | Resultado esperado |
|---|---|---|
| Destino | `001_assert_target.sql` | Usuario, esquema y PDB correctos |
| Precondiciones | `002_require_empty.sql` | Esquema vacío, Unicode y privilegios |
| Tablas | `010_tables.sql` | 38 tablas, 273 columnas, 30 IDENTITY |
| Restricciones | `020_keys_checks.sql` | 38 PK, 19 UNIQUE, 11 CHECK de origen |
| Tipos | `021_type_checks.sql` | 108 CHECK de rango/fecha/hora |
| Relaciones | `030_foreign_keys.sql` | 65 FK, incluida la autorreferencia de usuarios |
| Índices | `040_fk_indexes.sql` | 47 índices adicionales; otros accesos usan PK/UNIQUE |
| Verificación | `090_verify.sql` | Metadatos y restricciones habilitadas/validadas |

Las tablas se crean antes de las FK para resolver sus dependencias. No hay DROP, TRUNCATE, importación de filas ni borrado de datos. Los 133 nombres originales se conservan en mayúsculas. Los CHECK adicionales empiezan por `MIA_TYPE_`. Oracle añade restricciones NOT NULL e índices internos: el total del diccionario será mayor que 133.

Conserva la salida de SQL Developer fuera de Git. Si una etapa falla, detente en el primer error. El esquema puede quedar parcialmente creado; una segunda ejecución completa se detendrá porque ya no está vacío. No hay reanudación automática. Jakelin y el administrador deben revisar el inventario y la última etapa completada antes de acordar cómo continuar.

## 4. Verificar la instalación

Deben aparecer `Metadata verified: 38 tables / 273 columns / 133 source constraints / 30 identities.` y el mensaje final del instalador. Si no aparecen, no declares terminada la instalación.

Para repetir solo la revisión, ejecuta con F5:

```sql
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\090_verify.sql"
```

Este archivo lee el diccionario. No comprueba permisos de aplicación, certificados, datos, reglas Java ni conexión desde otra PC. Las pruebas reales de DML/JDBC necesitan un entorno aislado y un plan aprobado.

## 5. Preparar la conexión Java con Jakelin

El backend usará una cuenta distinta, por ejemplo `CAMPUS_APP`, con `CREATE SESSION`, sin DDL y con permisos revisados. El archivo opcional `050_course_read_grants.sql` propone SELECT sobre las seis tablas del puerto interno de cursos; **no lo ejecuta el instalador**. Revisa el acceso a `USUARIOS`, que contiene campos de seguridad; antes de producción conviene aprobar vistas más restringidas.

Entre computadoras faltan el host alcanzable, listener TCPS, puerto real, certificado del servidor y truststore/wallet privado. No asumas que TCPS escucha en 2484 ni que el certificado coincide con una IP. Si solo hay TCP/1521, conserva el backend desactivado y coordina TCPS. Una excepción de laboratorio requeriría aprobación y diseño separado; esta entrega no la incorpora.

Después de revisar esquema, permisos y TLS, Jakelin suministrará estas variables **solo al proceso**, mediante un medio privado:

| Variable | Contenido |
|---|---|
| `ORACLE_JDBC_URL` | `jdbc:oracle:thin:@tcps://HOST_CERTIFICADO:PUERTO/FREEPDB1` |
| `ORACLE_DB_USER` | Cuenta de aplicación; nunca MONITOR_IA_V2, SYS o SYSTEM |
| `ORACLE_DB_PASSWORD` | Secreto privado |

El driver debe confiar en la CA/certificado del servidor. Configura la truststore/wallet fuera de Git y sus opciones JVM mediante un mecanismo privado. No desactives `ssl_server_dn_match` ni añadas parámetros de URL para saltar verificaciones. El pool fija la zona de sesión a `-05:00`.

Con JDK 21 y las variables ya definidas, desde la raíz:

```powershell
.\mvnw.cmd -B install -DskipTests
.\mvnw.cmd -pl backend spring-boot:run -Dspring-boot.run.profiles=oracle
```

Ese arranque **sí intentará una conexión** y debe hacerse solo con el entorno aprobado. Spring no ejecuta los scripts. La API sigue teniendo únicamente `/api/v1/status`; su respuesta de preparación no acredita la integración del puerto de cursos ni de toda la base.

## 6. Importación de datos: etapa posterior

Los CSV describen estructura, no contienen registros, estado de secuencias, funciones, políticas RLS, vistas ni archivos de almacenamiento. No se pueden reconstruir esos elementos ni verificar datos con estos CSV. Conserva los IDs originales; no sustituyas IDs de estudiantes/profesores por IDs de usuarios. Revisa también el IDENTITY inusual de `CHATBOT_PROACTIVE_PREFERENCES.OWNER_ID`, que es además FK a usuarios.

`dependency-order.txt` propone un orden padre-hijo para una carga futura. `USUARIOS.CREADO_POR` exige padres primero y revisión específica si existen ciclos. La importación, equivalencias de cadenas vacías/JSON/fechas y consentimiento biométrico necesitan revisión independiente.

Solo después de una carga aprobada, con escritores detenidos y recuperación prevista, podrá revisarse/ejecutarse `optional_align_identities_after_import.sql`. Usa `START WITH LIMIT VALUE` en las 30 columnas para que los siguientes IDs superen los importados. Este DDL bloquea tablas y confirma implícitamente; no forma parte de la instalación ni se ha ejecutado.
