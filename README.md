# Monitor IA Campus 3.0 — Java / Oracle

Base compartida Java / Oracle, versión 0.1, para los cinco integrantes. No es
una migración terminada ni la plataforma anterior reescrita. Historial nuevo,
sin credenciales heredadas. `monitor-ia-campus` queda intacto.

Repositorio privado: https://github.com/jakelincullampepuma-maker/monitor-ia-campus-java-oracle

## Arquitectura

```text
api/               OpenAPI 3.1, JSON Schema y ejemplos sin credenciales
contracts/         DTO Java compartidos; bytecode 17 compatible con Android
domain/            Reglas académicas independientes del framework
application/       Casos de uso/puertos, registro de modelos pendientes
oracle-adapter/    TCPS opt-in y consulta interna de cursos; sin conexión por defecto
backend/           Spring Boot 4.1.2, REST y seguridad cerrada por defecto
web/               Vaadin Flow 25.3.5, aplicación Java separada
ml/                Tribuo 4.3.2, separación temporal y candidatos inactivos
dl/                DJL 0.40.0 API, sin motores nativos ni pesos descargados
android/           Aplicación Java/Views, Gradle independiente
database/oracle/   DDL completo de 38 tablas desde CSV; manual, no ejecutado
docs/              Compatibilidad, coordinación, seguridad y plan de portado
.github/           CI preparada, CODEOWNERS propuesto
```

Backend, Vaadin, ML y DL usan JDK 21. Android usa ese JDK de compilación,
pero fuentes/bytecode Java 17 y SDK 36. Vaadin genera recursos JavaScript
para el navegador; no se escribe una aplicación React ni código Kotlin.
Las bibliotecas DL pueden necesitar binarios nativos; todavía no se incorporan.
No se requiere un servicio Python para esta base.

## Instalación y comprobación

