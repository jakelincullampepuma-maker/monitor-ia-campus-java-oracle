# Preparación de conexión y módulos académicos

Actualizado: 2026-11-14. Rama: `i1/backend-oracle-integracion`. Jesús confirma 38 tablas, 273 columnas y 30 IDENTITY; CAMPUS_APP aún no existe y WALLET_ROOT está vacío. El último estado de datos informado fue cero registros; no se ha comprobado conexión desde Java. Se mantienen JDK 21, Spring Boot 4.1.2 y ojdbc11 23.26.4.0.0. Las secciones de verificación anteriores conservan su fecha y alcance histórico.

## Componentes revisados y preparados

`application.CourseQueries` conserva su puerto de lectura; `JdbcCourseQueries` usa cinco tablas y la vista MONITOR_IA_V2.V_USUARIOS_CURSOS. La vista proyecta únicamente ID/ROL/ESTADO y es WITH READ ONLY. Se conserva la identidad parametrizada y el alcance por usuario activo, matrícula/asignación y rol; no se añade otro repositorio ni endpoint. Sus seis pruebas JDBC usan dobles y no acreditan por sí solas la ejecución del SQL ni la autorización efectiva en Oracle.

`OracleConfiguration` ya existía y se amplía con truststore Java explícito, cargado desde variables privadas. Rechaza URL sin TCPS, servicio distinto de FREEPDB1, parámetros de URL, credenciales vacías y propietario/SYS/SYSTEM. Valida archivo absoluto, tipo PKCS12/JKS, contraseña, al menos un certificado y ausencia de claves antes de abrir el pool. Fija DN matching, tiempos máximos de conexión/lectura, pool de hasta tres conexiones y zona de sesión -05:00. El flag JDBC readOnly no sustituye permisos de Oracle. No hay administrador de confianza permisivo ni se desactiva validación TLS.

El perfil Spring `oracle` es manual; el arranque normal carece de DataSource. No se ejecuta DDL/DML de arranque, Flyway o Liquibase. El estado HTTP no revela configuración Oracle y sigue en PREPARATION. Se conserva la seguridad que deniega todas las rutas salvo GET `/api/v1/status`, sin cuentas predeterminadas.

`OracleReadOnlyIT` usa un contexto Spring real y el mismo DataSource. Solo se descubre con el perfil Maven `oracle-readonly-it` y solo se habilita con `ORACLE_RUN_READ_ONLY_CHECKS=true`. Sus comprobaciones de sesión, metadatos, cursos vacíos y denegaciones están descritas en el manual de Jakelin. No necesita un usuario académico ficticio. La lectura directa limitada de cursos es diagnóstica; las reglas de `CourseQueries.visibleTo` todavía requieren una prueba con identidades autorizadas en un entorno de ensayo independiente.

`050_course_read_grants.sql` concede SELECT sobre CURSOS, ESTUDIANTES, PROFESORES, MATRICULAS, ASIGNACIONES_PROFESOR y V_USUARIOS_CURSOS. USUARIOS no se concede y figura entre las 33 tablas cuya lectura se debe rechazar en OracleReadOnlyIT. La prueba verifica también las tres columnas de la vista, READ_ONLY=Y y que PASSWORD_HASH produzca ORA-00904 sin intentar DML. `045` exige cuenta, inventario y ausencia de permisos incompatibles; `046` crea la vista sin OR REPLACE/FORCE; `047` valida sus metadatos/dependencia; `055` audita las seis concesiones. Son etapas manuales posteriores, excluidas del instalador. DDL/GRANT confirman implícitamente: ante fallos parciales se conserva evidencia y la cuenta bloqueada, sin borrado ni REVOKE automático. El DBA revisa también roles, ANY, privilegios de esquema y PUBLIC antes del desbloqueo.

