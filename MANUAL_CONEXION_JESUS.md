# Conexión Oracle: Jesús

Actualizado: 2026-11-14. Jesús confirma Oracle 23.26.3.0.0 (26ai Free), PDB `FREEPDB1`, esquema `MONITOR_IA_V2`, **38 tablas, 273 columnas y 30 IDENTITY**; `CAMPUS_APP` aún no existe y `WALLET_ROOT` está vacío. El último estado de datos informado fue cero registros; se comprobará sin insertar ni borrar. **No vuelvas a ejecutar `000_install.sql`**. Este manual prepara acciones futuras del operador: esta entrega no ha accedido a Oracle, reiniciado servicios ni configurado firewall.

## 1. Compartir solo Oracle por Tailscale

Ambas computadoras tienen Tailscale instalado y conectado y pertenecen a **tailnets diferentes**. Jesús: DESKTOP-V4ER0TT, `100.127.27.32`; Jakelin: WS-JCULLAMPE, `100.64.190.16`. **Jakelin ya aceptó el Share**. La lectura del cliente local reconoce al peer Oracle Online y su FQDN completo resolvió a `100.127.27.32`. El login GitHub y el FQDN están recibidos; conserva sus valores reales en la hoja privada `.runtime/oracle-v2/oracle-endpoint.private.json` y en la consola, fuera de Git. TCP **2484 está previsto, cerrado según Jesús y todavía sin listener TCPS operativo**. No se ha probado ningún puerto: reconocimiento/DNS no prueban TCPS ni JDBC.

Jesús informa que retiró la regla general y conserva una regla de Jakelin al TCP/2484 y otra administrativa solo desde su propia identidad. La estructura es adecuada en principio; **aún no está validada contra la política completa**. Usa las pruebas desde la copia local privada `.runtime/oracle-v2/tailscale-tests-jakelin.private.json` o sustituye el marcador de la plantilla con el login confirmado. Deben aprobar manteniendo presente la regla administrativa real. La guía enlazada detalla la revisión de orígenes, grupos y reglas amplias; el acceso de Jesús no debe incluir a Jakelin.

Sigue [Share individual, Access controls y firewall por equipo](docs/TAILSCALE_ORACLE_COMPARTIDO.md). Jesús comparte únicamente su máquina desde su cuenta y revisa **su propia tailnet**: el grant limita la identidad confirmada al destino `100.127.27.32`, `tcp:2484`. Integra las pruebas de la plantilla y revisa reglas amplias en `grants` y `acls`; se acumulan y podrían dar más acceso. No reemplaces su política completa con el fragmento. Comprueba la identidad que acepte la invitación. El receptor no entra como miembro general ni comparte WS-JCULLAMPE de vuelta. No habilites Exit Nodes, Subnet Routes, Funnel, Serve o SSH para esta conexión.

Compartir con una identidad permite sus otros dispositivos; por eso el firewall de Jesús debe limitar **también el origen a `100.64.190.16`**, destino local `100.127.27.32`, TCP/2484 e interfaz/perfil reales de Tailscale. La guía enlazada contiene la simulación `-WhatIf` con estos valores; no se aplica durante esta preparación. El listener se enlazará solo a esa IPv4. Si hay remapeo de IPs al compartir, detente y confirma las direcciones observadas antes de aplicar reglas. No habrá reglas entrantes nuevas en el equipo corporativo de Jakelin.

El FQDN completo de Tailscale debe resolver por la ruta privada y aparecer exactamente en el SAN del certificado. No uses el nombre corto de Windows ni sustituyas el DNS certificado por una IP. Si en el futuro se autoriza una LAN distinta, vuelve a revisar origen, destino, interfaz, perfil y certificado; no mezcles ambos alcances.

No configures reenvío de puertos en el router ni publiques TCP/1521 o TCPS/2484 en Internet. Limita las reglas de firewall al puerto TCPS, a la IP privada de Jakelin y a la interfaz privada. Revisa también reglas existentes: una regla nueva restringida no anula otras más amplias.

