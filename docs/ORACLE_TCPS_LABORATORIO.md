# TCPS: primera conexión y mantenimiento de WALLET_ROOT

Fecha: 2026-11-16. Procedimiento **para ejecución futura y manual por Jesús/DBA**. No se han ejecutado cambios remotos ni una conexión Oracle real. FREEPDB1 tiene las 38 tablas/273 columnas/30 IDENTITY confirmadas; CAMPUS_APP y la configuración TCPS siguen pendientes. Los seis scripts de vistas y concesiones se conservan intactos. El último mensaje informa pruebas visibles TCP/2484 permitido, TCP/1521 y TCP/22 denegados y UDP/2484 denegado; no se propone cambiar Tailscale ahora. Esa evidencia no sustituye el ensayo JDBC.

## Decisión técnica para la primera conexión

El código Java exige TCPS, FREEPDB1, cuenta de aplicación, truststore de certificados y verificación del servidor; **no lee ni exige WALLET_ROOT**. El manual anterior trataba ese parámetro como obligatorio: esa afirmación era demasiado restrictiva.

Oracle 26ai documenta en su [orden de búsqueda de wallets](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/configuring-transport-layer-security-encryption.html) la ubicación WALLET_ROOT/PDB_GUID/tls y también WALLET_LOCATION en sqlnet.ora. Esta última está deprecada para el servidor, no eliminada. Se propone esa ruta sin modificar el SPFILE para el ensayo de laboratorio si el DBA confirma que no interfiere con otros consumidores del Oracle Home: **compatibilidad provisional, pendiente de una prueba JDBC real en la instalación de Jesús**. La ubicación es común, sin aislamiento de wallet por PDB. Se conserva TLS con CA/SAN y las seis vistas. No se garantiza que baste una recarga ni ausencia de interrupciones; la prueba mínima es el criterio de aceptación.

