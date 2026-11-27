# Conexión Oracle: Jakelin

Actualizado: 2026-11-16. Procedimiento B, desde la raíz de `monitor-ia-campus-java-oracle`, rama `i1/backend-oracle-integracion`. Jesús confirma 38 tablas/273 columnas/30 IDENTITY; CAMPUS_APP y TCPS siguen pendientes. Primera meta: una sesión JDBC real, usando un único método de prueba existente. La cuenta/CREATE SESSION, el certificado y el listener son indispensables; las seis vistas y seis SELECT se requieren para las cuatro pruebas posteriores. WALLET_ROOT vacío no bloquea el código Java: el [procedimiento de Jesús](MANUAL_CONEXION_JESUS.md) contempla la ruta inicial WALLET_LOCATION sin cambiar el SPFILE. No ejecutes SQL administrativo ni el instalador desde esta computadora.

**WALLET_LOCATION: compatibilidad provisional, pendiente de una prueba JDBC real en la instalación de Jesús.** Es una alternativa deprecada para el servidor; no garantiza que baste una recarga ni ausencia de interrupciones. WALLET_ROOT se conserva como alternativa de mantenimiento, con respaldo y reinicio de instancia planificado. Jakelin no modifica ninguna de esas configuraciones.

## 1. Visual Studio Code y Java 21