Antes de aplicar reglas, el administrador de Jesús debe respaldar y revisar las existentes (`Get-NetFirewallProfile` y las reglas de Oracle). La regla recomendada acepta únicamente la IP privada de Jakelin, la IP privada del listener, su puerto TCPS y la interfaz LAN/VPN elegida. Para LAN usa el perfil Private si ese es su perfil real. En VPN confirma el perfil asignado (puede ser Public); no cambies el perfil de una red corporativa ni uses indiscriminadamente `Profile Any`, `RemoteAddress Any`, toda la subred o interfaces comodín. No se necesita una regla de entrada en Jakelin para iniciar JDBC; respeta las políticas de salida de su equipo.

Ejemplo de **simulación**, para revisión posterior por el administrador en el equipo de Jesús. `-WhatIf` no crea la regla:

```powershell
$ipJesus = Read-Host 'IP privada de Jesus'
$ipJakelin = Read-Host 'IP privada de Jakelin'
$interfazPrivada = Read-Host 'Alias de interfaz LAN o VPN'
$puertoTcps = [int](Read-Host 'Puerto TCPS acordado')
$perfilRed = Read-Host 'Perfil actual confirmado: Private, Public o Domain'
if ($perfilRed -notin @('Private','Public','Domain')) { throw 'Perfil no valido' }
Get-NetIPConfiguration
New-NetFirewallRule -DisplayName 'Campus Oracle TCPS Jakelin' -Direction Inbound -Action Allow -Protocol TCP -LocalAddress $ipJesus -RemoteAddress $ipJakelin -LocalPort $puertoTcps -InterfaceAlias $interfazPrivada -Profile $perfilRed -EdgeTraversalPolicy Block -WhatIf
```

Solo tras revisar la simulación y autorizar el cambio, el administrador podrá aplicar la regla retirando `-WhatIf`. Mantén el bloqueo de entrada predeterminado y el firewall habilitado; una regla limitada no anula otras más amplias. En VPN autoriza únicamente a los dos equipos y ese puerto en la política de la VPN; no habilites rutas de subred, salida a Internet ni acceso a redes corporativas. Tener FortiClient/Tailscale instalado no prueba comunicación. Si hay VM/contenedor, limita también el host y la publicación del puerto a su dirección privada. No habrá apertura de puertos WAN ni redirección de puertos en el router.

## Orden único para la ejecución futura de Jesús/DBA

Este orden organiza las secciones siguientes; no autoriza al agente a ejecutar cambios remotos, reinicios o reglas. CAMPUS_APP permanece inexistente en el estado informado. Solo Jesús/DBA ejecutará las acciones después de su revisión y autorización local:

1. Validar el JSON completo de Access controls, incluidos los grupos y la regla administrativa, con las pruebas privadas desde Jakelin. Confirmar Share aceptado y FQDN real de la máquina; no generar otro Share ni ampliar permisos para resolver errores.
2. Hacer el inventario local de la sección 2 y preparar **antes de cualquier DDL/GRANT** el respaldo recuperable, PFILE nuevo, archivos de red y permisos previos del [procedimiento TCPS](docs/ORACLE_TCPS_LABORATORIO.md#1-condiciones-previas-y-respaldo). Acordar ventana y recuperación. Revisar por separado la regla futura de firewall limitada al origen/destino/puerto acordados; no se modifica en esta preparación.
3. En FREEPDB1, crear CAMPUS_APP solo si no existe, establecer su contraseña con prompt y conservarla bloqueada, con CREATE SESSION y sin roles. Comprobar CREATE VIEW para MONITOR_IA_V2 y concederlo al propietario solo si falta; nunca a CAMPUS_APP.
4. Como MONITOR_IA_V2 en FREEPDB1, ejecutar **045 → 046 → 047 → 050 → 055**, revisando cada resultado. 047 también se invoca dentro de los scripts. Si existe la vista o falla un control, detenerse: no reemplazar, revocar ni reinstalar automáticamente. No ejecutar 000_install.sql.
5. Preparar CA institucional o de laboratorio, clave/CSR de servidor y certificado firmado con **SAN igual al FQDN ya confirmado**, cadena, vigencia y uso de servidor comprobados. Verificar wallet nuevo y ACL antes de la interrupción; nunca entregar sus claves a Jakelin.
6. En la ventana acordada, configurar WALLET_ROOT en el SPFILE con respaldo, wallet en GUID_REAL/tls y archivos de red integrados según el procedimiento. Reiniciar la instancia solo como DBA dentro de esa ventana, comprobar FREEPDB1 abierta y cargar el listener TCPS enlazado solo a `100.127.27.32:2484`. Verificar estado/servicios locales y FREEPDB1 READY; conservar administración local previa. Coordinar cualquier reinicio adicional del listener.
7. Volver a comprobar 38 tablas/273 columnas/30 IDENTITY, vista READ ONLY y permisos efectivos de CAMPUS_APP: solo CREATE SESSION y seis SELECT, sin USUARIOS, roles, PUBLIC del esquema o privilegios ANY/de esquema/columna. Confirmar controles privados de red. Desbloquear únicamente después de esas validaciones; ante fallo mantener la cuenta bloqueada.
8. Compartir solo certificado público de CA con huella contrastada y datos privados de conexión; contraseña por canal separado. Jakelin configura Java 21, truststore externo y variables privadas. **Solo con autorización del ensayo** comprobar alcance a 2484 y ejecutar las cuatro pruebas JDBC de solo lectura. Ninguna prueba Oracle se ejecuta en esta preparación.

## 2. Inventario local de lectura

Usa una sesión administrativa **local**, en SQL*Plus (`sqlplus / as sysdba` si tu instalación autoriza autenticación del sistema operativo). SYS/SYSTEM sirven para administración, nunca para el backend. No escribas contraseñas en comandos ni uses `spool` durante su configuración.

```sql
SHOW CON_NAME
SELECT BANNER_FULL FROM V$VERSION;
SELECT NAME, OPEN_MODE FROM V$PDBS;
ALTER SESSION SET CONTAINER = FREEPDB1;
SELECT SYS_CONTEXT('USERENV','CON_NAME') FROM DUAL;
SELECT COUNT(*) FROM DBA_TABLES WHERE OWNER = 'MONITOR_IA_V2';
SELECT COUNT(*) FROM DBA_TAB_COLUMNS c JOIN DBA_TABLES t
  ON t.OWNER = c.OWNER AND t.TABLE_NAME = c.TABLE_NAME WHERE t.OWNER = 'MONITOR_IA_V2';
SELECT COUNT(*) FROM DBA_TAB_IDENTITY_COLS WHERE OWNER = 'MONITOR_IA_V2';
SELECT USERNAME, ACCOUNT_STATUS, AUTHENTICATION_TYPE
FROM DBA_USERS WHERE USERNAME = 'CAMPUS_APP';
```

Esperado: `FREEPDB1`, `READ WRITE`, 38/273/30 y ninguna fila para CAMPUS_APP en el estado confirmado. El recuento de columnas excluye las vistas: la nueva vista tiene tres columnas propias de metadatos, sin añadir columnas a las tablas. Si la cuenta aparece, inspecciónala; no la reemplaces ni cambies su contraseña automáticamente.

## 3. Crear la cuenta de aplicación

Solo si no existe, en esa sesión SQL*Plus administrativa dentro de `FREEPDB1`:

```sql
SET ECHO OFF
SET VERIFY OFF
CREATE USER CAMPUS_APP NO AUTHENTICATION ACCOUNT LOCK;
PASSWORD CAMPUS_APP
ALTER USER CAMPUS_APP ACCOUNT LOCK;
GRANT CREATE SESSION TO CAMPUS_APP;
SELECT USERNAME, ACCOUNT_STATUS, AUTHENTICATION_TYPE
FROM DBA_USERS WHERE USERNAME = 'CAMPUS_APP';
```

`PASSWORD CAMPUS_APP` pide y confirma un secreto sin mostrarlo; establece autenticación por contraseña. Comprueba `PASSWORD` y `LOCKED`: **mantén la cuenta bloqueada mientras preparas permisos y TCPS**. No tendrá cuota, tablas propias, DDL, roles ni permisos ANY. Elige un secreto único; no lo envíes en el paquete de scripts. [Referencia de PASSWORD](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqpug/PASSWORD.html) y [CREATE USER](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CREATE-USER.html).

En la sesión administrativa de FREEPDB1 comprueba si el propietario ya tiene CREATE VIEW (`DBA_SYS_PRIVS`). Si falta, concédelo solo al propietario con `GRANT CREATE VIEW TO MONITOR_IA_V2;`, sin ADMIN OPTION. No lo concedas a CAMPUS_APP ni uses CREATE ANY VIEW.

Abre otra sesión como `MONITOR_IA_V2` en `FREEPDB1`, con contraseña solicitada por el cliente. Copia los scripts actualizados conservando su carpeta y ejecuta con F5 / Run Script, en este orden y revisando cada resultado:

```sql
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\045_assert_course_runtime.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\046_course_actor_view.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\047_assert_course_actor_view.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\050_course_read_grants.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\055_verify_course_read_access.sql"
```

Estos scripts son **opcionales y posteriores a la instalación**. `045` exige la cuenta existente, el propietario/PDB correctos, las 38 tablas/273 columnas/30 IDENTITY y ausencia de concesiones incompatibles a CAMPUS_APP/PUBLIC. `046` crea una única vista nueva, sin OR REPLACE ni FORCE:

```sql
CREATE VIEW MONITOR_IA_V2.V_USUARIOS_CURSOS (ID, ROL, ESTADO) AS
SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.USUARIOS WITH READ ONLY;
```

No ejecutes esa sentencia aislada: usa el archivo con sus controles. `047_assert_course_actor_view.sql` verifica automáticamente la vista válida, READ ONLY, exactamente las tres columnas, su dependencia de USUARIOS y la proyección directa de ID/ROL/ESTADO en su definición (sin expresiones sensibles ocultas bajo alias). `050` concede SELECT sobre **CURSOS, ESTUDIANTES, PROFESORES, MATRICULAS, ASIGNACIONES_PROFESOR y V_USUARIOS_CURSOS**; `055` comprueba los seis permisos del propietario. No se concede SELECT sobre USUARIOS, sus contraseñas/tokens u otros campos, ni escritura o acceso a notas/biometría/IA.

La vista limita columnas; no autentica ni filtra filas por actor. El JDBC conserva el filtro de usuario activo, rol, matrícula y asignación. No expongas la cuenta SQL a navegador o Android. [CREATE VIEW y WITH READ ONLY](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CREATE-VIEW.html).

Si falta CAMPUS_APP, los scripts se detienen antes del DDL. Si el nombre de la vista ya existe, `046` se detiene sin reemplazarlo: inspecciona su definición con el DBA y ejecuta `047` antes de decidir si puedes continuar con `050`. Ante un fallo parcial de GRANT, conserva el error y la cuenta bloqueada; `055` mostrará si faltan permisos. Tras corregir la causa, `050` puede repetirse únicamente si sus controles pasan. Oracle confirma DDL/GRANT implícitamente: ROLLBACK no los deshace. No se incluye DROP, REVOKE automático ni reinstalación de tablas. Si aparece un antiguo SELECT sobre USUARIOS, el DBA debe revisar su origen y autorizar una retirada específica antes de reanudar.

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
SELECT VIEW_NAME, READ_ONLY FROM DBA_VIEWS
WHERE OWNER = 'MONITOR_IA_V2' AND VIEW_NAME = 'V_USUARIOS_CURSOS';
SELECT COLUMN_ID, COLUMN_NAME FROM DBA_TAB_COLUMNS
WHERE OWNER = 'MONITOR_IA_V2' AND TABLE_NAME = 'V_USUARIOS_CURSOS' ORDER BY COLUMN_ID;
```

Esperado: solo CREATE SESSION sin ADMIN OPTION; cero roles, permisos de columna/esquema y concesiones PUBLIC del esquema; seis SELECT sin GRANT OPTION sobre los cinco objetos de tabla y la vista indicados; vista READ_ONLY=Y y columnas ID/ROL/ESTADO en ese orden. La consulta DBA_TAB_PRIVS debe mostrar **cero concesiones sobre USUARIOS** para CAMPUS_APP. La revisión del propietario no ve todos los privilegios efectivos: el DBA debe comprobar también roles no predeterminados, privilegios ANY/de esquema y acceso por PUBLIC antes de desbloquear. [Diccionario de permisos](https://docs.oracle.com/en/database/oracle/oracle-database/26/refrn/DBA_TAB_PRIVS.html).

## 4. Certificado y wallet del servidor

Sigue primero [el procedimiento completo de TCPS](docs/ORACLE_TCPS_LABORATORIO.md): incluye respaldo recuperable, PFILE/configuración privada, dos alternativas de CA y recuperación. La variante institucional se resume debajo; si no existe CA institucional, usa los pasos explícitos de CA privada de laboratorio del procedimiento. No uses un certificado autofirmado de servidor como sustituto de la CA ni copies la clave de la CA al listener.

Usa un certificado de servidor firmado por una CA confiable, pública o institucional. Una CA privada también sirve si Jakelin verifica su huella por un segundo canal e importa su certificado público. El certificado debe estar vigente, incluir el DNS privado acordado en SAN y servir para autenticación de servidor. No basta con cifrar: se verificará cadena e identidad. No compartas la clave privada del servidor ni el wallet con Jakelin.

En el Oracle Home real, usa `orapki`. Para un wallet **nuevo**, fuera del repositorio, este ejemplo solicita las contraseñas interactivamente al omitir `-pwd`; comprueba el comportamiento de tu herramienta antes de continuar:

```powershell
$oracleHomeCampus = Read-Host 'Oracle Home real'
$walletServidor = Read-Host 'Directorio nuevo del wallet fuera de Git'
$dnsOracle = Read-Host 'DNS privado incluido en el certificado'
& "$oracleHomeCampus\bin\orapki.exe" wallet create -wallet $walletServidor -auto_login
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -dn "CN=$dnsOracle" -asym_alg RSA -keysize 2048 -addext_san "DNS:$dnsOracle"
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

Jesús ha confirmado **WALLET_ROOT vacío**. El DBA debe preparar primero el respaldo y la ventana del [procedimiento TCPS](docs/ORACLE_TCPS_LABORATORIO.md), que incluye los comandos de reinicio, validaciones y recuperación. Los ejemplos de esta sección no se ejecutan hasta cumplir esos pasos. Mantén CAMPUS_APP bloqueada hasta validar TCPS y auditar sus permisos; el desbloqueo final se hace en FREEPDB1 según ese procedimiento.

Primero registra `lsnrctl status LISTENER` y `lsnrctl services LISTENER`, y respalda los archivos de red fuera de Git. Localiza el Oracle Home/TNS_ADMIN y el usuario del servicio reales. Integra la configuración en los archivos existentes; no los sobrescribas ni cambies otras bases.

Para el servidor Oracle 26ai se recomienda `WALLET_ROOT`. En la sesión administrativa del CDB comprueba `SHOW PARAMETER WALLET_ROOT`. Si está vacío, el DBA debe elegir un directorio nuevo fuera de Git y ejecutar, en una ventana de mantenimiento:

```sql
ALTER SYSTEM SET WALLET_ROOT = 'C:\OraclePrivate\wallet-root' SCOPE=SPFILE;
```

Ese cambio necesita reinicio de la instancia: coordínalo y no lo hagas durante trabajo de otros. Si ya tiene valor, úsalo sin alterarlo. Después, en el CDB consulta `SELECT NAME, GUID FROM V$PDBS WHERE NAME = 'FREEPDB1';` y copia `ewallet.p12` y `cwallet.sso` a `WALLET_ROOT\GUID_REAL\tls\`, conservando ACL adecuadas. No toques wallets TDE existentes. El listener debe apuntar al mismo wallet TLS.

Integra en `listener.ora` (confirma la IP de Jesús y sustituye ruta/GUID; conserva otras entradas necesarias):

```text
LISTENER =
  (DESCRIPTION_LIST =
    (DESCRIPTION =
      (ADDRESS = (PROTOCOL = TCPS)(HOST = 100.127.27.32)(PORT = 2484))
    )
  )
WALLET_LOCATION = (SOURCE = (METHOD = FILE)
  (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\wallet-root\GUID_REAL\tls)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

Integra `TLS_CLIENT_AUTHENTICATION = FALSE` en el `sqlnet.ora` del servidor. Es TLS con certificado de servidor y contraseña de aplicación; no requiere certificado privado de Jakelin. Conserva los mecanismos locales de administración. Aplica `lsnrctl reload LISTENER`; si el nuevo transporte requiere reiniciar el listener, coordina la interrupción. Comprueba en `lsnrctl status/services` el endpoint TCPS y `FREEPDB1` registrado y READY. Si no se registra, el DBA revisa `LOCAL_LISTENER` y ejecuta `ALTER SYSTEM REGISTER` en el CDB, usando el puerto real; no cambies estos parámetros a ciegas. Si mantienes TCP para uso local, restringe su bind/firewall al equipo local.

Esta ruta sigue la [configuración TLS oficial de Oracle 26ai](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/configuring-transport-layer-security-encryption.html). Las rutas y la aplicación efectiva en tu instalación siguen pendientes de verificar.

## 6. Verificar desde las dos computadoras

**Solo después de configurar listener y controles, y acordar el ensayo:** en Jesús confirma endpoint y servicio con `lsnrctl`. En ambas computadoras, `Resolve-DnsName FQDN_TAILSCALE_REAL` debe resolver la IP privada prevista; si se remapea al compartir, confirma ese mapa. En Jakelin, `Test-NetConnection FQDN_TAILSCALE_REAL -Port 2484` confirma solamente alcance de red; no demuestra TLS ni autenticación Oracle. Ping puede estar bloqueado y no es un requisito. No ejecutes estas comprobaciones remotas durante la preparación actual.

Entrega a Jakelin por canal privado: DNS, IP privada, puerto TCPS, servicio `FREEPDB1`, usuario `CAMPUS_APP`, secreto por un canal separado y certificados **públicos** de CA con huella SHA-256 comprobada por otro canal. No envíes `ewallet.p12`, `cwallet.sso`, claves de servidor ni credenciales de administración.

Jakelin seguirá [su manual](MANUAL_CONEXION_JAKELIN.md) y ejecutará la prueba JDBC preparada. En una sesión TCPS como CAMPUS_APP se pueden verificar también:

```sql
SELECT SYS_CONTEXT('USERENV','CON_NAME'), SYS_CONTEXT('USERENV','SESSION_USER'),
       SYS_CONTEXT('USERENV','NETWORK_PROTOCOL'), SYS_CONTEXT('USERENV','TLS_VERSION') FROM DUAL;
SELECT ID, CODIGO, NOMBRE, ACTIVO FROM MONITOR_IA_V2.CURSOS FETCH FIRST 1 ROWS ONLY;
SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.V_USUARIOS_CURSOS WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.USUARIOS WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.NOTAS WHERE 1 = 0;
SELECT 1 FROM SYS.USER$ WHERE 1 = 0;
```

Esperado: FREEPDB1/CAMPUS_APP/tcps/TLS 1.2 o 1.3; cursos sin filas si sigue vacía; vista consultable con exactamente ID/ROL/ESTADO; las tres consultas finales fallan con ORA-00942 u ORA-01031. Ejecuta las negativas por separado para conservar sus resultados. El DBA ya debe haber confirmado la existencia de las tablas: ORA-00942 también puede significar objeto inexistente. No pruebes permisos con INSERT/UPDATE/DELETE ni cargues usuarios ficticios.

La comprobación JDBC incluye las **33 tablas fuera de las cinco autorizadas, incluida USUARIOS**, y SYS.USER$. Comprueba además la forma de la vista y que PASSWORD_HASH no es una columna accesible en ella (ORA-00904). No intenta DML para probar READ ONLY. Antes de declarar TLS validado, ensaya además que un truststore ajeno y un nombre que no coincida con el certificado rechazan la conexión, sin desactivar la verificación.
