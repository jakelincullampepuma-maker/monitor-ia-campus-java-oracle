# Conexión Oracle: Jesús

Actualizado: 2026-11-13. El equipo confirma Oracle 23.26.3.0.0 (26ai Free), PDB `FREEPDB1`, esquema `MONITOR_IA_V2`, 38 tablas, 273 columnas, 30 IDENTITY y cero registros. Esa instalación la realizó Jesús; esta tarea no se ha conectado a su base. **No vuelvas a ejecutar `000_install.sql`**. Este manual prepara la conexión; los comandos los ejecuta Jesús en su equipo, después de sustituir las rutas y direcciones por las reales.

## 1. Acordar una ruta privada

Las dos computadoras necesitan una LAN de confianza o una VPN privada autorizada. Acuerden IP privada de Jesús, IP privada de Jakelin, nombre DNS del servidor y puerto TCPS. `2484` es el puerto de los ejemplos, no un puerto ya comprobado. El nombre DNS debe resolver a la IP privada y aparecer en el SAN del certificado. No usen una IP como nombre TLS si el certificado no la incluye.

No configures reenvío de puertos en el router ni publiques TCP/1521 o TCPS/2484 en Internet. Limita las reglas de firewall al puerto TCPS, a la IP privada de Jakelin y a la interfaz privada. Revisa también reglas existentes: una regla nueva restringida no anula otras más amplias.

En PowerShell de administrador de Windows, con valores reales:

```powershell
$ipJesus = Read-Host 'IP privada de Jesus'
$ipJakelin = Read-Host 'IP privada de Jakelin'
$interfazPrivada = Read-Host 'Alias de interfaz LAN o VPN'
$puertoTcps = [int](Read-Host 'Puerto TCPS acordado')
Get-NetIPConfiguration
New-NetFirewallRule -DisplayName 'Campus Oracle TCPS Jakelin' -Direction Inbound -Action Allow -Protocol TCP -LocalAddress $ipJesus -RemoteAddress $ipJakelin -LocalPort $puertoTcps -InterfaceAlias $interfazPrivada -Profile Any
```

`Profile Any` permite que una VPN identificada como pública funcione; la restricción efectiva es dirección local/remota e interfaz. Si Oracle corre en una VM o contenedor, aplica restricciones equivalentes en ese sistema y en el host; el equipo y sus rutas todavía deben confirmarse.

## 2. Inventario local de lectura

Usa una sesión administrativa **local**, en SQL*Plus (`sqlplus / as sysdba` si tu instalación autoriza autenticación del sistema operativo). SYS/SYSTEM sirven para administración, nunca para el backend. No escribas contraseñas en comandos ni uses `spool` durante su configuración.

```sql
SHOW CON_NAME
SELECT BANNER_FULL FROM V$VERSION;
SELECT NAME, OPEN_MODE FROM V$PDBS;
ALTER SESSION SET CONTAINER = FREEPDB1;
SELECT SYS_CONTEXT('USERENV','CON_NAME') FROM DUAL;
SELECT COUNT(*) FROM DBA_TABLES WHERE OWNER = 'MONITOR_IA_V2';
SELECT COUNT(*) FROM DBA_TAB_COLUMNS WHERE OWNER = 'MONITOR_IA_V2';
SELECT COUNT(*) FROM DBA_TAB_IDENTITY_COLS WHERE OWNER = 'MONITOR_IA_V2';
SELECT USERNAME, ACCOUNT_STATUS, AUTHENTICATION_TYPE
FROM DBA_USERS WHERE USERNAME = 'CAMPUS_APP';
```

Esperado: `FREEPDB1`, `READ WRITE`, 38/273/30. Si `CAMPUS_APP` ya existe, inspecciona sus permisos; no la reemplaces ni cambies su contraseña automáticamente.

## 3. Crear la cuenta de aplicación

Solo si no existe, en esa sesión SQL*Plus administrativa dentro de `FREEPDB1`:

```sql
SET ECHO OFF
SET VERIFY OFF
CREATE USER CAMPUS_APP NO AUTHENTICATION ACCOUNT LOCK;
PASSWORD CAMPUS_APP
GRANT CREATE SESSION TO CAMPUS_APP;
ALTER USER CAMPUS_APP ACCOUNT UNLOCK;
SELECT USERNAME, ACCOUNT_STATUS, AUTHENTICATION_TYPE
FROM DBA_USERS WHERE USERNAME = 'CAMPUS_APP';
```

`PASSWORD CAMPUS_APP` pide y confirma un secreto sin mostrarlo; establece autenticación por contraseña. Comprueba `PASSWORD` y `OPEN` antes de continuar. La cuenta queda sin cuota, tablas propias, DDL, roles ni permisos `ANY`. Elige un secreto único y entrégalo por un canal privado. [Referencia de PASSWORD](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqpug/PASSWORD.html) y [CREATE USER](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CREATE-USER.html).

Abre otra sesión como `MONITOR_IA_V2` en `FREEPDB1`, con contraseña solicitada por el cliente, y ejecuta el script **existente** de permisos, desde su ruta real:

```sql
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\050_course_read_grants.sql"
```

Este script no está incluido en el instalador. Concede únicamente `SELECT` sobre `USUARIOS`, `CURSOS`, `ESTUDIANTES`, `PROFESORES`, `MATRICULAS` y `ASIGNACIONES_PROFESOR`. No concede escritura ni acceso a notas, asistencias, rostros, EmoScan o modelos. **SELECT sobre USUARIOS permite leer también sus campos de seguridad**: se conserva el contrato JDBC existente para esta preparación privada; antes de producción hay que diseñar vistas restringidas y probar la autorización. No habilites acceso de navegador o Android a Oracle.

En la sesión administrativa de `FREEPDB1`, revisa:

```sql
SELECT PRIVILEGE, ADMIN_OPTION FROM DBA_SYS_PRIVS WHERE GRANTEE = 'CAMPUS_APP';
SELECT GRANTED_ROLE FROM DBA_ROLE_PRIVS WHERE GRANTEE = 'CAMPUS_APP';
SELECT OWNER, TABLE_NAME, PRIVILEGE, GRANTABLE FROM DBA_TAB_PRIVS
WHERE GRANTEE = 'CAMPUS_APP' ORDER BY OWNER, TABLE_NAME, PRIVILEGE;
SELECT OWNER, TABLE_NAME, PRIVILEGE FROM DBA_COL_PRIVS WHERE GRANTEE = 'CAMPUS_APP';
SELECT OWNER, TABLE_NAME, PRIVILEGE FROM DBA_TAB_PRIVS
WHERE GRANTEE = 'PUBLIC' AND OWNER = 'MONITOR_IA_V2';
SELECT GRANTEE, PRIVILEGE, SCHEMA FROM DBA_SCHEMA_PRIVS
WHERE GRANTEE IN ('CAMPUS_APP', 'PUBLIC');
```