Abre la carpeta existente, sin crear otro proyecto. Usa el soporte Java ya autorizado; si falta alguna extensión, solicita su habilitación al administrador antes de instalarla en el equipo corporativo. En la paleta (`Ctrl+Shift+P`), usa **Java: Configure Java Runtime** para confirmar el JDK del proyecto. Los secretos no van en `settings.json`, `launch.json`, `tasks.json` ni archivos del repositorio. [Configuración oficial de Java en VS Code](https://code.visualstudio.com/docs/java/java-project).

En una terminal PowerShell integrada, configura solo el proceso actual. Actualmente JAVA_HOME señala al JDK 21, pero PATH resuelve primero Java 8. Comprueba el ejecutable por ruta antes de anteponerlo; si JAVA_HOME falta o apunta a otra versión, introduce la ruta del JDK 21 ya instalado. Son comandos de terminal: no necesitas habilitar scripts ni cambiar la política corporativa de ejecución.

```powershell
$jdkCampus = $env:JAVA_HOME
if (-not $jdkCampus -or -not (Test-Path (Join-Path $jdkCampus 'bin\java.exe'))) {
    $jdkCampus = Read-Host 'Ruta completa del JDK 21 ya instalado'
}
& (Join-Path $jdkCampus 'bin\java.exe') -version
# Continuar solo si muestra 21; de lo contrario corregir $jdkCampus.
$env:JAVA_HOME = $jdkCampus
$env:Path = (Join-Path $jdkCampus 'bin') + ';' + $env:Path
java -version
javac -version
.\mvnw.cmd -version
git branch --show-current
git status --short
```

Esperado: Java/javac 21, Maven 3.9.16 y la rama indicada. Cerrar la terminal descarta este cambio; no modifica Java 8 ni la instalación corporativa. Spring Boot se conserva en 4.1.2 y el driver existente en 23.26.4.0.0. Las llamadas Maven del paso 5 ya compilan backend y sus dependencias con `-pl backend -am`, sin construir ML, DL o Vaadin; no necesitas ejecutar antes otro verify completo si no cambió el código. No cambies Java/PATH globales con setx ni SetEnvironmentVariable User/Machine.

## 2. Confirmar los datos que entrega Jesús

**Share aceptado:** la comprobación local del 2026-11-14 reconoció a DESKTOP-V4ER0TT Online, con `100.127.27.32`, desde WS-JCULLAMPE `100.64.190.16`. Su FQDN completo ya fue recibido y resolvió a la IP esperada; consulta el valor privado en `.runtime/oracle-v2/oracle-endpoint.private.json`. No vuelvas a generar/aceptar otra invitación. TCP **2484** está previsto y cerrado según Jesús, sin listener TCPS operativo. En esta entrega no se repitieron consultas de red ni se probó ningún puerto u Oracle.

Sigue [la guía de mínimo privilegio](docs/TAILSCALE_ORACLE_COMPARTIDO.md) y verifica que el login aceptante y WS-JCULLAMPE correspondan a tu identidad GitHub confirmada. Jesús informa haber retirado el permiso general y separado su acceso administrativo, pero todavía falta validar el JSON completo con las pruebas. Un puerto cerrado sin listener no indica por sí solo un fallo de VPN; un estado Online tampoco acredita permisos TCP o TLS. No compartas el equipo corporativo ni habilites rutas, salida o accesos públicos.

Necesitas Share autorizado, DNS que corresponda al SAN del certificado, TCPS operativo, FREEPDB1 y CAMPUS_APP con un secreto privado. Sus seis SELECT serán únicamente sobre **V_USUARIOS_CURSOS, V_ESTUDIANTES_CURSOS, V_PROFESORES_CURSOS, V_CURSOS_LECTURA, V_MATRICULAS_CURSOS y V_ASIGNACIONES_CURSOS**. No debe tener acceso directo a ninguna tabla base. Las seis vistas son WITH READ ONLY; el [contrato exacto de columnas](docs/PREPARACION_CONEXION_ORACLE.md#alcance-de-las-seis-vistas) refleja las usadas por JdbcCourseQueries. La autorización por actor permanece en la consulta JDBC. Jesús debe completar [su manual](MANUAL_CONEXION_JESUS.md) y el [procedimiento de CA, respaldo y WALLET_ROOT](docs/ORACLE_TCPS_LABORATORIO.md), auditar y desbloquear la cuenta al final. No uses MONITOR_IA_V2, SYSTEM ni SYS en el backend.

**No ejecutes aún este bloque.** Solo después de confirmar Share, controles, listener y ensayo acordado, comprueba la ruta sin enviar credenciales:

```powershell
$dnsOracle = Read-Host 'FQDN completo real de Tailscale copiado por Jesus, igual al SAN'
$puertoTcps = 2484
Resolve-DnsName $dnsOracle
Test-NetConnection -ComputerName $dnsOracle -Port $puertoTcps
```

La IP resuelta debe ser la privada acordada; si Tailscale remapea direcciones al compartir, detente y confirma el mapa. `TcpTestSucceeded=True` solo comprueba alcance de red. Tener Tailscale conectado no prueba Share ni autorización entre tailnets. Las reglas amplias de Access controls se acumulan: Jesús debe revisarlas. El firewall de Jesús limitará además el origen a `100.64.190.16`, destino local `100.127.27.32`, TCP/2484 e interfaz/perfil reales. Un Share al usuario puede admitir otros dispositivos de esa identidad; el firewall es la restricción adicional por equipo. No hay WAN/port forwarding ni cambios en redes corporativas. No necesitas abrir un puerto entrante en tu PC para iniciar JDBC. No se publica el backend: seguirá en 127.0.0.1:8080 y Vaadin en su puerto actual.

Jesús confirmó que al propietario le falta CREATE VIEW: el DBA lo concede directamente a MONITOR_IA_V2, sin ADMIN OPTION, después de revisión y respaldo; nunca a CAMPUS_APP. El orden del propietario para las seis vistas y permisos permanece 045 → 046 → 047 → 050 → 055, con 001_assert_target.sql en la carpeta. Las pruebas visibles TCP/2484 permitido, TCP/1521 y TCP/22 denegados y UDP/2484 denegado son coherentes con lo informado; no se pide reconfigurar Tailscale. Eso no acredita un handshake TCPS ni autenticación Oracle.

## 3. Crear un truststore fuera de Git

Recibe solo los certificados **públicos** de la CA institucional o privada del laboratorio acordado. Verifica su huella SHA-256 con Jesús por un segundo canal antes de confiar en ellos. No recibas la clave privada de CA/servidor, cwallet.sso ni ewallet.p12. La CA del laboratorio se limita al truststore de esta aplicación, sin instalarla globalmente en Windows o Java.

Este ejemplo crea una carpeta privada fuera del repositorio y un truststore PKCS12 de certificados; `keytool` solicitará la contraseña sin incluirla en el comando:

```powershell
$carpetaPrivada = Join-Path $env:USERPROFILE '.campus-private'
New-Item -ItemType Directory -Force -Path $carpetaPrivada | Out-Null
$certificadoCa = Read-Host 'Ruta del certificado publico de CA recibido'
$truststoreCampus = Join-Path $carpetaPrivada 'oracle-truststore.p12'
& "$env:JAVA_HOME\bin\keytool.exe" -printcert -file $certificadoCa
# Comparar la huella SHA-256 antes del siguiente comando.
if (Test-Path -LiteralPath $truststoreCampus) { throw 'El truststore ya existe: verificarlo antes de reutilizar, no sobrescribirlo' }
& "$env:JAVA_HOME\bin\keytool.exe" -importcert -alias campus-oracle-ca -file $certificadoCa -keystore $truststoreCampus -storetype PKCS12
& "$env:JAVA_HOME\bin\keytool.exe" -list -keystore $truststoreCampus -storetype PKCS12
```

Debe contener `trustedCertEntry`, nunca `PrivateKeyEntry`. El servidor debe entregar su cadena intermedia completa. No modifiques el `cacerts` global de Java. Restringe el acceso a la carpeta a tu cuenta y a administradores mediante las propiedades de seguridad de Windows. [Referencia de keytool del JDK 21](https://docs.oracle.com/en/java/javase/21/docs/specs/man/keytool.html).

## 4. Variables privadas de esta terminal

En la misma terminal, con los valores comprobados:

```powershell
$env:ORACLE_JDBC_URL = "jdbc:oracle:thin:@tcps://${dnsOracle}:${puertoTcps}/FREEPDB1"
$env:ORACLE_DB_USER = 'CAMPUS_APP'
$secretoDb = Read-Host 'Contrasena de CAMPUS_APP' -AsSecureString
$env:ORACLE_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secretoDb).Password
$env:ORACLE_TRUSTSTORE_PATH = $truststoreCampus
$env:ORACLE_TRUSTSTORE_TYPE = 'PKCS12'
$secretoTruststore = Read-Host 'Contrasena del truststore local' -AsSecureString
$env:ORACLE_TRUSTSTORE_PASSWORD = [System.Net.NetworkCredential]::new('', $secretoTruststore).Password
```

Las contraseñas se introducen en prompts y no quedan como texto de comandos en el historial. Las variables del proceso contienen secretos: no las imprimas, captures ni exportes. No uses `Get-ChildItem Env:` para diagnóstico. No se requiere un `.env`: Spring no lo carga automáticamente en este proyecto. Otra terminal o una ejecución desde el botón de VS Code no hereda estas variables; para esta prueba usa la terminal ya configurada.

`ORACLE_TRUSTSTORE_TYPE` admite PKCS12 (predeterminado) o JKS. La ruta debe ser absoluta y el almacén debe abrir con la contraseña, contener certificados confiables y carecer de claves. La verificación `oracle.net.ssl_server_dn_match=true` se fija en código; la URL no acepta parámetros para sobrescribirla. El driver valida cadena e identidad durante el handshake. No se necesita `JAVA_TOOL_OPTIONS`, `MAVEN_OPTS`, wallet Oracle ni dependencias PKI adicionales para este truststore Java. [Seguridad del cliente JDBC Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/jjdbc/client-side-security.html).

## 5. Una prueba mínima de sesión, después las cuatro completas

Antes de empezar, Jesús confirma endpoint TCPS activo en 2484, FREEPDB1 READY, certificado vigente con SAN del DNS acordado, CA pública entregada y cuenta CAMPUS_APP desbloqueada para el ensayo. El alcance privado debe permitir ese único puerto; si el firewall lo bloquea, el responsable autorizado debe resolverlo, sin abrir otros puertos ni rebajar TLS. No necesitas arrancar el backend ni Vaadin para ejecutar estas pruebas.

**Mínima:** reutiliza `springJdbcSessionUsesExpectedPdbIdentityAndTls`, que solo consulta información de sesión en DUAL. No necesita vistas, usuarios académicos, DDL o DML. Comprueba el DataSource real de Spring, producto Oracle, FREEPDB1, identidad/esquema de aplicación, TCPS y TLS 1.2/1.3; observa SESSIONTIMEZONE sin exigir -05:00 ni cambiarla. La variable adicional y el perfil Maven son necesarios a la vez:

```powershell
$env:ORACLE_RUN_READ_ONLY_CHECKS = 'true'
try {
    .\mvnw.cmd -B -pl backend -am -Poracle-readonly-it '-Dit.test=OracleReadOnlyIT#springJdbcSessionUsesExpectedPdbIdentityAndTls' verify
    if ($LASTEXITCODE -ne 0) { throw 'La conexion minima fallo; conservar el error privado y coordinar con Jesus' }
    [xml]$informeOracle = Get-Content -Raw 'backend/target/failsafe-reports/TEST-pe.monitorcampus.backend.OracleReadOnlyIT.xml'
    if ([int]$informeOracle.testsuite.tests -ne 1 -or [int]$informeOracle.testsuite.failures -ne 0 -or [int]$informeOracle.testsuite.errors -ne 0 -or [int]$informeOracle.testsuite.skipped -ne 0) {
        throw 'La sesion Oracle no quedo acreditada: se requiere una prueba ejecutada sin omisiones'
    }
} finally {
    Remove-Item Env:ORACLE_RUN_READ_ONLY_CHECKS -ErrorAction SilentlyContinue
}
```

Éxito mínimo: **Tests run: 1, Failures: 0, Errors: 0, Skipped: 0** y BUILD SUCCESS en ese informe. El contexto de prueba no abre un servidor HTTP y mantiene DN matching/truststore del código de aplicación. Esta prueba demuestra la sesión segura, no los seis permisos ni el acceso a cursos. No basta con TCP abierto o Hikari iniciado.

El selector se comprobó localmente con Java 21 y Failsafe 3.5.4, manteniendo ausente ORACLE_RUN_READ_ONLY_CHECKS: BUILD SUCCESS y exactamente **una prueba Oracle omitida**, sin crear contexto Oracle. El registro ignorado es `.runtime/oracle-v2/minimal-jdbc-selector-guard.log`. Esa comprobación no es una conexión real. La [selección de método](https://maven.apache.org/surefire/maven-failsafe-plugin/examples/single-test.html) no añade otra clase, módulo o dependencia.

**Completas:** después del éxito mínimo y de que Jesús termine/audite las seis vistas y los seis SELECT, ejecuta la misma clase entera. El selector explícito de clase evita conservar un filtro de método de otro comando:

```powershell
$env:ORACLE_RUN_READ_ONLY_CHECKS = 'true'
try {
    .\mvnw.cmd -B -pl backend -am -Poracle-readonly-it '-Dit.test=OracleReadOnlyIT' verify
    if ($LASTEXITCODE -ne 0) { throw 'La prueba Oracle fallo. Revisar el informe sin modificar datos.' }
    [xml]$informeOracle = Get-Content -Raw 'backend/target/failsafe-reports/TEST-pe.monitorcampus.backend.OracleReadOnlyIT.xml'
    if ([int]$informeOracle.testsuite.tests -ne 4 -or [int]$informeOracle.testsuite.failures -ne 0 -or [int]$informeOracle.testsuite.errors -ne 0 -or [int]$informeOracle.testsuite.skipped -ne 0) {
        throw 'Se requieren las cuatro pruebas Oracle ejecutadas sin omisiones'
    }
} finally {
    Remove-Item Env:ORACLE_RUN_READ_ONLY_CHECKS -ErrorAction SilentlyContinue
}
```

No confundas el perfil **Maven** `oracle-readonly-it` con el perfil **Spring** `oracle`: la clase de integración activa este último. Arranca un contexto Spring de prueba sin servidor HTTP real y obtiene conexiones del DataSource Oracle de la aplicación. El pool no configura SQL de inicialización ni fuerza una zona horaria: se retiró `ALTER SESSION SET TIME_ZONE`. No sustituirlo por `setSessionTimeZone`, `ORA_SDTZ` ni ajustes globales de zona de la JVM. No ejecuta scripts de instalación. El indicador JDBC de solo lectura es orientativo; los permisos Oracle son la barrera real. Las implicaciones temporales se documentan en [Oracle 26ai](docs/ORACLE_26AI_INTEGRACION.md#zona-horaria-sin-alter-session).

Las cuatro pruebas de `OracleReadOnlyIT` comprueban:

1. JDBC real, producto Oracle, PDB FREEPDB1, usuario/esquema de aplicación, protocolo `tcps`, TLS 1.2/1.3 y SESSIONTIMEZONE disponible, sin imponer un offset o región.
2. Solo CREATE SESSION sin ADMIN OPTION; ausencia de roles/objetos propios/privilegios de esquema o columna; seis SELECT sin GRANT OPTION exclusivamente sobre las seis vistas; VALID/READ_ONLY=Y, columnas y orden exactos (3/2/2/4/2/2) y rechazo de PASSWORD_HASH y campos excluidos de perfiles/cursos/matrículas/asignaciones con ORA-00904. No intenta escrituras para probar READ ONLY.
3. Consulta limitada sobre V_CURSOS_LECTURA: lista Java vacía en la base actualmente vacía; dentro de una transacción `READ ONLY` que termina con rollback. No inventa una identidad académica ni sustituye la autorización del puerto `CourseQueries`.
4. SELECT denegado sobre las **38 tablas base**, incluidas USUARIOS, ESTUDIANTES, PROFESORES, CURSOS, MATRICULAS y ASIGNACIONES_PROFESOR, y sobre SYS.USER$, sin recuperar datos. Solo acepta ORA-00942/01031, no fallos de red como evidencia de denegación.

Éxito real: en `backend/target/failsafe-reports/pe.monitorcampus.backend.OracleReadOnlyIT.txt`, **Tests run: 4, Failures: 0, Errors: 0, Skipped: 0** y BUILD SUCCESS. Si aparecen `Skipped: 4`, no hubo prueba real. Si más adelante ya hay cursos, el ensayo de base vacía fallará intencionalmente: revisa su precondición, nunca borres datos para hacerlo pasar. Los informes quedan en `target/`, ignorado por Git; no publiques trazas de errores con detalles privados.

El DBA confirma por separado que existen las 38 tablas y audita PUBLIC y otros privilegios: estas negativas no prueban todas las posibles rutas de acceso en Oracle. Antes de aceptar TLS, ambos deben comprobar también que una CA ajena o un nombre distinto al SAN producen rechazo; no cambien el código para permitir esos fallos.

## 6. Arrancar el backend con Oracle

Después del ensayo exitoso, en la misma terminal con las variables privadas:

```powershell
java -jar backend/target/campus-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=oracle
```

La verificación del paso 5 ya produce este JAR ejecutable. Como alternativa Maven, instala primero solo los módulos necesarios y luego arranca backend:

```powershell
.\mvnw.cmd -B -pl backend -am install -DskipTests
.\mvnw.cmd -pl backend spring-boot:run '-Dspring-boot.run.profiles=oracle'
```

Ambas formas intentan conexión al arrancar. En otra terminal puedes consultar `Invoke-RestMethod http://127.0.0.1:8080/api/v1/status`. Su respuesta continúa en PREPARATION: no verifica la base ni activa login, cursos, notas, asistencias o IA. No hay endpoint público de diagnóstico Oracle. Si 8080 está ocupado, detén tu instancia anterior con Ctrl+C; no cierres procesos ajenos ni cambies Vaadin.

Al terminar, Ctrl+C y cierra la terminal privada. Para eliminar los secretos del proceso sin cerrarla:

```powershell
Remove-Item Env:ORACLE_DB_PASSWORD,Env:ORACLE_TRUSTSTORE_PASSWORD -ErrorAction SilentlyContinue
Remove-Variable secretoDb,secretoTruststore -ErrorAction SilentlyContinue
```

## 7. Interpretar fallos sin rebajar controles

| Síntoma | Revisar |
|---|---|
| Falta una variable o el truststore no abre | Ruta absoluta, formato y contraseña privados; no se ha aceptado una configuración válida |
| Timeout o conexión rechazada | Ruta privada, DNS, puerto, listener, firewall y energía del equipo de Jesús |
| PKIX / certificado no confiable | CA correcta, cadena completa, vigencia y reloj; no instalar un certificado sin verificar su huella |
| Error de nombre/DN | DNS de URL igual al SAN del servidor; no desactivar DN matching |
| ORA-12514 | FREEPDB1 abierta y registrada en el listener correcto |
| ORA-01017 / ORA-28000 | Secreto o cuenta local en esa PDB; coordinar con Jesús y evitar intentos repetidos |
| ORA-00942 al leer cursos | Propietario, seis vistas y seis concesiones en FREEPDB1; no conceder SELECT directo sobre las tablas originales ni DBA/ANY TABLE |
| Permisos adicionales o prueba negativa exitosa | Detener el ensayo y revisar concesiones con el DBA |

Revisa [el estado de módulos y las pruebas de esta entrega](docs/PREPARACION_CONEXION_ORACLE.md) antes de continuar con funcionalidades académicas.
