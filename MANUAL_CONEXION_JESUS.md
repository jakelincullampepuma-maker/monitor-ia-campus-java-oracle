# Conexión Oracle: Jesús

Actualizado: 2026-11-16. Jesús confirma Oracle 23.26.3.0.0 (26ai Free), PDB `FREEPDB1`, esquema `MONITOR_IA_V2`, **38 tablas, 273 columnas y 30 IDENTITY**; `CAMPUS_APP` aún no existe y `WALLET_ROOT` está vacío. El último estado de datos informado fue cero registros; se comprobará sin insertar ni borrar. **No vuelvas a ejecutar `000_install.sql`**. Este manual prepara acciones futuras del operador: esta entrega no ha accedido a Oracle, reiniciado servicios ni configurado firewall.

**Ruta prioritaria de conexión:** el último estado informado muestra TCP/2484 permitido, TCP/1521 y TCP/22 denegados y UDP/2484 denegado. La configuración visible es coherente; no se proponen más cambios en Tailscale ahora. La prueba JDBC todavía está pendiente. WALLET_ROOT vacío no obliga por sí solo a detener la instancia: el [procedimiento TCPS revisado](docs/ORACLE_TCPS_LABORATORIO.md) documenta la ruta inicial con WALLET_LOCATION y su condición de aceptación real.

**Primer paso AHORA, con Oracle encendido:** Jesús localiza Oracle Home, listener.ora y sqlnet.ora realmente usados, confirma cuentas de servicio y ejecuta el inventario de la sección 2. Comandos locales iniciales: `where.exe sqlplus`, `where.exe lsnrctl`, `lsnrctl status LISTENER` y `lsnrctl services LISTENER`. No envía archivos privados ni credenciales. Puede preparar CAMPUS_APP y las vistas mientras se emite el certificado; no necesita esperar una ventana de reinicio para esas tareas.

## 1. Compartir solo Oracle por Tailscale

Ambas computadoras tienen Tailscale instalado y conectado y pertenecen a **tailnets diferentes**. Jesús: DESKTOP-V4ER0TT, `100.127.27.32`; Jakelin: WS-JCULLAMPE, `100.64.190.16`. **Jakelin ya aceptó el Share**. La lectura del cliente local reconoce al peer Oracle Online y su FQDN completo resolvió a `100.127.27.32`. El login GitHub y el FQDN están recibidos; conserva sus valores reales en la hoja privada `.runtime/oracle-v2/oracle-endpoint.private.json` y en la consola, fuera de Git. TCP **2484 está previsto, cerrado según Jesús y todavía sin listener TCPS operativo**. No se ha probado ningún puerto: reconocimiento/DNS no prueban TCPS ni JDBC.

Jesús informa que retiró la regla general y conserva una regla de Jakelin al TCP/2484 y otra administrativa solo desde su propia identidad. La estructura es adecuada en principio; **aún no está validada contra la política completa**. Usa las pruebas con protocolo explícito desde la copia local privada `.runtime/oracle-v2/tailscale-tests-jakelin-protocolos.private.json` o sustituye el marcador de la plantilla con el login confirmado. Deben aprobar manteniendo presente la regla administrativa real. La guía enlazada detalla la revisión de orígenes, grupos y reglas amplias; el acceso de Jesús no debe incluir a Jakelin.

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