WALLET_ROOT sigue siendo la opción recomendada por Oracle para mantenimiento. Es [no modificable dinámicamente](https://docs.oracle.com/en/database/oracle/oracle-database/26/refrn/WALLET_ROOT.html); cambiarlo desde vacío requiere reiniciar la instancia. Se programa aparte si el DBA elige esa ruta. No se mezclan ambas configuraciones durante el ensayo.

| Requisito | Primera sesión JDBC | Disponibilidad |
|---|---|---|
| CAMPUS_APP con contraseña privada y CREATE SESSION | Indispensable | Se prepara con la base encendida |
| Certificado de servidor con SAN del FQDN, cadena confiable y wallet accesible a los servicios | Indispensable | Emisión/importación con la base encendida |
| TCPS/2484, FREEPDB1 registrado y alcance privado autorizado | Indispensable | Recarga de listener coordinada; podría necesitar una interrupción breve del listener |
| Truststore Java externo a Git y comprobación de CA/nombre | Indispensable | Solo terminal de Jakelin |
| Seis vistas y seis SELECT, auditorías y negativas | Necesarios para las cuatro pruebas completas; no para el SELECT de sesión sobre DUAL | Se preparan con la base encendida, en paralelo a la emisión del certificado |
| Copia de archivos de red, permisos previos y plan de reversión | Control operativo previo a modificar esos elementos | Online |
| Respaldo completo, PFILE y reinicio por WALLET_ROOT | Mantenimiento según política del DBA; no lo exige el protocolo JDBC | Ventana independiente cuando corresponda |

**Primer paso ahora:** Jesús ejecuta el inventario local de la sección 1 y confirma Oracle Home, archivos de red realmente usados y cuentas de servicio. Mientras se emite el certificado, puede preparar CAMPUS_APP y ejecutar los scripts según su manual; Jakelin puede confirmar Java 21. Ninguno de esos pasos necesita esperar un reinicio.

## 1. Condiciones previas y respaldo

Confirma sistema operativo, Oracle Home, TNS_ADMIN y cuentas reales de los servicios de base y listener. Los ejemplos son Windows y Oracle Home con `orapki.exe`; si Oracle corre en Linux/VM/contenedor, el DBA adapta rutas, ACL y ciclo de servicios antes de ejecutar. El Share Tailscale ya fue aceptado; el peer figura Online y su FQDN resuelve a `100.127.27.32` desde Jakelin (`100.64.190.16`). Sigue pendiente la validación de la política completa, aunque Jesús informa haber retirado el permiso general y separado su administración. TCP **2484 está previsto y cerrado según Jesús, todavía sin listener**; no se ha probado el puerto. Sigue [Share, identidad y firewall por equipo](TAILSCALE_ORACLE_COMPARTIDO.md) antes del ensayo. No publiques 1521/2484 en WAN ni crees redirecciones en el router.

El **FQDN completo real de Tailscale** ya fue confirmado y resuelto; se conserva fuera de Git en `.runtime/oracle-v2/oracle-endpoint.private.json`. Jesús lo contrasta con los detalles de su máquina en `Machines` antes de emitir el CSR. No se inventa el sufijo de la tailnet ni se usa el nombre corto. Ese mismo FQDN será el SAN y el host de la URL JDBC. La resolución compartida y cualquier remapeo de IP deben revalidarse al realizar el ensayo; no se modifica el DNS corporativo para forzarla.

Identifica el Oracle Home real y el archivo de parámetros mostrado por `lsnrctl status LISTENER`. El sqlnet.ora del servidor puede estar en TNS_ADMIN o en el directorio de red del Oracle Home/Oracle Base Home: confirma la ubicación usada por el servicio de base, no solo por tu terminal. Conserva administración local y CAMPUS_APP bloqueada durante la preparación. Estos comandos son lectura local; guarda sus detalles fuera de Git:

```powershell
where.exe sqlplus
where.exe lsnrctl
lsnrctl status LISTENER
lsnrctl services LISTENER
```

```sql
-- SQL*Plus administrativo local, CDB$ROOT.
SHOW CON_NAME
SHOW PARAMETER SPFILE
SHOW PARAMETER WALLET_ROOT
SHOW PARAMETER LOCAL_LISTENER
SELECT LOG_MODE FROM V$DATABASE;
SELECT NAME, RAWTOHEX(GUID) AS PDB_GUID, OPEN_MODE FROM V$PDBS WHERE NAME = 'FREEPDB1';
```

Antes de editar red, copia listener.ora y sqlnet.ora a un directorio privado nuevo y conserva los permisos previos. Antes de DDL/GRANT, registra estado de cuenta, inventario y privilegios y aplica la política de respaldo del DBA. El respaldo físico completo tiene su propio procedimiento según ARCHIVELOG/NOARCHIVELOG: no se habilita ARCHIVELOG ni se fuerza un backup en frío para una prueba JDBC. Si la política local exige una ventana de respaldo, el DBA la coordina; no es una exigencia de TCPS.

**Solo para la alternativa WALLET_ROOT de mantenimiento**, respalda el SPFILE en una ruta nueva, existente y privada, antes de modificarlo:

```sql
CREATE PFILE = 'C:\OraclePrivate\respaldo-nuevo\initFREE-pre-TCPS.ora' FROM SPFILE;
```

El PFILE respalda parámetros, no datos, y no se necesita para editar únicamente los archivos de red. No se reemplazan wallets, PFILE ni respaldos anteriores. Si ya hay WALLET_LOCATION, TDE u otros consumidores, el DBA debe resolver esa compatibilidad antes de cambiar la ubicación. Los wallets y sus respaldos contienen claves: acceso solo al DBA/cuentas de servicio autorizadas. El procedimiento no modifica firewall ni Windows.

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

## 4. Ruta inicial: wallet explícito sin cambiar WALLET_ROOT

Condiciones: WALLET_ROOT sigue vacío, el DBA conoce los archivos reales del servidor/listener y no existe otra configuración de wallet que deba conservarse. Usa el wallet nuevo de servidor de las secciones 2/3, por ejemplo `C:\OraclePrivate\campus-tcps\servidor`, con ewallet.p12, cwallet.sso, certificado firmado y cadena. Confirma que las cuentas concretas de ambos servicios pueden leerlo. No copies la clave de la CA a ese directorio ni cambies variables del servicio.

Integra en el **sqlnet.ora del servidor**, sin reemplazar el resto de su contenido y sin duplicar parámetros existentes:

```text
WALLET_LOCATION =
  (SOURCE = (METHOD = FILE)
    (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\campus-tcps\servidor)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

En el `listener.ora` real, agrega un endpoint TCPS al listener existente; este es un **fragmento para integrar**, no un reemplazo del archivo completo:

```text
(ADDRESS = (PROTOCOL = TCPS)(HOST = 100.127.27.32)(PORT = 2484))

WALLET_LOCATION = (SOURCE = (METHOD = FILE)
  (METHOD_DATA = (DIRECTORY = C:\OraclePrivate\campus-tcps\servidor)))
TLS_CLIENT_AUTHENTICATION = FALSE
```

El endpoint se agrega al DESCRIPTION/ADDRESS_LIST existente con sintaxis válida. Preserva IPC, SID_LIST y registro de servicios de otras aplicaciones. Confirma la IP antes del cambio: TCPS se enlaza solo a `100.127.27.32:2484`, sin 0.0.0.0 ni publicación WAN. Sustituye la ruta del ejemplo por la real y usa el mismo wallet/certificado para listener y servidor. TLS_CLIENT_AUTHENTICATION=FALSE selecciona certificado de servidor más contraseña de aplicación; no desactiva TLS ni la validación de CA/nombre en Java. No cambies SQLNET.AUTHENTICATION_SERVICES, SQLNET.NO_NTLM, LOCAL_LISTENER u otros parámetros para resolver un error sin diagnóstico.

Conserva TLS 1.2/1.3 y la negociación segura predeterminada; no añadas TLS antiguo, gestores de confianza permisivos o excepciones de nombre. El código JDBC fija `oracle.net.ssl_server_dn_match=true`. Si conservas TCP/1521 para administración/registro local, restringe el acceso al equipo de Jesús y revisa LOCAL_LISTENER antes de cambiar su dirección. Nunca lo publiques. La política LAN/VPN y la simulación de firewall están en [el manual de Jesús](../MANUAL_CONEXION_JESUS.md).

## 5. Aplicar y comprobar el listener, sin reinicio automático de la base

Tras el respaldo y la revisión de los fragmentos, Jesús/DBA aplica localmente:

```powershell
lsnrctl reload LISTENER
lsnrctl status LISTENER
lsnrctl services LISTENER
```

Comprueba endpoint TCPS/100.127.27.32/2484, FREEPDB1 y handler READY. [RELOAD](https://docs.oracle.com/en/database/oracle/oracle-database/26/netrf/listener-control-utility.html) relee listener.ora sin detener el listener, pero puede dar de baja/reinscribir temporalmente registros dinámicos; coordina ese impacto. No garantiza por sí solo que un wallet nuevo se haya cargado ni que se pueda abrir una sesión TLS. Si falta el servicio, el DBA puede pedir registro con `ALTER SYSTEM REGISTER;` en el CDB, sin cambiar LOCAL_LISTENER.

Si el listener necesita reinicio para activar el transporte/wallet, se programa una interrupción breve **del listener**, con `lsnrctl stop LISTENER` y `lsnrctl start LISTENER`, y se comprueban de nuevo sus servicios. No se reinicia la instancia a ciegas. Si las conexiones nuevas no cargan el wallet en esta instalación, conserva el error y revisa archivos efectivos, ACL y parámetros con el DBA; no declares éxito ni rebajes TLS. Si exige reinicio de instancia o la política excluye parámetros deprecados, se usa la alternativa de mantenimiento siguiente, fuera de la ruta inicial. La primera conexión JDBC es la comprobación final de compatibilidad local, todavía pendiente.

## 5B. Alternativa de mantenimiento: WALLET_ROOT por PDB

Esta opción conserva la recomendación de Oracle para la configuración duradera. Usa el GUID obtenido en V$PDBS y un WALLET_ROOT nuevo; coloca el wallet de servidor en WALLET_ROOT/GUID_REAL/tls y apunta el listener a ese mismo directorio. Revisa y retira únicamente la alternativa WALLET_LOCATION del servidor si había sido configurada, bajo control del DBA; no mantengas configuraciones divergentes.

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

Después valida listener, PDB, inventario y permisos como en la sección 5. No confundas reinicio de listener con reinicio de base: cambiar WALLET_ROOT necesita el segundo; la ruta inicial de WALLET_LOCATION no cambia ese parámetro.

## 6. Validación y desbloqueo de la cuenta

Solo después de confirmar CA, wallet, servicio y alcance privado, el DBA audita la cuenta: PASSWORD, bloqueada durante preparación, solo CREATE SESSION sin ADMIN OPTION, sin roles, objetos propios ni privilegios amplios. Para la prueba mínima sobre DUAL es válido no tener aún concesiones de objetos. Para las cuatro completas requiere además las seis vistas y exactamente sus seis SELECT, con la auditoría del manual de Jesús. Entonces podrá ejecutar `ALTER USER CAMPUS_APP ACCOUNT UNLOCK;` en FREEPDB1. Si primero se probó la sesión y después se preparan vistas/permisos, el DBA vuelve a bloquear la cuenta antes de DDL/GRANT y la audita antes de desbloquear de nuevo. No concedas privilegios para sortear errores de certificados o permisos.

Comparte con Jakelin por canal privado DNS, IP privada, puerto real, FREEPDB1 y certificado público de CA con huella SHA-256 contrastada por otro canal. El secreto de aplicación usa otro medio privado; no se envía en scripts. Jakelin crea un truststore Java solo de certificados y sigue [su manual](../MANUAL_CONEXION_JAKELIN.md): primero la prueba de sesión existente seleccionada por método (una prueba), después las cuatro completas. Test-NetConnection solo comprueba red. Para la primera sesión bastan cuenta/CREATE SESSION y TCPS; las vistas y seis SELECT se requieren para completar las cuatro pruebas. Se preparan mientras se emite el certificado, sin esperar al mantenimiento.

Antes de aceptar TLS, deben fallar tanto un intento con CA no confiable como otro con nombre distinto del SAN, en la misma ruta privada y sin cambiar las verificaciones. Un fallo DNS o timeout no prueba rechazo criptográfico: registra un error de cadena o nombre. No generes esas pruebas sustituyendo el truststore aprobado ni intentando escrituras en la base.

## 7. Recuperación si algo falla

Detén las pruebas y conserva CAMPUS_APP bloqueada. Mantén disponible la administración local previa. Conserva los errores fuera de Git y no repitas GRANT/reinicios a ciegas. En la ruta inicial solo se restauran los archivos de red afectados y se coordina su recarga: el SPFILE no se ha modificado. Únicamente si se eligió y ejecutó la alternativa WALLET_ROOT, el DBA revisa la recuperación de ese parámetro en una ventana propia; no se incluye un RESET automático. No copies un SPFILE sobre una instancia activa ni importes una base encima de los datos por un simple fallo TLS.

Retira o deshabilita únicamente la regla TCPS nueva si el administrador aprobó revertirla; no modifiques reglas corporativas ni restaures indiscriminadamente una política global de firewall. No borres wallets, CA, tablas ni las vistas durante el diagnóstico. La reversión de DDL/permisos requiere un cambio posterior explícito y revisado, no ROLLBACK.

Referencias oficiales: [TLS y WALLET_ROOT en Oracle 26ai](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/configuring-transport-layer-security-encryption.html), [operaciones orapki y SAN](https://docs.oracle.com/en/database/oracle/oracle-database/26/dbseg/orapki-utility-commands-summary.html), [reglas de firewall de Windows](https://learn.microsoft.com/en-us/powershell/module/netsecurity/new-netfirewallrule).