No se modifica el DDL generado de las 38 tablas, sus CSV, manifiesto, restricciones, IDENTITY ni datos. Solo se prepara un objeto de vista adicional y sus permisos. Su creación requiere CREATE VIEW para el propietario; CAMPUS_APP solo necesita CREATE SESSION y los seis SELECT. La vista limita columnas y expone los actores a la cuenta de aplicación; el filtro por persona sigue siendo responsabilidad de la consulta autorizada y la futura autenticación del servidor.

Manuales actuales: [Jesús](../MANUAL_CONEXION_JESUS.md), [Jakelin](../MANUAL_CONEXION_JAKELIN.md), [Share Tailscale entre tailnets](TAILSCALE_ORACLE_COMPARTIDO.md) y [TCPS con CA, respaldo y reinicio planificado](ORACLE_TCPS_LABORATORIO.md). El [informe anterior](ORACLE_26AI_INTEGRACION.md) conserva su alcance histórico.

## Qué falta antes de activar cada módulo

| Módulo | Implementación actual | Trabajo y pruebas necesarias |
|---|---|---|
| Usuarios | Tabla USUARIOS; consulta interna de ID/ROL/ESTADO | Puerto/repositorio y servicio; DTO sin password_hash, tokens o biometría; unicidad y validación; auditoría y pruebas de privacidad |
| Autenticación | Sin login operativo; UserDetailsService rechaza usuarios y HTTP permanece cerrado | Elegir emisor y validación de credenciales/tokens; hash seguro y migración de hashes existentes; usuarios inactivos, expiración, revocación, intentos repetidos y roles resueltos por el servidor |
| Estudiantes | Tabla y FK a USUARIOS; utilizada en el alcance de cursos | Contratos, servicio/repositorio y consultas limitadas al propio estudiante o a un profesor asignado; probar ID de perfil distinto de ID de usuario |
| Profesores | Tabla y ASIGNACIONES_PROFESOR utilizadas en cursos | Contratos, servicio/repositorio, validación de asignación y operaciones de administración; pruebas de acceso cruzado y de profesor no asignado |
| Cursos | Puerto y JDBC interno parametrizado; sin endpoint | Pruebas Oracle del SQL y BOOLEAN; usuario activo/inactivo/desconocido, admin, dos alumnos y dos profesores con cursos diferentes; paginación y errores; exponer solo tras autenticar y autorizar |
| Matrículas | Tabla y FK; lectura indirecta en cursos | Casos de uso, vigencia y política de duplicados; transacciones/concurrencia y pruebas de integridad antes de conceder cualquier escritura |
| Notas | AcademicAccess con seis pruebas de reglas; tablas NOTAS/EVALUACIONES | Contratos, rango/precisión, servicios/repositorios; validar asignación, dueño y rol desde servidor; auditoría, cambios concurrentes, consultas cruzadas y pruebas Oracle |
| Asistencias | ASISTENCIAS/SESIONES_CLASE en el esquema; sin puerto ni endpoint | Definir registro académico y alternativa sin biometría; permisos, horario/zona, duplicados y auditoría; casos de uso y pruebas independientes de reconocimiento facial |

La base vacía no permite probar accesos cruzados con personas reales. Cualquier fixture posterior se prepara en un entorno de ensayo autorizado; no se inserta en la base de Jesús para pasar esta prueba inicial. No se implementan CRUD o controles sin un contrato definido. Las escrituras necesitarán permisos específicos, transacciones y pruebas; no se añaden permisos DML por anticipado.

Biometría, EmoScan, ML, DL y chatbot permanecen sin activarse. Necesitan, según el módulo, consentimiento y alternativa, retención/borrado, control de acceso a datos sensibles, validación de modelos y pruebas de seguridad/aislamiento. Esta entrega no modifica `ml/`, `dl/`, `web/` ni `android/`, ni contratos/API de otros integrantes.

## Verificación efectivamente realizada

Entorno: Eclipse Temurin JDK 21.0.13 y Maven Wrapper 3.9.16. No se cambian versiones del proyecto.