1. Conservar el Share y las pruebas visibles TCP/UDP informadas. Confirmar el FQDN que llevará el SAN y la identidad de la máquina; no repetir la configuración de Tailscale ni ampliar permisos.
2. Hacer el inventario local de la sección 2. Copiar los archivos de red que se editarán y registrar permisos previos en almacenamiento privado. El DBA aplica su política de respaldo antes de DDL/GRANT; respaldo físico completo/PFILE y reinicio corresponden a mantenimiento, no son requisitos técnicos del handshake JDBC. No cambiar ARCHIVELOG ni firewall como efecto secundario. Ver [separación de requisitos y respaldo](docs/ORACLE_TCPS_LABORATORIO.md#1-condiciones-previas-y-respaldo).
3. Tras respaldo y revisión, el DBA concede directamente CREATE VIEW a MONITOR_IA_V2, sin ADMIN OPTION: Jesús confirmó que falta. En FREEPDB1 crea CAMPUS_APP solo si no existe, establece su contraseña mediante prompt y la mantiene bloqueada, con CREATE SESSION y sin roles. No concede CREATE VIEW a CAMPUS_APP ni usa CREATE ANY VIEW.
4. Preparar las vistas en paralelo a la emisión del certificado: como MONITOR_IA_V2 en FREEPDB1, con CAMPUS_APP bloqueada, ejecutar **045 → 046 → 047 → 050 → 055**, revisando cada resultado. 047 también se invoca dentro de los scripts. 046 conserva vistas existentes solo si pasan los controles exactos y crea únicamente las faltantes. Si hay colisiones o contratos distintos, detenerse: no reemplazar, revocar ni reinstalar automáticamente. No ejecutar 000_install.sql. Si esta etapa se retrasa, no es requisito de la primera consulta de sesión sobre DUAL; sí de las cuatro pruebas completas.
5. Preparar CA institucional o de laboratorio, clave/CSR de servidor y certificado firmado con **SAN igual al FQDN ya confirmado**, cadena, vigencia y uso de servidor comprobados. La emisión se puede iniciar en paralelo a 3/4. Verificar wallet nuevo y ACL con Oracle encendido; nunca entregar sus claves a Jakelin.
6. Con WALLET_ROOT vacío y sin otros consumidores afectados, integrar WALLET_LOCATION y TLS_CLIENT_AUTHENTICATION=FALSE en sqlnet.ora del servidor y en listener.ora. Agregar TCPS solo en `100.127.27.32:2484` y recargar el listener según el procedimiento. Verificar endpoint y FREEPDB1 READY. No modificar el SPFILE ni reiniciar la instancia en esta ruta inicial; si se necesita reiniciar el listener, coordinar esa breve interrupción. Si la instalación no aplica esa configuración, diagnosticar con el DBA y programar la alternativa WALLET_ROOT por separado.
7. Auditar antes de desbloquear: para la primera sesión basta CREATE SESSION sin roles, delegación, objetos propios ni permisos amplios; cero concesiones de objetos es válido si todavía no se prepararon las vistas. Para las cuatro pruebas completas exigir además 38/273/30, seis vistas READ ONLY y exactamente seis SELECT sobre vistas, sin acceso directo a tablas, PUBLIC del esquema o privilegios ANY/de esquema/columna. Confirmar TCPS y alcance privado y desbloquear solo para el ensayo. Ante fallo mantener la cuenta bloqueada. Si se probó la sesión antes de terminar 4, volver a bloquear CAMPUS_APP antes de DDL/GRANT y auditar antes del siguiente desbloqueo.
8. Compartir solo certificado público de CA con huella contrastada y datos privados de conexión; contraseña por canal separado. Jakelin configura Java 21, truststore externo y variables privadas. Primero ejecuta la prueba mínima de sesión existente; si pasa, las cuatro pruebas JDBC completas siguiendo su manual. La primera sesión necesita CREATE SESSION, pero no SELECT sobre vistas: los seis permisos se requieren para completar las cuatro. Ninguna prueba Oracle se ejecuta en esta preparación.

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

Esperado: `FREEPDB1`, `READ WRITE`, 38/273/30 y ninguna fila para CAMPUS_APP en el estado confirmado. El recuento de columnas excluye las vistas: las seis vistas tienen quince columnas de metadatos en total (3 + 2 + 2 + 4 + 2 + 2), sin añadir columnas a las tablas. Si la cuenta aparece, inspecciónala; no la reemplaces ni cambies su contraseña automáticamente.

## 3. Crear la cuenta de aplicación

Solo si no existe, en esa sesión SQL*Plus administrativa dentro de `FREEPDB1`:

```sql
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
DECLARE
  n NUMBER;
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') <> 'FREEPDB1' THEN
    RAISE_APPLICATION_ERROR(-20047, 'Create the runtime account only in FREEPDB1');
  END IF;
  SELECT COUNT(*) INTO n FROM DBA_USERS WHERE USERNAME = 'CAMPUS_APP';
  IF n <> 0 THEN RAISE_APPLICATION_ERROR(-20048, 'CAMPUS_APP exists; review it without replacing it'); END IF;
END;
/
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

**Confirmado el 2026-11-16: MONITOR_IA_V2 no tiene CREATE VIEW. La concesión está pendiente de revisión y respaldo.** El siguiente bloque es solo para ejecución futura por el DBA local, después de esas precondiciones; no se ha ejecutado:

```sql
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
BEGIN
  IF SYS_CONTEXT('USERENV','CON_NAME') <> 'FREEPDB1' THEN
    RAISE_APPLICATION_ERROR(-20046, 'DBA must be in FREEPDB1 before granting owner privileges');
  END IF;
END;
/
GRANT CREATE VIEW TO MONITOR_IA_V2;
SELECT GRANTEE, PRIVILEGE, ADMIN_OPTION FROM DBA_SYS_PRIVS
WHERE GRANTEE IN ('MONITOR_IA_V2','CAMPUS_APP') AND PRIVILEGE = 'CREATE VIEW';
```

Esperado: CREATE VIEW directo al propietario con ADMIN_OPTION=NO y ninguna fila para CAMPUS_APP. 046 lo exige en USER_SYS_PRIVS. El DBA concede CREATE SESSION a CAMPUS_APP, como arriba; el propietario concede los seis SELECT mediante 050, sin GRANT OPTION. No concedas DBA, RESOURCE, CREATE ANY VIEW, SELECT ANY TABLE, privilegios de esquema, roles, DML o cuotas a CAMPUS_APP. El acceso a las tablas base ya pertenece al propietario; no requiere concesiones de lectura adicionales al runtime.

Abre otra sesión como `MONITOR_IA_V2` en `FREEPDB1`, con contraseña solicitada por el cliente. Copia los scripts actualizados conservando su carpeta y ejecuta con F5 / Run Script, en este orden y revisando cada resultado:

```sql
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\045_assert_course_runtime.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\046_course_actor_view.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\047_assert_course_actor_view.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\050_course_read_grants.sql"
@"C:\ruta\monitor-ia-campus-java-oracle\database\oracle\supabase-v2\055_verify_course_read_access.sql"
```

Estos scripts son **opcionales y posteriores a la instalación**. Conserva `001_assert_target.sql` sin cambios en la misma carpeta. `045` exige la cuenta existente, el propietario/PDB correctos, las 38 tablas/273 columnas/30 IDENTITY, las quince columnas necesarias para las seis proyecciones y ausencia de concesiones incompatibles a CAMPUS_APP/PUBLIC. `046` verifica primero todos los nombres existentes (tipo, validez, columnas, definición y dependencia), conserva las vistas que coincidan exactamente y crea solo las faltantes con seis sentencias literales controladas, sin OR REPLACE ni FORCE:

```sql
CREATE VIEW MONITOR_IA_V2.V_USUARIOS_CURSOS (ID, ROL, ESTADO) AS
SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.USUARIOS WITH READ ONLY;
CREATE VIEW MONITOR_IA_V2.V_ESTUDIANTES_CURSOS (ID, USUARIO_ID) AS
SELECT ID, USUARIO_ID FROM MONITOR_IA_V2.ESTUDIANTES WITH READ ONLY;
CREATE VIEW MONITOR_IA_V2.V_PROFESORES_CURSOS (ID, USUARIO_ID) AS
SELECT ID, USUARIO_ID FROM MONITOR_IA_V2.PROFESORES WITH READ ONLY;
CREATE VIEW MONITOR_IA_V2.V_CURSOS_LECTURA (ID, CODIGO, NOMBRE, ACTIVO) AS
SELECT ID, CODIGO, NOMBRE, ACTIVO FROM MONITOR_IA_V2.CURSOS WITH READ ONLY;
CREATE VIEW MONITOR_IA_V2.V_MATRICULAS_CURSOS (ESTUDIANTE_ID, CURSO_ID) AS
SELECT ESTUDIANTE_ID, CURSO_ID FROM MONITOR_IA_V2.MATRICULAS WITH READ ONLY;
CREATE VIEW MONITOR_IA_V2.V_ASIGNACIONES_CURSOS (PROFESOR_ID, CURSO_ID) AS
SELECT PROFESOR_ID, CURSO_ID FROM MONITOR_IA_V2.ASIGNACIONES_PROFESOR WITH READ ONLY;
```

No ejecutes esas sentencias aisladas: usa 046 con sus controles. `047_assert_course_actor_view.sql` valida las seis vistas: VALID, READ ONLY, lista/orden exactos de columnas, proyección directa sin expresiones sensibles bajo alias y una dependencia de su tabla base respectiva. `050` concede SELECT únicamente sobre **V_USUARIOS_CURSOS, V_ESTUDIANTES_CURSOS, V_PROFESORES_CURSOS, V_CURSOS_LECTURA, V_MATRICULAS_CURSOS y V_ASIGNACIONES_CURSOS**; `055` audita esos seis permisos. No se concede SELECT directo sobre ninguna de las 38 tablas: quedan excluidas USUARIOS, ESTUDIANTES, PROFESORES, CURSOS, MATRICULAS y ASIGNACIONES_PROFESOR; tampoco hay escritura o acceso a notas/biometría/IA.

Las seis vistas limitan columnas; no autentican ni filtran filas por actor. El JDBC conserva el filtro de usuario activo, rol, matrícula y asignación. ACTIVO se proyecta como BOOLEAN sin conversión; las claves conservan NUMBER(10,0). No expongas la cuenta SQL a navegador o Android. [CREATE VIEW y WITH READ ONLY](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CREATE-VIEW.html).

Si falta CAMPUS_APP, los scripts se detienen antes del DDL. Si una vista ya existe con el contrato exacto, 046 la conserva y valida antes de crear las faltantes. Si un nombre corresponde a otro objeto o su contrato difiere, se detiene antes de cualquier DDL. Si falla una creación después de otra, la anterior permanece por el commit implícito: conserva el error y la cuenta bloqueada, corrige la causa con el DBA y revisa antes de repetir 046. No hay reemplazo automático. Ante un fallo parcial de GRANT, conserva el error y la cuenta bloqueada; `055` mostrará si faltan permisos. Tras corregir la causa, `050` puede repetirse únicamente si sus controles pasan. Oracle confirma DDL/GRANT implícitamente: ROLLBACK no los deshace. No se incluye DROP, REVOKE automático ni reinstalación de tablas. Si aparece un antiguo SELECT directo sobre cualquiera de las seis tablas originales u otro objeto fuera de las vistas, 045 bloquea el proceso: el DBA debe revisar su origen y autorizar una retirada específica antes de reanudar.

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
WHERE OWNER = 'MONITOR_IA_V2' AND VIEW_NAME IN
  ('V_USUARIOS_CURSOS','V_ESTUDIANTES_CURSOS','V_PROFESORES_CURSOS',
   'V_CURSOS_LECTURA','V_MATRICULAS_CURSOS','V_ASIGNACIONES_CURSOS');
SELECT TABLE_NAME, COLUMN_ID, COLUMN_NAME FROM DBA_TAB_COLUMNS
WHERE OWNER = 'MONITOR_IA_V2' AND TABLE_NAME IN
  ('V_USUARIOS_CURSOS','V_ESTUDIANTES_CURSOS','V_PROFESORES_CURSOS',
   'V_CURSOS_LECTURA','V_MATRICULAS_CURSOS','V_ASIGNACIONES_CURSOS') ORDER BY TABLE_NAME, COLUMN_ID;
SELECT p.TABLE_NAME, p.PRIVILEGE FROM DBA_TAB_PRIVS p JOIN DBA_TABLES t
  ON t.OWNER = p.OWNER AND t.TABLE_NAME = p.TABLE_NAME
WHERE p.GRANTEE = 'CAMPUS_APP' AND p.OWNER = 'MONITOR_IA_V2';
```

Esperado: solo CREATE SESSION sin ADMIN OPTION; cero roles, permisos de columna/esquema y concesiones PUBLIC del esquema; seis SELECT sin GRANT OPTION exclusivamente sobre las seis vistas READ_ONLY=Y, con las columnas y el orden de las proyecciones anteriores. La última consulta debe mostrar **cero concesiones directas sobre las 38 tablas** para CAMPUS_APP. La revisión del propietario no ve todos los privilegios efectivos: el DBA debe comprobar también roles no predeterminados, privilegios ANY/de esquema y acceso por PUBLIC antes de desbloquear. [Diccionario de permisos](https://docs.oracle.com/en/database/oracle/oracle-database/26/refrn/DBA_TAB_PRIVS.html).

El [inventario de las seis vistas](docs/PREPARACION_CONEXION_ORACLE.md#alcance-de-las-seis-vistas) documenta las columnas necesarias y las excluidas. La minimización de columnas está preparada para esta consulta; su validación efectiva en Oracle y las pruebas de autorización por persona siguen pendientes.

## 4. Certificado y wallet del servidor

Sigue [el procedimiento TCPS](docs/ORACLE_TCPS_LABORATORIO.md): separa respaldo de archivos de red y mantenimiento del SPFILE, e incluye las dos alternativas de CA y recuperación. Si no existe CA institucional, usa la CA privada de laboratorio allí documentada; no esperes una emisión institucional que no está disponible. No uses un certificado autofirmado de servidor como sustituto de la CA ni copies la clave de la CA al listener.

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

Jesús confirmó **WALLET_ROOT vacío**. La ruta inicial propone WALLET_LOCATION en los archivos de red reales, con el mismo wallet de servidor en ambos lados y sin cambiar ese parámetro estático. Oracle 26ai aún documenta esa búsqueda aunque la depreca para el servidor: **compatibilidad provisional, pendiente de una prueba JDBC real en la instalación de Jesús**. No se garantiza que baste una recarga ni que no haya interrupciones; la primera sesión JDBC segura es el criterio de aceptación. Mantén la cuenta bloqueada durante preparación y audítala antes de desbloquearla para el ensayo.

Primero registra `lsnrctl status LISTENER` y `lsnrctl services LISTENER`, y respalda los archivos de red fuera de Git. Localiza el Oracle Home/TNS_ADMIN y el usuario del servicio reales. Integra la configuración en los archivos existentes; no los sobrescribas ni cambies otras bases.

Precondiciones: WALLET_ROOT vacío, ninguna ubicación existente que deba sustituirse y compatibilidad revisada por el DBA si comparte Oracle Home con otros servicios/PDB. Protege el wallet nuevo y confirma lectura por las cuentas reales de Oracle/listener. Integra en el sqlnet.ora **del servicio de base** (ruta de ejemplo; sustituye por la real):

```text
WALLET_LOCATION = (SOURCE = (METHOD = FILE)
  (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\campus-tcps\servidor)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

Integra el ADDRESS dentro del listener existente y los dos parámetros al nivel correspondiente de listener.ora, sin reemplazar IPC, registro local o entradas necesarias:

```text
(ADDRESS = (PROTOCOL = TCPS)(HOST = 100.127.27.32)(PORT = 2484))
WALLET_LOCATION = (SOURCE = (METHOD = FILE)
  (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\campus-tcps\servidor)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

Es TLS con certificado de servidor y contraseña de aplicación; no requiere certificado privado de Jakelin. Conserva los mecanismos locales de administración. Aplica localmente `lsnrctl reload LISTENER`, `lsnrctl status LISTENER` y `lsnrctl services LISTENER`. Exige endpoint TCPS y FREEPDB1 READY. RELOAD puede interrumpir temporalmente el registro dinámico; si hace falta un reinicio del listener para cargar transporte/wallet, coordina solo esa interrupción. Si no se registra el servicio, el DBA puede pedir `ALTER SYSTEM REGISTER;` en el CDB; no cambies LOCAL_LISTENER a ciegas. No hay SHUTDOWN/STARTUP en esta ruta. Un fallo de carga del wallet requiere diagnóstico, no desactivar TLS ni reiniciar la base por ensayo y error.

La [configuración TLS oficial de Oracle 26ai](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/configuring-transport-layer-security-encryption.html), sección Oracle Wallet Search Order, documenta esta alternativa. WALLET_ROOT por PDB sigue siendo la opción recomendada para mantenimiento: su cambio desde vacío sí necesita reinicio de instancia, con PFILE/respaldo y ventana separados según la sección 5B del procedimiento. No cambies rutas para otros consumidores. La prueba real de la instalación sigue pendiente.

## 6. Verificar desde las dos computadoras

**Solo después de configurar listener y controles, y acordar el ensayo:** en Jesús confirma endpoint y servicio con `lsnrctl`. En ambas computadoras, `Resolve-DnsName FQDN_TAILSCALE_REAL` debe resolver la IP privada prevista; si se remapea al compartir, confirma ese mapa. En Jakelin, `Test-NetConnection FQDN_TAILSCALE_REAL -Port 2484` confirma solamente alcance de red; no demuestra TLS ni autenticación Oracle. Ping puede estar bloqueado y no es un requisito. No ejecutes estas comprobaciones remotas durante la preparación actual.

Entrega a Jakelin por canal privado: DNS, IP privada, puerto TCPS, servicio `FREEPDB1`, usuario `CAMPUS_APP`, secreto por un canal separado y certificados **públicos** de CA con huella SHA-256 comprobada por otro canal. No envíes `ewallet.p12`, `cwallet.sso`, claves de servidor ni credenciales de administración.

Jakelin seguirá [su manual](MANUAL_CONEXION_JAKELIN.md) y ejecutará la prueba JDBC preparada. En una sesión TCPS como CAMPUS_APP se pueden verificar también:

```sql
SELECT SYS_CONTEXT('USERENV','CON_NAME'), SYS_CONTEXT('USERENV','SESSION_USER'),
       SYS_CONTEXT('USERENV','NETWORK_PROTOCOL'), SYS_CONTEXT('USERENV','TLS_VERSION') FROM DUAL;
SELECT ID, CODIGO, NOMBRE, ACTIVO FROM MONITOR_IA_V2.V_CURSOS_LECTURA FETCH FIRST 1 ROWS ONLY;
SELECT ID, ROL, ESTADO FROM MONITOR_IA_V2.V_USUARIOS_CURSOS WHERE 1 = 0;
SELECT ID, USUARIO_ID FROM MONITOR_IA_V2.V_ESTUDIANTES_CURSOS WHERE 1 = 0;
SELECT ID, USUARIO_ID FROM MONITOR_IA_V2.V_PROFESORES_CURSOS WHERE 1 = 0;
SELECT ESTUDIANTE_ID, CURSO_ID FROM MONITOR_IA_V2.V_MATRICULAS_CURSOS WHERE 1 = 0;
SELECT PROFESOR_ID, CURSO_ID FROM MONITOR_IA_V2.V_ASIGNACIONES_CURSOS WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.USUARIOS WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.ESTUDIANTES WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.PROFESORES WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.CURSOS WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.MATRICULAS WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.ASIGNACIONES_PROFESOR WHERE 1 = 0;
SELECT 1 FROM MONITOR_IA_V2.NOTAS WHERE 1 = 0;
SELECT 1 FROM SYS.USER$ WHERE 1 = 0;
```

Esperado: FREEPDB1/CAMPUS_APP/tcps/TLS 1.2 o 1.3; cursos sin filas si sigue vacía; seis vistas consultables con sus columnas exactas; las ocho consultas finales fallan con ORA-00942 u ORA-01031. Ejecuta las negativas por separado para conservar sus resultados. El DBA ya debe haber confirmado la existencia de las tablas: ORA-00942 también puede significar objeto inexistente. No pruebes permisos con INSERT/UPDATE/DELETE ni cargues usuarios ficticios.

La comprobación JDBC incluye las **38 tablas base**, incluidas las seis originales de la consulta, y SYS.USER$. Comprueba además el contrato de las seis vistas y que PASSWORD_HASH, los datos de contacto, descripción/período y campos de auditoría excluidos no son columnas accesibles en ellas (ORA-00904). No intenta DML para probar READ ONLY. Antes de declarar TLS validado, ensaya además que un truststore ajeno y un nombre que no coincida con el certificado rechazan la conexión, sin desactivar la verificación.
