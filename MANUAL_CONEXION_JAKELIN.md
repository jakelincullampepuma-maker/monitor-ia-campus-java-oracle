# Conexión Oracle: Jakelin

Actualizado: 2026-11-13. Trabaja desde la raíz de `monitor-ia-campus-java-oracle`, rama `i1/backend-oracle-integracion`. La base está instalada en el equipo de Jesús; todavía no se ha comprobado conexión desde esta computadora. No ejecutes el instalador ni scripts de concesión contra su base.

## 1. Visual Studio Code y Java 21

Abre la carpeta existente, sin crear otro proyecto. Si falta el soporte Java, instala **Extension Pack for Java** y espera la importación Maven. En la paleta (`Ctrl+Shift+P`), usa **Java: Configure Java Runtime** para confirmar el JDK del proyecto. Los secretos no van en `settings.json`, `launch.json`, `tasks.json` ni archivos del repositorio. [Configuración oficial de Java en VS Code](https://code.visualstudio.com/docs/java/java-project).

En una terminal PowerShell integrada, configura solo el proceso actual. Sustituye la ruta por tu JDK 21 completo:

```powershell
$env:JAVA_HOME = 'C:\ruta\real\al\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
javac -version
.\mvnw.cmd -version
git branch --show-current
git status --short
.\mvnw.cmd -B -pl backend -am verify
```

Esperado: Java/javac 21, Maven 3.9.16 y la rama indicada. Spring Boot se conserva en 4.1.2 y el driver existente en 23.26.4.0.0. `-pl backend -am` compila backend y sus dependencias sin construir ML, DL o Vaadin. Las pruebas ordinarias usan `preparation` y no conectan a Oracle. No cambies Java/PATH globales con `setx`. [Compatibilidad oficial de Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html).

## 2. Confirmar los datos que entrega Jesús

Necesitas una LAN/VPN privada operativa, DNS que corresponda al certificado, IP privada, puerto TCPS real, servicio `FREEPDB1`, cuenta `CAMPUS_APP` con seis permisos SELECT revisados y secreto privado. Jesús debe haber seguido [su manual](MANUAL_CONEXION_JESUS.md). No uses `MONITOR_IA_V2`, SYSTEM ni SYS como usuario del backend.

Comprueba la ruta sin enviar credenciales:

```powershell
$dnsOracle = Read-Host 'DNS privado certificado de Oracle'
$puertoTcps = [int](Read-Host 'Puerto TCPS confirmado por Jesus')
Resolve-DnsName $dnsOracle
Test-NetConnection -ComputerName $dnsOracle -Port $puertoTcps
```

La IP resuelta debe ser la privada acordada. `TcpTestSucceeded=True` comprueba el transporte de red: TCPS usa TCP por debajo. No demuestra que haya TLS válido ni login Oracle. Si falla, revisen VPN, DNS, listener y firewall; no abran 1521 al mundo ni desactiven TLS. No se necesita publicar el backend: seguirá en `127.0.0.1:8080` y tu Vaadin en su puerto configurado, actualmente 8082.

## 3. Crear un truststore fuera de Git

Recibe solo los certificados **públicos** de la CA. Verifica su huella SHA-256 con Jesús por un segundo canal antes de confiar en ellos. No recibas claves privadas ni el wallet del servidor.

Este ejemplo crea una carpeta privada fuera del repositorio y un truststore PKCS12 de certificados; `keytool` solicitará la contraseña sin incluirla en el comando:

```powershell
$carpetaPrivada = Join-Path $env:USERPROFILE '.campus-private'
New-Item -ItemType Directory -Force -Path $carpetaPrivada | Out-Null
$certificadoCa = Read-Host 'Ruta del certificado publico de CA recibido'
$truststoreCampus = Join-Path $carpetaPrivada 'oracle-truststore.p12'
& "$env:JAVA_HOME\bin\keytool.exe" -printcert -file $certificadoCa
# Comparar la huella SHA-256 antes del siguiente comando.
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

## 5. Primera prueba JDBC real: solo lectura y habilitación explícita

Ejecuta este bloque **solo cuando Jesús confirme red, TCPS, cuenta y permisos**, y ambos acuerden el ensayo. No crea objetos ni inserta usuarios. La variable adicional y el perfil Maven son necesarios a la vez:

```powershell
$env:ORACLE_RUN_READ_ONLY_CHECKS = 'true'
try {
    .\mvnw.cmd -B -pl backend -am -Poracle-readonly-it verify
    if ($LASTEXITCODE -ne 0) { throw 'La prueba Oracle fallo. Revisar el informe sin modificar datos.' }
} finally {
    Remove-Item Env:ORACLE_RUN_READ_ONLY_CHECKS -ErrorAction SilentlyContinue
}
```

No confundas el perfil **Maven** `oracle-readonly-it` con el perfil **Spring** `oracle`: la clase de integración activa este último. Arranca un contexto Spring de prueba sin servidor HTTP real y obtiene conexiones del DataSource Oracle de la aplicación. El pool inicializa la zona de sesión `-05:00`; no ejecuta scripts de instalación. El indicador JDBC de solo lectura es orientativo; los permisos Oracle son la barrera real.

Las cuatro pruebas de `OracleReadOnlyIT` comprueban:

1. JDBC real, producto Oracle, PDB FREEPDB1, usuario/esquema de aplicación, protocolo `tcps`, TLS 1.2/1.3 y zona horaria.
2. Solo CREATE SESSION sin ADMIN OPTION, ausencia de roles/objetos propios/privilegios de esquema o columna, seis SELECT directos sin GRANT OPTION y lectura autorizada de esas seis tablas sin recuperar filas.
3. Consulta limitada de cursos: lista Java vacía en la base actualmente vacía; dentro de una transacción `READ ONLY` que termina con rollback. No inventa una identidad académica ni sustituye la autorización del puerto `CourseQueries`.
4. SELECT denegado sobre las otras 32 tablas de MONITOR_IA_V2 y sobre SYS.USER$, sin recuperar datos. Solo acepta ORA-00942/01031, no fallos de red como evidencia de denegación.

Éxito real: en `backend/target/failsafe-reports/pe.monitorcampus.backend.OracleReadOnlyIT.txt`, **Tests run: 4, Failures: 0, Errors: 0, Skipped: 0** y BUILD SUCCESS. Si aparecen `Skipped: 4`, no hubo prueba real. Si más adelante ya hay cursos, el ensayo de base vacía fallará intencionalmente: revisa su precondición, nunca borres datos para hacerlo pasar. Los informes quedan en `target/`, ignorado por Git; no publiques trazas de errores con detalles privados.

El DBA confirma por separado que existen las 38 tablas y audita PUBLIC y otros privilegios: estas negativas no prueban todas las posibles rutas de acceso en Oracle. Antes de aceptar TLS, ambos deben comprobar también que una CA ajena o un nombre distinto al SAN producen rechazo; no cambien el código para permitir esos fallos.

## 6. Arrancar el backend con Oracle

Después del ensayo exitoso, en la misma terminal con las variables privadas:

```powershell
java -jar backend/target/campus-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=oracle
```

La compilación del paso 1 ya produce este JAR ejecutable. Como alternativa Maven, instala primero solo los módulos necesarios y luego arranca backend:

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
| ORA-00942 al leer cursos | Propietario, objeto y concesión SELECT en FREEPDB1; no conceder DBA/ANY TABLE |
| Permisos adicionales o prueba negativa exitosa | Detener el ensayo y revisar concesiones con el DBA |

Revisa [el estado de módulos y las pruebas de esta entrega](docs/PREPARACION_CONEXION_ORACLE.md) antes de continuar con funcionalidades académicas.
