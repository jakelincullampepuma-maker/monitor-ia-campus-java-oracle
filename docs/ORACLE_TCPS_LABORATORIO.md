# TCPS con CA institucional o de laboratorio y WALLET_ROOT

Fecha: 2026-11-16. Procedimiento **para ejecución futura y manual por el DBA de Jesús**. Nada de lo descrito aquí se ha ejecutado. Estado confirmado: FREEPDB1 con 38 tablas/273 columnas/30 IDENTITY, CAMPUS_APP pendiente y WALLET_ROOT vacío. El ajuste prepara seis vistas READ ONLY y seis SELECT exclusivamente sobre ellas, sin acceso directo a ninguna tabla base; no reinstala ni altera tablas. El [contrato de columnas](PREPARACION_CONEXION_ORACLE.md#alcance-de-las-seis-vistas) también rige el diagnóstico JDBC de cursos. CREATE VIEW directo para MONITOR_IA_V2 sigue pendiente de revisión, respaldo y concesión del DBA; nunca para CAMPUS_APP. Jesús informa pruebas Tailscale guardadas sin protocolo explícito; faltan resultados TCP/UDP corregidos y revisión de permisos efectivos.

## 1. Condiciones previas y respaldo

Confirma sistema operativo, Oracle Home, TNS_ADMIN y cuentas reales de los servicios de base y listener. Los ejemplos son Windows y Oracle Home con `orapki.exe`; si Oracle corre en Linux/VM/contenedor, el DBA adapta rutas, ACL y ciclo de servicios antes de ejecutar. El Share Tailscale ya fue aceptado; el peer figura Online y su FQDN resuelve a `100.127.27.32` desde Jakelin (`100.64.190.16`). Sigue pendiente la validación de la política completa, aunque Jesús informa haber retirado el permiso general y separado su administración. TCP **2484 está previsto y cerrado según Jesús, todavía sin listener**; no se ha probado el puerto. Sigue [Share, identidad y firewall por equipo](TAILSCALE_ORACLE_COMPARTIDO.md) antes del ensayo. No publiques 1521/2484 en WAN ni crees redirecciones en el router.

El **FQDN completo real de Tailscale** ya fue confirmado y resuelto; se conserva fuera de Git en `.runtime/oracle-v2/oracle-endpoint.private.json`. Jesús lo contrasta con los detalles de su máquina en `Machines` antes de emitir el CSR. No se inventa el sufijo de la tailnet ni se usa el nombre corto. Ese mismo FQDN será el SAN y el host de la URL JDBC. La resolución compartida y cualquier remapeo de IP deben revalidarse al realizar el ensayo; no se modifica el DNS corporativo para forzarla.

Antes de cambiar parámetros, acuerda una ventana, duración, operador, acceso administrativo local y plan de recuperación. Mantén CAMPUS_APP bloqueada. Detén clientes de desarrollo propios de forma coordinada; no cierres procesos de otros usuarios. Registra localmente estado de PDB, listener, parámetros y configuración previa, sin publicar sus detalles:

```sql
-- SQL*Plus administrativo local, CDB$ROOT.
SHOW CON_NAME
SHOW PARAMETER SPFILE
SHOW PARAMETER WALLET_ROOT
SHOW PARAMETER LOCAL_LISTENER
SELECT LOG_MODE FROM V$DATABASE;
SELECT NAME, RAWTOHEX(GUID) AS PDB_GUID, OPEN_MODE FROM V$PDBS WHERE NAME = 'FREEPDB1';
```

El DBA debe obtener un respaldo recuperable de la base/PDB y comprobar el procedimiento de restauración. Si usa RMAN, elige el procedimiento adecuado a ARCHIVELOG/NOARCHIVELOG y la disponibilidad; no asumas que un backup online funciona en cualquier configuración. No habilites ARCHIVELOG como efecto secundario de este manual.

Guarda además un PFILE del SPFILE en una **ruta nueva, existente y privada** fuera de Git; sustituye el ejemplo y comprueba que el nombre no existe antes de ejecutar:

```sql
CREATE PFILE = 'C:\OraclePrivate\respaldo-nuevo\initFREE-pre-TCPS.ora' FROM SPFILE;
```

El PFILE respalda parámetros, no los datos. Copia por separado `listener.ora`, `sqlnet.ora`, `tnsnames.ora` si existe, estado de servicios y configuración de firewall a ese respaldo privado, conservando permisos. Copia cualquier wallet existente que vaya a verse afectado antes de cambiarlo; si hay TDE u otros consumidores, detén este procedimiento hasta que el DBA diseñe su compatibilidad. No sobrescribas wallets, PFILE o respaldos anteriores. Los respaldos de wallets contienen claves: acceso solo al DBA y almacenamiento seguro.

## 2. Elegir y preparar la CA

**Institucional:** solicita a su responsable un certificado de servidor para el DNS privado acordado. La clave privada del servidor se crea en su wallet y no se entrega a la CA: solo se envía el CSR. Pide cadena completa (raíz e intermedias), vigencia y finalidad TLS de servidor. Si existe EKU, debe autorizar serverAuth. No compartas el wallet ni reutilices credenciales/certificados de una VPN corporativa.

**Laboratorio autorizado:** crea una CA raíz privada exclusiva del laboratorio, en una ubicación separada del wallet del servidor, sin auto-login para la CA. El responsable de la CA conserva su clave y contraseña fuera del repositorio, preferiblemente fuera del host de Oracle. Esta CA no se instala globalmente en Windows/Java y no sustituye a una PKI institucional en producción. Las contraseñas de wallet se solicitan interactivamente al omitir `-pwd`; no las añadas a comandos ni capturas. Si tu versión no ofrece el prompt, detente y consulta su mecanismo seguro.

En la computadora del responsable de la CA, con directorios nuevos y protegidos:

```powershell
$oracleHomeCampus = Read-Host 'Oracle Home o herramientas orapki reales'
$caLab = Read-Host 'Directorio nuevo y privado de la CA, fuera de Git'
$publicosCa = Read-Host 'Directorio para certificados publicos'
& "$oracleHomeCampus\bin\orapki.exe" wallet create -wallet $caLab
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $caLab -dn 'CN=Campus Lab Root CA' -asym_alg RSA -keysize 4096 -self_signed -validity 365 -sign_alg sha256 -addext_basic_cons CA -addext_ku keyCertSign,cRLSign
& "$oracleHomeCampus\bin\orapki.exe" wallet export -wallet $caLab -dn 'CN=Campus Lab Root CA' -cert "$publicosCa\campus-root-ca.crt"
& "$oracleHomeCampus\bin\orapki.exe" cert display -cert "$publicosCa\campus-root-ca.crt" -complete
```

La raíz debe indicar CA=TRUE y permitir firma de certificados. Documenta responsable, expiración, custodia de clave y renovación. Ningún archivo `ewallet.p12` de la CA ni su contraseña debe llegar a Jakelin o al wallet del listener. Solo se distribuye su certificado público.

## 3. Crear la clave y CSR del servidor

En Jesús, con wallet nuevo de servidor fuera del repositorio:

```powershell
$oracleHomeCampus = Read-Host 'Oracle Home real de Jesus'
$walletServidor = Read-Host 'Directorio nuevo y privado del wallet de servidor'
$dnsOracle = Read-Host 'FQDN completo real de Tailscale confirmado, igual al SAN'
& "$oracleHomeCampus\bin\orapki.exe" wallet create -wallet $walletServidor -auto_login
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -dn "CN=$dnsOracle" -asym_alg RSA -keysize 2048 -addext_san "DNS:$dnsOracle" -addext_ku digitalSignature,keyEncipherment
& "$oracleHomeCampus\bin\orapki.exe" wallet export -wallet $walletServidor -dn "CN=$dnsOracle" -request "$walletServidor\servidor.csr"
```

Envía únicamente el CSR al responsable de la CA elegida. Para la CA de laboratorio, en su computadora y con su wallet privado:

```powershell
$solicitudServidor = Read-Host 'Ruta del CSR recibido'
$certificadoFirmado = Read-Host 'Ruta nueva de salida del certificado publico firmado'
& "$oracleHomeCampus\bin\orapki.exe" cert create -wallet $caLab -request $solicitudServidor -cert $certificadoFirmado -validity 180 -cert_validation_mode strict
& "$oracleHomeCampus\bin\orapki.exe" cert display -cert $certificadoFirmado -complete
```

La vigencia emitida debe quedar dentro de la de su CA. Inspecciona el certificado firmado: emisor esperado, clave coincidente con el CSR, SAN exacto, fechas válidas, firma SHA-256 o superior y uso compatible con TLS de servidor. La sintaxis documentada de `cert create` no incluye `-sign_alg`; esa opción corresponde al certificado autofirmado de `wallet add`. No supongas el algoritmo emitido ni añadas opciones no admitidas: si la herramienta de laboratorio pierde SAN, emite SHA-1/MD5 o no cumple el uso requerido, detente y solicita emisión compatible a la CA institucional o al responsable de PKI antes de desplegar. No desactives validaciones. Para una CA institucional utiliza su proceso de emisión en lugar de `orapki cert create`.

De vuelta en Jesús, importa primero la raíz y cada intermedia del emisor, y después el certificado de servidor. Usa rutas públicas reales recibidas y verificadas:

```powershell
$certificadoRaiz = Read-Host 'Ruta del certificado publico de raiz'
$certificadoFirmado = Read-Host 'Ruta del certificado publico de servidor'
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -trusted_cert -cert $certificadoRaiz
# Repetir -trusted_cert para cada intermedia institucional, si existen.
& "$oracleHomeCampus\bin\orapki.exe" wallet add -wallet $walletServidor -user_cert -cert $certificadoFirmado
& "$oracleHomeCampus\bin\orapki.exe" wallet display -wallet $walletServidor
```

Debe existir un User Certificate y su cadena de confianza. La clave privada permanece en el wallet del servidor; nunca se envía a Jakelin. Protege tanto el wallet como `cwallet.sso` con ACL para administrador y cuentas de servicio concretas de Oracle/listener. Auto-login permite al proceso acceder a la clave: no permitas lectura a usuarios generales.

## 4. Preparar WALLET_ROOT y configuración de red

Usa el GUID exacto obtenido de V$PDBS, sin inventar valores. Elige un WALLET_ROOT absoluto nuevo, por ejemplo `C:\OraclePrivate\wallet-root`. Crea `WALLET_ROOT\GUID_REAL\tls\` y copia allí **solo el wallet de servidor** (`ewallet.p12` y `cwallet.sso`), sin sustituir archivos existentes. Revalida las ACL y que ambos servicios puedan leerlo. Conserva la CA privada en su ubicación separada.

En el `listener.ora` real, agrega un endpoint TCPS al listener existente; este es un **fragmento para integrar**, no un reemplazo del archivo completo:

```text
(ADDRESS = (PROTOCOL = TCPS)(HOST = 100.127.27.32)(PORT = 2484))

WALLET_LOCATION = (SOURCE = (METHOD = FILE)
  (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\wallet-root\GUID_REAL\tls)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

El endpoint se agrega al DESCRIPTION/ADDRESS_LIST existente con sintaxis válida. Preserva IPC, SID_LIST y registro de servicios de otras aplicaciones. Confirma la IP antes del cambio: el nuevo TCPS se enlaza solo a `100.127.27.32`, sin `0.0.0.0`, publicación LAN/WAN ni endpoint IPv6 adicional. El certificado lleva el FQDN, aunque el listener haga bind a la IPv4 privada. `WALLET_LOCATION` corresponde al listener; el servidor 26ai usa WALLET_ROOT. Usa el mismo wallet/certificado para ambos. En el `sqlnet.ora` del servidor integra `TLS_CLIENT_AUTHENTICATION = FALSE`: este diseño autentica al servidor mediante certificado y al usuario por contraseña. No desactiva la validación de la CA ni la identidad del servidor en JDBC.

Conserva TLS 1.2/1.3 y la negociación segura predeterminada; no añadas TLS antiguo, gestores de confianza permisivos o excepciones de nombre. El código JDBC fija `oracle.net.ssl_server_dn_match=true`. Si conservas TCP/1521 para administración/registro local, restringe el acceso al equipo de Jesús y revisa LOCAL_LISTENER antes de cambiar su dirección. Nunca lo publiques. La política LAN/VPN y la simulación de firewall están en [el manual de Jesús](../MANUAL_CONEXION_JESUS.md).

## 5. Ventana de mantenimiento y reinicio planificado

**El siguiente bloque reinicia la base: solo lo ejecuta el DBA dentro de la ventana acordada, con respaldo recuperable y acceso local. No se ha ejecutado en esta entrega.** Confirma otra vez CDB$ROOT, que usa SPFILE y que WALLET_ROOT sigue vacío. Si ya tiene valor, no lo sobrescribas.

```sql
SHOW CON_NAME
SHOW PARAMETER SPFILE
SHOW PARAMETER WALLET_ROOT
-- Sustituir por la ruta elegida y preparada en el paso anterior.
ALTER SYSTEM SET WALLET_ROOT = 'C:\OraclePrivate\wallet-root' SCOPE=SPFILE;
SHUTDOWN IMMEDIATE;
STARTUP;
SHOW PARAMETER WALLET_ROOT
SELECT NAME, OPEN_MODE FROM V$PDBS WHERE NAME = 'FREEPDB1';
```

Si FREEPDB1 estaba abierta antes y ahora figura MOUNTED, el DBA puede abrirla con `ALTER PLUGGABLE DATABASE FREEPDB1 OPEN;`. No cierres otras PDB ni cambies su estado guardado. Revisa el alert log y verifica de nuevo los 38/273/30 con las consultas del manual, que excluyen columnas de vistas.

En la consola local de Jesús aplica `lsnrctl reload LISTENER` y revisa `lsnrctl status LISTENER` y `lsnrctl services LISTENER`. Si añadir TCPS requiere reiniciar el listener, haz `lsnrctl stop LISTENER` y `lsnrctl start LISTENER` **solo dentro de la misma ventana coordinada**. No confundas reinicio de listener con reinicio de base: WALLET_ROOT necesita el segundo. Exige endpoint TCPS en la dirección/puerto acordados y FREEPDB1 READY. Si falta el servicio, el DBA revisa el LOCAL_LISTENER previo y el registro; `ALTER SYSTEM REGISTER;` puede solicitar su actualización sin inventar una nueva dirección.

## 6. Validación y desbloqueo de la cuenta

Solo después de confirmar CA, wallet, servicio y política de red privada, el DBA vuelve a auditar los permisos descritos en el manual de Jesús. Si la cuenta muestra PASSWORD, sigue bloqueada y tiene exactamente el contrato de lectura esperado, podrá ejecutar `ALTER USER CAMPUS_APP ACCOUNT UNLOCK;` en FREEPDB1. No concedas privilegios para sortear errores de certificados o permisos.

Comparte con Jakelin por canal privado DNS, IP privada, puerto real, FREEPDB1 y certificado público de CA con huella SHA-256 contrastada por otro canal. El secreto de aplicación usa otro medio privado; no se envía en scripts. Jakelin crea un truststore Java solo de certificados, fuera de Git, y sigue [su manual](../MANUAL_CONEXION_JAKELIN.md). `Test-NetConnection` comprueba únicamente alcance de red. Para acreditar conexión segura exige las cuatro pruebas Oracle ejecutadas sin omisiones, protocolo tcps, PDB correcta, permisos mínimos y rechazo de USUARIOS.

Antes de aceptar TLS, deben fallar tanto un intento con CA no confiable como otro con nombre distinto del SAN, en la misma ruta privada y sin cambiar las verificaciones. Un fallo DNS o timeout no prueba rechazo criptográfico: registra un error de cadena o nombre. No generes esas pruebas sustituyendo el truststore aprobado ni intentando escrituras en la base.

## 7. Recuperación si algo falla

Detén las pruebas y conserva CAMPUS_APP bloqueada. Mantén disponible la administración local previa. Conserva los errores fuera de Git y no repitas GRANT/reinicios a ciegas. El DBA restaura desde el respaldo únicamente los archivos/parámetros afectados, con una segunda ventana si requiere otro reinicio. Como WALLET_ROOT era vacío, puede revisar su retirada con `ALTER SYSTEM RESET WALLET_ROOT SCOPE=SPFILE;` **solo si todavía no hay otros consumidores ni claves que dependan de él**; si no puede arrancar, usa el PFILE/plan de recuperación verificado. No copies un SPFILE sobre una instancia activa ni importes una base encima de los datos por un simple fallo TLS.

Retira o deshabilita únicamente la regla TCPS nueva si el administrador aprobó revertirla; no modifiques reglas corporativas ni restaures indiscriminadamente una política global de firewall. No borres wallets, CA, tablas ni las vistas durante el diagnóstico. La reversión de DDL/permisos requiere un cambio posterior explícito y revisado, no ROLLBACK.

Referencias oficiales: [TLS y WALLET_ROOT en Oracle 26ai](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/configuring-transport-layer-security-encryption.html), [operaciones orapki y SAN](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/orapki-utility-commands-summary.html), [reglas de firewall de Windows](https://learn.microsoft.com/en-us/powershell/module/netsecurity/new-netfirewallrule).