Usar un JDK 21 completo y verificado (por ejemplo Microsoft OpenJDK desde
https://learn.microsoft.com/en-us/java/openjdk/download o Eclipse Temurin desde
https://adoptium.net/temurin/releases/?version=21). Para un build personalizado
del cliente Vaadin, Node.js 24+ y npm 11.3+ desde https://nodejs.org/.
El Maven Wrapper fija Maven 3.9.16; al primer uso descarga herramientas y
dependencias desde sus repositorios HTTPS. No copiar una .env del sistema previo.
Configurar solo esta terminal, reemplazando la ruta de ejemplo por el JDK real:

```powershell
$env:JAVA_HOME = 'C:\ruta\al\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
javac -version
.\mvnw.cmd -version
.\mvnw.cmd -B verify
.\mvnw.cmd -B install -DskipTests
.\mvnw.cmd -pl backend spring-boot:run
```

En otra terminal, con el mismo JDK:

```powershell
.\mvnw.cmd -pl web spring-boot:run
```

Linux/macOS: `sh mvnw` en lugar de `mvnw.cmd`; se requiere validar el entorno
concreto. Backend: http://127.0.0.1:8080/api/v1/status. Web:
http://127.0.0.1:8081/. Ambos escuchan solo en loopback. Para empaquetar la
web con cliente Vaadin: `mvnw.cmd -Pproduction -pl web -am package`.

Comprobación local del 2026-11-10: ocho módulos Maven compilados, 18 pruebas
JUnit aprobadas y empaquetado de producción Vaadin aprobado con su bundle
precompilado. Android: cuatro pruebas y APK pendientes por ausencia de SDK.
JAVA_HOME se configuró únicamente en los procesos de revisión; no se cambió el
Java 8 ni el PATH del sistema. El JDK portátil de revisión está en una carpeta
temporal; cada integrante debe disponer de un JDK 21 en una ubicación estable.
Detalles y límites: [informe de verificación](docs/VERIFICACION.md).

## Qué existe realmente

GET `/api/v1/status` es la única API implementada: devuelve PREPARATION y
funcionalidades apagadas. El resto del espacio HTTP se deniega; no hay
cuenta por defecto ni autenticación académica operativa. El contrato de
login/cursos/notas/chat y preferencias/recomendaciones/alertas es propuesto,
marcado como tal en [OpenAPI](api/openapi.json). La vista Vaadin es informativa;
la pantalla Android solo permite comprobar el estado del backend.

Para Android, abrir `android/` en Android Studio y seguir [su guía](android/README.md).
Emulador: http://10.0.2.2:8080/. Dispositivo USB: adb reverse tcp:8080 tcp:8080.
HTTP solo debug y orígenes locales; release necesita un servidor HTTPS propio.

## Oracle, sin cambios automáticos

Por defecto no se crea DataSource ni se ejecuta SQL. El perfil `oracle`
requiere ORACLE_JDBC_URL, ORACLE_DB_USER y ORACLE_DB_PASSWORD suministrados por
el operador, además de ORACLE_TRUSTSTORE_PATH y ORACLE_TRUSTSTORE_PASSWORD.
ORACLE_TRUSTSTORE_TYPE admite PKCS12 (predeterminado) o JKS. El truststore
privado contiene certificados, sin claves, y se valida antes de abrir el pool.
TCPS verifica cadena e identidad del servidor. La cuenta de aplicación será
distinta de MONITOR_IA_V2/SYS/SYSTEM, sin DDL ni permisos de escritura.

Solo después de aprobar y configurar esa base nueva, el operador podrá iniciar
`mvnw.cmd -pl backend spring-boot:run -Dspring-boot.run.profiles=oracle` con las
variables privadas ya definidas. El perfil intentará conectar; no ejecutará
el esquema. La conexión real sigue pendiente; la prueba preparada requiere
el perfil Maven `oracle-readonly-it` y ORACLE_RUN_READ_ONLY_CHECKS=true.

Estado comunicado por el equipo el 2026-11-13: Jesús ya instaló Oracle 26ai
Free y el esquema MONITOR_IA_V2 en FREEPDB1, con 38 tablas, 273 columnas,
30 IDENTITY y cero registros. No repitas el instalador. Sigue los manuales
actuales de [Jesús](MANUAL_CONEXION_JESUS.md) y
[Jakelin](MANUAL_CONEXION_JAKELIN.md), y consulta el
[estado académico y las pruebas locales](docs/PREPARACION_CONEXION_ORACLE.md).

Actualización de seguridad del 2026-11-16: el JDBC usa seis vistas READ ONLY:
V_USUARIOS_CURSOS (ID/ROL/ESTADO), V_ESTUDIANTES_CURSOS y V_PROFESORES_CURSOS
(ID/USUARIO_ID), V_CURSOS_LECTURA (ID/CODIGO/NOMBRE/ACTIVO), V_MATRICULAS_CURSOS
(ESTUDIANTE_ID/CURSO_ID) y V_ASIGNACIONES_CURSOS (PROFESOR_ID/CURSO_ID).
CAMPUS_APP recibirá seis SELECT exclusivamente sobre esas vistas, sin lectura
directa de ninguna tabla base. Consulta el [alcance y los controles pendientes](docs/PREPARACION_CONEXION_ORACLE.md#alcance-de-las-seis-vistas).
Los scripts opcionales comprueban cuenta, inventario y seis vistas antes de conceder.
WALLET_ROOT aún está vacío: consulta el [procedimiento TCPS con respaldo y CA](docs/ORACLE_TCPS_LABORATORIO.md).

El Share de la máquina Oracle ya fue aceptado; el cliente Tailscale la reconoce
Online y su FQDN resuelve a la IP privada prevista. Falta validar la política
completa y preparar TCP/2484, todavía sin listener. La [guía de Share y mínimo privilegio](docs/TAILSCALE_ORACLE_COMPARTIDO.md)
incluye la plantilla de Access controls, revisión de reglas amplias y restricción
adicional del firewall por equipo. El login y el FQDN reales se conservan fuera
de Git. Estas comprobaciones básicas no acreditan TCPS ni conexión JDBC. Jesús informa
pruebas guardadas sin protocolo explícito: faltan los resultados TCP/UDP corregidos
y la revisión de permisos efectivos. CREATE VIEW para el propietario sigue pendiente
de concesión específica del DBA tras revisión y respaldo.

[Oracle](database/oracle/README.md) prepara las 38 tablas, 273 columnas y
133 restricciones de los CSV anteriores (65 FK). El prototipo de 10 tablas
se conserva como referencia y se bloquea al ejecutarlo como script; ambos
modelos son incompatibles. El instalador requiere `MONITOR_IA_V2` vacío en
`FREEPDB1` y se detiene si encuentra objetos. Consulta el
[manual de Jesús](database/oracle/MANUAL_JESUS.md) y el
[informe de integración Java](docs/ORACLE_26AI_INTEGRACION.md) para los cambios,
pruebas y decisiones pendientes de aprobación. La consulta JDBC de cursos
es interna; no habilita un endpoint académico ni autenticación. Oracle hace
COMMIT implícito de DDL: el plan de reversión se basa en un esquema nuevo y
respaldo/restauración, no en prometer ROLLBACK del DDL. Supabase usa PostgreSQL:
el nuevo Oracle necesita su propia instalación/servicio; no transforma Supabase.

## Equipo y próximos pasos

I1 Jakelin: Oracle/backend/seguridad/integración. I2 Jhoshef: ML. I3 Fabián:
DL/visión. I4 Rose: Vaadin/web. I5 Jesús: Android Java. Responsabilidades,
ramas de trabajo y revisiones: [EQUIPO](docs/EQUIPO.md), [CONTRIBUTING](CONTRIBUTING.md).
Créditos: [ATTRIBUTION](ATTRIBUTION.md). Plan de las 12 partes:
[REUTILIZACION](docs/REUTILIZACION.md). Riesgos y evidencia:
[COMPATIBILIDAD](docs/COMPATIBILIDAD.md), [VERIFICACION](docs/VERIFICACION.md).

Las tareas inmediatas son acordar contratos y Oracle real, implementar
autenticación Java con pruebas negativas, y luego cursos/notas/chat con
autorización por fila. No copiar tokens, hashes, imágenes, modelos ni datos
del repositorio previo sin una revisión específica. Oracle y Android tienen
pruebas pendientes: compilar el esqueleto no valida la integración Oracle, la
app en un dispositivo ni los modelos de IA.


## Clonar y comenzar por integrante

Necesitas acceso al repositorio privado mediante tu propia cuenta GitHub.
No compartir tokens o credenciales de Jakelin. No incluir tokens en la URL.
Consulta [la guía del equipo](docs/EQUIPO.md) para responsabilidades y revisiones.

| Integrante | Rama propia |
|---|---|
| I1 Jakelin | `i1/backend-oracle-integracion` |
| I2 Jhoshef | `i2/machine-learning-java` |
| I3 Fabián | `i3/deep-learning-vision-java` |
| I4 Rose | `i4/web-vaadin` |
| I5 Jesús | `i5/android-java` |

Cada integrante reemplaza la rama de ejemplo por la suya:

```powershell
git clone --branch i1/backend-oracle-integracion https://github.com/jakelincullampepuma-maker/monitor-ia-campus-java-oracle.git
cd monitor-ia-campus-java-oracle
git branch --show-current
git status
```

Configura un JDK 21 propio con las instrucciones anteriores. No necesitas
Oracle para ejecutar `mvnw.cmd -B verify`. I2/I3 trabajan offline con datos
sintéticos; I4 construye Vaadin; I5 prepara Android SDK según su README.
Solo `/api/v1/status` funciona: login, cursos, notas y chatbot siguen como
contratos propuestos. No presentar las pantallas de preparación como operativas.

Trabaja únicamente en tu rama y abre Pull Request hacia main para revisión.
No hagas push directo a main, force push, migraciones ni activación de modelos.
Para incorporar main a tu rama, guarda primero tus cambios, ejecuta `git fetch
origin` y luego `git merge origin/main`; revisa los conflictos sin sobrescribir
el trabajo de otros. La protección remota de ramas y las invitaciones no se
configuran en esta publicación; CODEOWNERS propone revisión, no la impone solo.

CI se ejecuta en los pushes de main/ramas del equipo, Pull Requests y de forma
manual. Los jobs comprueban Maven/JUnit, empaquetado Vaadin y Android con SDK
del runner. No ejecutan DDL, Oracle real, entrenamiento ni pruebas de hardware.
Consulta los resultados reales, sin asumir aprobación por existir el YAML:
https://github.com/jakelincullampepuma-maker/monitor-ia-campus-java-oracle/actions