| Comando | Resultado y alcance |
|---|---|
| `mvnw.cmd -B -o -pl backend -am verify` | BUILD SUCCESS: compila y empaqueta backend y dependencias; 26 pruebas locales aprobadas, cero fallos/errores/omitidas |
| `mvnw.cmd -B -o -pl backend -am -Poracle-readonly-it verify`, eliminando ORACLE_RUN_READ_ONLY_CHECKS solo del proceso de comprobación | Verificación final BUILD SUCCESS: vuelve a ejecutar las locales; las cuatro pruebas Oracle se omiten antes de crear el contexto Oracle. Esto comprueba el bloqueo de ejecución accidental, no una conexión exitosa |
| `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verify-structure.ps1` | 1.143 controles de metadatos y 20 controles de estructura aprobados; no ejecuta un motor SQL |

Distribución de las 26 pruebas: contracts 2, domain 6, oracle-adapter 14 (cinco JDBC y nueve de transporte/configuración), backend 4. Application no tiene pruebas propias. Los controles nuevos cubren truststore válido/vacío/ausente, secreto incorrecto, tipo no admitido y claves rechazadas; las fronteras HTTP comprueban las rutas de los módulos solicitados.

El primer intento de iniciar Maven Wrapper dentro del aislamiento falló antes de compilar; se ejecutó de nuevo fuera del aislamiento mediante la aprobación de herramienta y funcionó. No se oculta ese intento ni se atribuye a una falla del código. La salida del ensayo inicial de bloqueo está en `.runtime/oracle-v2/connection-guard-verify.log` y la verificación final en `.runtime/oracle-v2/connection-final-verify.log`, ignorados por Git; los informes Maven están en `target/` de cada módulo.

No se ha realizado autenticación Oracle, handshake TCPS, lectura real de tablas ni validación de permisos en la computadora de Jesús. Las cuatro pruebas de integración están pendientes, no aprobadas. Tampoco se ha ejecutado SQL remoto, DDL/DML, carga de usuarios, entrenamiento, pruebas de Vaadin/Android, commit, push, merge o Pull Request.

## Requisitos pendientes para conectar de verdad

Jesús debe confirmar sistema operativo/Oracle Home, ruta privada, DNS/SAN, puerto TCPS y FREEPDB1 registrado; emitir/instalar el certificado y wallet con su cadena y ACL; provisionar CAMPUS_APP y auditar concesiones. Jakelin debe verificar la CA, crear su truststore fuera del repositorio, suministrar variables solo al proceso y ejecutar el perfil de integración explícito. La confianza efectiva y el rechazo de certificados/nombres incorrectos aún requieren ensayos reales. Un puerto abierto o `/api/v1/status` con HTTP 200 no sustituyen esas evidencias.

## Revisión para guardar los avances en Git: 2026-11-14

Con autorización para crear commits locales, se revisan los 40 archivos modificados/nuevos y se organizan en tres grupos: migración estructural (24), conexión JDBC y pruebas (9), documentación (7). No se usa `git add .`: cada grupo tiene una lista explícita, una revisión de `git diff --cached` y un análisis del contenido preparado antes de confirmar. La revisión inicial encontró el índice vacío y ningún cambio en ML, DL, Vaadin o Android. Los documentos anteriores conservan sus resultados y restricciones históricas; esta sección registra la comprobación actual.

`mvnw.cmd -B verify` completó **BUILD SUCCESS en el padre y los ocho módulos** con Java 21.0.13 y Maven 3.9.16: contracts 2, domain 6, oracle-adapter 14, ML 3 y backend 4, **29 pruebas aprobadas, cero fallos, errores u omisiones**. Application, DL y web no tienen pruebas propias. La compilación de ML/DL/web solo produce artefactos ignorados: no cambia sus fuentes ni activa modelos. Android no forma parte de este reactor y no se ejecutó. El perfil Oracle real no se activa en la verificación ordinaria.

El primer intento del wrapper dentro del aislamiento volvió a fallar antes de compilar; la ejecución autorizada fuera del aislamiento completó la verificación. El registro completo está fuera del contenido versionado, en `.runtime/oracle-v2/git-review-maven-approved.log`.