Esperado: solo `CREATE SESSION` sin ADMIN OPTION, cero roles, exactamente seis SELECT sin GRANT OPTION, cero permisos de columna, cero concesiones PUBLIC del esquema y cero privilegios de esquema. Si aparecen permisos adicionales, detente y revisa su origen; no ejecutes REVOKE indiscriminadamente. Las concesiones estándar de Oracle a PUBLIC para metadatos/DUAL no equivalen a acceso a tablas académicas. [Diccionario de permisos](https://docs.oracle.com/en/database/oracle/oracle-database/26/refrn/DBA_TAB_PRIVS.html).

## 4. Certificado y wallet del servidor

Usa un certificado de servidor firmado por una CA confiable, pública o institucional. Una CA privada también sirve si Jakelin verifica su huella por un segundo canal e importa su certificado público. El certificado debe estar vigente, incluir el DNS privado acordado en SAN y servir para autenticación de servidor. No basta con cifrar: se verificará cadena e identidad. No compartas la clave privada del servidor ni el wallet con Jakelin.

En el Oracle Home real, usa `orapki`. Para un wallet **nuevo**, fuera del repositorio, este ejemplo solicita las contraseñas interactivamente al omitir `-pwd`; comprueba el comportamiento de tu herramienta antes de continuar:

```powershell
$oracleHomeCampus = Read-Host 'Oracle Home real'
$walletServidor = Read-Host 'Directorio nuevo del wallet fuera de Git'
$dnsOracle = Read-Host 'DNS privado incluido en el certificado'
& "$oracleHomeCampus\bin\orapki.exe" wallet create -wallet $walletServidor -auto_login
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -dn "CN=$dnsOracle" -keysize 2048 -addext_san "DNS:$dnsOracle"
& "$oracleHomeCampus\bin\orapki.exe" wallet export -wallet $walletServidor -dn "CN=$dnsOracle" -request "$walletServidor\servidor.csr"
```

Entrega solo el CSR al responsable de la CA. Solicita que conserve el SAN y la finalidad de servidor. Cuando recibas el certificado firmado y su cadena pública, sustituye las rutas e importa raíz, cada intermedia y finalmente el certificado de servidor:

```powershell
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -trusted_cert -cert 'C:\ruta-privada\ca-raiz.crt'
# Repetir -trusted_cert para cada CA intermedia, si existe.
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -user_cert -cert 'C:\ruta-privada\servidor-firmado.crt'
& "$oracleHomeCampus\bin\orapki.exe" wallet display -wallet $walletServidor
```

Comprueba una entrada User Certificate y la cadena confiable. Protege la carpeta con ACL: administrador y cuentas de servicio de Oracle/listener; no usuarios generales. La CA firma el CSR fuera de este proyecto. Si no hay CA o certificado emitido, ese es un requisito pendiente, no una conexión preparada para usar. [Opciones de orapki y SAN](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/orapki-utility-commands-summary.html).

## 5. Configurar TCPS en Oracle 26ai

Primero registra `lsnrctl status LISTENER` y `lsnrctl services LISTENER`, y respalda los archivos de red fuera de Git. Localiza el Oracle Home/TNS_ADMIN y el usuario del servicio reales. Integra la configuración en los archivos existentes; no los sobrescribas ni cambies otras bases.

Para el servidor Oracle 26ai se recomienda `WALLET_ROOT`. En la sesión administrativa del CDB comprueba `SHOW PARAMETER WALLET_ROOT`. Si está vacío, el DBA debe elegir un directorio nuevo fuera de Git y ejecutar, en una ventana de mantenimiento:

```sql
ALTER SYSTEM SET WALLET_ROOT = 'C:\OraclePrivate\wallet-root' SCOPE=SPFILE;
```

Ese cambio necesita reinicio de la instancia: coordínalo y no lo hagas durante trabajo de otros. Si ya tiene valor, úsalo sin alterarlo. Después, en el CDB consulta `SELECT NAME, GUID FROM V$PDBS WHERE NAME = 'FREEPDB1';` y copia `ewallet.p12` y `cwallet.sso` a `WALLET_ROOT\GUID_REAL\tls\`, conservando ACL adecuadas. No toques wallets TDE existentes. El listener debe apuntar al mismo wallet TLS.

Integra en `listener.ora` (sustituye IP, puerto y GUID; conserva otras entradas necesarias):

```text
LISTENER =
  (DESCRIPTION_LIST =
    (DESCRIPTION =
      (ADDRESS = (PROTOCOL = TCPS)(HOST = IP_PRIVADA_JESUS)(PORT = 2484))
    )
  )
WALLET_LOCATION = (SOURCE = (METHOD = FILE)
  (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\wallet-root\GUID_REAL\tls)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

Integra `TLS_CLIENT_AUTHENTICATION = FALSE` en el `sqlnet.ora` del servidor. Es TLS con certificado de servidor y contraseña de aplicación; no requiere certificado privado de Jakelin. Conserva los mecanismos locales de administración. Aplica `lsnrctl reload LISTENER`; si el nuevo transporte requiere reiniciar el listener, coordina la interrupción. Comprueba en `lsnrctl status/services` el endpoint TCPS y `FREEPDB1` registrado y READY. Si no se registra, el DBA revisa `LOCAL_LISTENER` y ejecuta `ALTER SYSTEM REGISTER` en el CDB, usando el puerto real; no cambies estos parámetros a ciegas. Si mantienes TCP para uso local, restringe su bind/firewall al equipo local.

Esta ruta sigue la [configuración TLS oficial de Oracle 26ai](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/configuring-transport-layer-security-encryption.html). Las rutas y la aplicación efectiva en tu instalación siguen pendientes de verificar.

## 6. Verificar desde las dos computadoras

En Jesús: confirma endpoint y servicio con `lsnrctl`. En ambas computadoras: `Resolve-DnsName NOMBRE_DNS_REAL` debe resolver la IP privada. En Jakelin: `Test-NetConnection NOMBRE_DNS_REAL -Port PUERTO_REAL` confirma solamente alcance de red; no demuestra TLS ni autenticación Oracle. Ping puede estar bloqueado y no es un requisito.

Entrega a Jakelin por canal privado: DNS, IP privada, puerto TCPS, servicio `FREEPDB1`, usuario `CAMPUS_APP`, secreto por un canal separado y certificados **públicos** de CA con huella SHA-256 comprobada por otro canal. No envíes `ewallet.p12`, `cwallet.sso`, claves de servidor ni credenciales de administración.

Jakelin seguirá [su manual](MANUAL_CONEXION_JAKELIN.md) y ejecutará la prueba JDBC preparada. En una sesión TCPS como CAMPUS_APP se pueden verificar también:

```sql
SELECT SYS_CONTEXT('USERENV','CON_NAME'), SYS_CONTEXT('USERENV','SESSION_USER'),
       SYS_CONTEXT('USERENV','NETWORK_PROTOCOL'), SYS_CONTEXT('USERENV','TLS_VERSION') FROM DUAL;
SELECT ID, CODIGO, NOMBRE, ACTIVO FROM MONITOR_IA_V2.CURSOS FETCH FIRST 1 ROWS ONLY;
SELECT 1 FROM MONITOR_IA_V2.NOTAS WHERE 1 = 0;
SELECT 1 FROM SYS.USER$ WHERE 1 = 0;
```

Esperado: FREEPDB1/CAMPUS_APP/tcps/TLS 1.2 o 1.3; cursos sin filas; las dos consultas finales fallan con ORA-00942 u ORA-01031. Ejecuta las negativas por separado para conservar ambos resultados. El DBA ya debe haber confirmado la existencia de las tablas: ORA-00942 también puede significar objeto inexistente. No pruebes permisos con INSERT/UPDATE/DELETE, ni cargues usuarios ficticios.

La comprobación JDBC incluye las 32 tablas académicas fuera de los seis permisos revisados y SYS.USER$. Es una evidencia concreta; el DBA debe revisar también privilegios de esquema, concesiones a PUBLIC, roles y cualquier permiso adicional de otros esquemas. Antes de declarar TLS validado, ensaya además que un truststore ajeno y un nombre que no coincida con el certificado rechazan la conexión, sin desactivar la verificación.