El verificador estructural volvió a aprobar **1.143 controles de metadatos y 20 de estructura**. Se mejoró su recorrido para omitir cachés/directorios de compilación antes de descender, sin retirar controles; también reconoce las extensiones de claves excluidas por `.gitignore`. La regeneración de SQL se realiza en una carpeta temporal y compara hashes/contenido, sin sobrescribir la migración ni conectarse a Oracle.

La revisión de los archivos publicables busca claves privadas, tokens conocidos, JWT, credenciales incrustadas, contraseñas SQL/literales, hashes de contraseñas, correos y rutas personales innecesarias; se repite sobre el índice de cada commit. Las cadenas no utilizables de pruebas negativas y la contraseña pública del almacén estándar de certificados del JDK se revisan como fixtures, no como credenciales de aplicación. Los CSV contienen exclusivamente metadatos. El análisis por patrones y la revisión manual no constituyen una garantía absoluta frente a cualquier formato de secreto.

`.gitignore` mantiene fuera `.env`, secretos y credenciales, wallets/truststores/claves, volcados, registros, cachés y artefactos de compilación. Se amplían las extensiones de claves y se excluyen `.aws/`, `.ssh/` y `.campus-private/`. Las comprobaciones usan nombres de archivo simulados; no se crean credenciales para probar las exclusiones. Los informes de auditoría locales permanecen en `.runtime/`.

Quedan pendientes la publicación autorizada de la rama y la integración/revisión del equipo, además de TCPS y las cuatro pruebas reales contra Oracle. Los commits locales no acreditan conectividad. No se ejecutan push, merge, Pull Request ni cambios en otras ramas.

## Preparación previa: Tailscale compartido y vista restringida, 2026-11-14

El equipo informa Tailscale instalado y conectado en WS-JCULLAMPE (`100.64.190.16`) y DESKTOP-V4ER0TT (`100.127.27.32`), pertenecientes a tailnets diferentes. TCP/2484 está acordado y libre, sin listener configurado. No se ha comprobado Share, DNS, ruta ni Oracle. Siguen pendientes la identidad exacta de la cuenta que aceptará y el FQDN completo del servidor. No se obtienen otros datos de redes o dispositivos corporativos.

La guía nueva enlaza la documentación oficial vigente de Tailscale. El [fragmento JSON](../database/oracle/network/tailscale-course-access.template.json) propone un solo grant por identidad hacia la IPv4 de Jesús, TCP/2484; no contiene correos inventados y no puede aplicarse con el marcador pendiente. Incluye pruebas de aceptación de ese puerto y rechazo de otros puertos representativos y UDP/2484. Las comprobaciones locales validan JSON e intención; solo la consola con la identidad real y la política completa podrá acreditar su validez en Tailscale. Los grants y las ACL se acumulan: Jesús debe revisar reglas amplias antes de compartir. El firewall de Jesús limitará además el origen a la IP de WS-JCULLAMPE porque el Share al usuario puede incluir otros dispositivos de esa identidad. No se añade entrada a PRODAC ni rutas, Exit Nodes o Funnel.

El JDBC y las pruebas ya usan la vista de solo ID/ROL/ESTADO. `047` valida además su definición directa, para rechazar expresiones sensibles presentadas bajo alias permitidos. Los scripts son preparación local: CAMPUS_APP y la vista no se han creado desde aquí. Se conserva el inventario 38/273/30, excluyendo las columnas de la vista al contar columnas de tablas. OracleConfiguration conserva las validaciones de truststore/TCPS y DN matching; application-oracle.yml añade solo comentarios de la ruta privada. No se duplican componentes.

Comprobación de Java: JAVA_HOME señala a Temurin 21.0.13, mientras que el comando inicial de PATH resuelve Java 8. Anteponer `JAVA_HOME\bin` solo al proceso permite ejecutar java y javac 21.0.13. La comparación de las variables persistentes User/Machine antes y después no mostró cambios. El manual usa comandos de terminal; no exige habilitar scripts, modificar políticas de ejecución ni reinstalar Java.

| Verificación local actual | Resultado real |
|---|---|
| `mvnw.cmd -B verify`, con Java 21 y Oracle opt-in deshabilitado solo en el proceso | BUILD SUCCESS en padre y ocho módulos; **30 pruebas**, cero fallos/errores/omitidas: contracts 2, domain 6, JDBC 6, transporte 9, ML 3, backend 4 |
| `mvnw.cmd -B -o -pl backend -am -Poracle-readonly-it verify`, sin ORACLE_RUN_READ_ONLY_CHECKS en el proceso | BUILD SUCCESS; 27 pruebas locales aprobadas y las **cuatro Oracle omitidas** antes de crear el contexto Oracle. Comprueba el bloqueo, no una conexión |
| `scripts/verify-structure.ps1` | **1.151 controles de metadatos, 44 de acceso a cursos, 11 de plantilla privada y 22 de estructura**, aprobados; sin motor SQL ni API Tailscale |
| Auditoría del contenido publicable | 124 archivos de texto revisados; cero hallazgos tras distinguir fixtures negativos no utilizables. Sin claves, wallets o identidades privadas nuevas |
| `git diff --check` y revisión de alcance | Sin errores de espacios; índice vacío; HEAD `70ee288`; rama i1/backend-oracle-integracion; sin cambios de fuente en ML, DL, web/Vaadin o Android |

El primer intento de Maven dentro del aislamiento falló al iniciar el wrapper (`NullArray`), antes de compilar. La ejecución aprobada fuera del aislamiento, con usuario habitual y sin elevación administrativa, pasó. Registros privados ignorados: `.runtime/oracle-v2/tailscale-preparation-maven.log`, `tailscale-preparation-maven-approved.log` y `tailscale-preparation-guard.log`. Maven genera artefactos ignorados y ejecuta pruebas locales; no activa modelos ni entrena. Los scripts opcionales SQL y la política Tailscale no se han ejecutado/aplicado. No hay modificaciones de firewall/red, instalación, reinicio, SQL remoto, commits o publicación en esta etapa. Los cambios de esta preparación permanecen sin confirmar para revisión.

El orden pendiente está en [la guía Tailscale](TAILSCALE_ORACLE_COMPARTIDO.md#6-orden-hasta-las-cuatro-pruebas-reales): identidad/FQDN y permisos, Share/política y firewall revisados, cuenta bloqueada y vista/concesiones, CA/SAN y respaldo/WALLET_ROOT/listener/reinicio planificado, auditoría/desbloqueo, Java 21 y truststore/variables privadas, y finalmente ensayo acordado. Deben ejecutarse las cuatro pruebas reales sin omisiones y verificarse el rechazo de CA y nombre incorrectos. Hasta entonces no hay evidencia de conexión JDBC real ni de autorización SQL efectiva; las funcionalidades académicas siguen inactivas.

## Revisión de publicación tras aceptar el Share: 2026-11-14

Esta sección actualiza el estado de las revisiones anteriores. Jakelin informa haber aceptado el Share. La lectura local de `tailscale status --json`, filtrada en memoria para mostrar solo Oracle y sin guardar la lista completa de peers, encontró Running, la IP local esperada, DESKTOP-V4ER0TT Online y la IP del servidor esperada. `Resolve-DnsName` para el FQDN recibido devolvió únicamente `100.127.27.32`. El nombre completo y el resultado filtrado se conservan en `.runtime/oracle-v2/oracle-endpoint.private.json`, fuera de Git; no se añaden identidades ni sufijos privados a los archivos publicables.

El primer intento de leer el canal local de Tailscale desde el aislamiento fue denegado. La repetición aprobada fuera del aislamiento con el usuario habitual permitió la lectura; no se solicitaron privilegios administrativos ni se cambió la configuración. No se ejecutó ping, Test-NetConnection, escaneo de puertos, SQL remoto ni conexión Oracle. TCP/2484 sigue cerrado según Jesús y no hay listener TCPS operativo: eso no contradice las comprobaciones de reconocimiento/DNS, que tampoco acreditan acceso TCP, TLS o JDBC.

Jesús informa que retiró la regla general, limita Jakelin a TCP/2484 y reserva todos los puertos a su propia identidad. El diseño es adecuado en principio; la política completa y sus permisos efectivos siguen **sin validar**. El formato de login GitHub está documentado oficialmente. Las dos pruebas de la copia privada `.runtime/oracle-v2/tailscale-tests-jakelin.private.json` usan el login suministrado y deben ejecutarse en Access controls con toda la política, incluida la regla administrativa: TCP/2484 aceptado, TCP/1521 y TCP/22 denegados, otras negativas TCP representativas y UDP/2484 denegado. No hay prueba positiva administrativa sin el login real de Jesús, ni afirmación de ausencia total de reglas amplias por estas muestras. La [guía](TAILSCALE_ORACLE_COMPARTIDO.md) especifica la inspección del JSON completo.

Se revisaron los **11 archivos modificados y nueve nuevos** sin descartar ninguno. El SQL opcional conserva el contrato de 38 tablas/273 columnas/30 IDENTITY y añade solo la vista; JdbcCourseQueries consulta sus tres columnas y mantiene filtros por actor. OracleConfiguration no necesita otro componente; el YAML solo cambia comentarios. El orden futuro de Jesús es inventario/respaldo antes de DDL, cuenta bloqueada, `045 → 046 → 047 → 050 → 055`, CA/certificado con SAN del FQDN confirmado, wallet y ventana/reinicio de WALLET_ROOT, listener TCPS privado, auditoría y desbloqueo final. Los manuales distinguen lo confirmado de lo pendiente y no indican volver a generar el Share o reinstalar tablas.

Validaciones repetidas durante esta revisión con Java/javac 21.0.13 seleccionados solo para el proceso:

- `mvnw.cmd -B verify`: BUILD SUCCESS en padre y ocho módulos; **30 pruebas locales aprobadas**, sin fallos/errores/omitidas. El intento inicial dentro del aislamiento falló al iniciar el wrapper; la repetición aprobada fuera de él pasó. Logs ignorados: `.runtime/oracle-v2/prepublication-maven.log` y `prepublication-maven-approved.log`.
- `mvnw.cmd -B -o -pl backend -am -Poracle-readonly-it verify`, sin ORACLE_RUN_READ_ONLY_CHECKS en el proceso: BUILD SUCCESS, **27 pruebas locales aprobadas y cuatro Oracle omitidas**. Log: `.runtime/oracle-v2/prepublication-guard.log`. Las cuatro pruebas JDBC reales continúan pendientes.
- Controles locales: **1.151 de metadatos, 44 de acceso a cursos, 11 de plantilla Tailscale y 22 de estructura**, aprobados. No ejecutan SQL ni el motor de políticas Tailscale.
- Auditoría del contenido publicable: **124 archivos de texto**, cero hallazgos tras revisar los fixtures negativos no utilizables. Se analiza de nuevo el índice de cada grupo antes de confirmar. `.gitignore` excluye secretos, wallets/truststores, claves, datos privados y los dos JSON locales de esta revisión. Las búsquedas por patrones y la revisión manual tienen los límites ya descritos; no se publica ningún archivo privado.

Con la autorización actual se organizan tres commits locales, por listas explícitas y revisión completa de `git diff --cached`, sin `git add .`: seguridad Oracle/JDBC (nueve archivos, `822d8bb`), plantilla/verificadores (tres archivos, `1f8ee43`) y manuales/comentarios de configuración (ocho archivos, incluida esta sección). No se reescriben los commits anteriores ni se modifica main, otras ramas o fuentes de ML, DL, Vaadin y Android. No hay push, merge, Pull Request ni acciones administrativas. La publicación en GitHub requiere una autorización posterior.
