# Preparación de conexión y módulos académicos

Actualizado: 2026-11-16. Rama: `i1/backend-oracle-integracion`. Jesús confirma 38 tablas, 273 columnas y 30 IDENTITY; CAMPUS_APP aún no existe y WALLET_ROOT está vacío. El último estado de datos informado fue cero registros; no se ha comprobado conexión desde Java. Se mantienen JDK 21, Spring Boot 4.1.2 y ojdbc11 23.26.4.0.0. Las secciones de verificación anteriores conservan su fecha y alcance histórico.

## Componentes revisados y preparados

`application.CourseQueries` conserva su puerto de lectura; `JdbcCourseQueries` usa exclusivamente seis vistas WITH READ ONLY: V_USUARIOS_CURSOS (ID/ROL/ESTADO), V_ESTUDIANTES_CURSOS y V_PROFESORES_CURSOS (ID/USUARIO_ID), V_CURSOS_LECTURA (ID/CODIGO/NOMBRE/ACTIVO), V_MATRICULAS_CURSOS (ESTUDIANTE_ID/CURSO_ID) y V_ASIGNACIONES_CURSOS (PROFESOR_ID/CURSO_ID). No consulta directamente tablas base. Se conserva la identidad parametrizada y el alcance por usuario activo, matrícula/asignación y rol; no se añade otro repositorio ni endpoint. Sus seis pruebas JDBC usan dobles y no acreditan por sí solas la ejecución del SQL ni la autorización efectiva en Oracle.

`OracleConfiguration` ya existía y se amplía con truststore Java explícito, cargado desde variables privadas. Rechaza URL sin TCPS, servicio distinto de FREEPDB1, parámetros de URL, credenciales vacías y propietario/SYS/SYSTEM. Valida archivo absoluto, tipo PKCS12/JKS, contraseña, al menos un certificado y ausencia de claves antes de abrir el pool. Fija DN matching, tiempos máximos de conexión/lectura y pool de hasta tres conexiones. No configura SQL de inicialización ni cambia la zona de sesión; la mínima observa SESSIONTIMEZONE sin exigir -05:00. Véase la [política temporal sin ALTER](ORACLE_26AI_INTEGRACION.md#zona-horaria-sin-alter-session). El flag JDBC readOnly no sustituye permisos de Oracle. No hay administrador de confianza permisivo ni se desactiva validación TLS.

El perfil Spring `oracle` es manual; el arranque normal carece de DataSource. No se ejecuta DDL/DML de arranque, Flyway o Liquibase. El estado HTTP no revela configuración Oracle y sigue en PREPARATION. Se conserva la seguridad que deniega todas las rutas salvo GET `/api/v1/status`, sin cuentas predeterminadas.

`OracleReadOnlyIT` usa un contexto Spring real y el mismo DataSource. Solo se descubre con el perfil Maven `oracle-readonly-it` y solo se habilita con `ORACLE_RUN_READ_ONLY_CHECKS=true`. Sus comprobaciones de sesión, metadatos, cursos vacíos y denegaciones están descritas en el manual de Jakelin. No necesita un usuario académico ficticio. La lectura limitada de V_CURSOS_LECTURA es diagnóstica; las reglas de `CourseQueries.visibleTo` todavía requieren una prueba con identidades autorizadas en un entorno de ensayo independiente.

`050_course_read_grants.sql` concede seis SELECT únicamente sobre las seis vistas restringidas. Las **38 tablas base**, incluidas USUARIOS, ESTUDIANTES, PROFESORES, CURSOS, MATRICULAS y ASIGNACIONES_PROFESOR, deben rechazar lectura directa en OracleReadOnlyIT. La prueba inspecciona VALID/READ_ONLY, columnas exactas y ausencia de PASSWORD_HASH y de los campos excluidos de perfiles/cursos/matrículas/asignaciones (ORA-00904), sin intentar DML. `045` exige cuenta, inventario, quince columnas necesarias y ausencia de permisos incompatibles; `046` verifica todas las vistas existentes antes del DDL y crea solo las faltantes desde seis sentencias literales; `047` valida el contrato de las seis; `055` audita los seis permisos. No hay OR REPLACE/FORCE ni REVOKE automático. Son etapas manuales excluidas del instalador. DDL/GRANT confirman implícitamente: un fallo puede dejar avances parciales; se conserva la cuenta bloqueada y el DBA revisa antes de repetir. Debe auditar también roles, ANY, privilegios de esquema y PUBLIC.

No se modifica el DDL generado de las 38 tablas, sus CSV, manifiesto, restricciones, IDENTITY ni datos. Se preparan seis vistas y permisos; 38/273 cuenta solo tablas, sin las quince columnas de metadatos de las vistas. Jesús confirmó que falta CREATE VIEW para MONITOR_IA_V2: su concesión directa por el DBA, sin ADMIN OPTION, sigue pendiente de revisión y respaldo. CAMPUS_APP solo necesita CREATE SESSION y los seis SELECT, sin roles/DDL/DML ni delegación. Las vistas limitan columnas, no filas; la autorización por persona permanece en la consulta y en la futura autenticación del servidor.

Manuales actuales: [Jesús](../MANUAL_CONEXION_JESUS.md), [Jakelin](../MANUAL_CONEXION_JAKELIN.md), [Share Tailscale entre tailnets](TAILSCALE_ORACLE_COMPARTIDO.md) y [TCPS con CA, respaldo y reinicio planificado](ORACLE_TCPS_LABORATORIO.md). El [informe anterior](ORACLE_26AI_INTEGRACION.md) conserva su alcance histórico.

## Alcance de las seis vistas

Revisión final de metadatos y SQL del 2026-11-16. Se compararon las referencias reales de JdbcCourseQueries con los CSV y 010_tables.sql: solo necesita cuatro columnas de cursos y dos de cada relación. Las seis proyecciones son directas y no alteran tipos, restricciones ni valores: ACTIVO conserva BOOLEAN, ID/claves NUMBER(10,0), CODIGO VARCHAR2(20 CHAR) y NOMBRE VARCHAR2(150 CHAR). El diagnóstico de cursos vacíos también usa V_CURSOS_LECTURA. La autorización por rol/actor de JdbcCourseQueries no cambió.

| Vista autorizada | Tabla base sin acceso directo | Únicas columnas expuestas, en orden | Columnas excluidas |
|---|---|---|---|
| V_USUARIOS_CURSOS | USUARIOS | ID, ROL, ESTADO | PASSWORD_HASH y las demás columnas de USUARIOS |
| V_ESTUDIANTES_CURSOS | ESTUDIANTES | ID, USUARIO_ID | CODIGO, CARRERA, CICLO, TELEFONO |
| V_PROFESORES_CURSOS | PROFESORES | ID, USUARIO_ID | ESPECIALIDAD, TELEFONO |
| V_CURSOS_LECTURA | CURSOS | ID, CODIGO, NOMBRE, ACTIVO | DESCRIPCION, PERIODO, CREADO_EN |
| V_MATRICULAS_CURSOS | MATRICULAS | ESTUDIANTE_ID, CURSO_ID | ID, MATRICULADO_POR, MATRICULADO_EN |
| V_ASIGNACIONES_CURSOS | ASIGNACIONES_PROFESOR | PROFESOR_ID, CURSO_ID | ID, ASIGNADO_POR, ASIGNADO_EN |

Los seis SELECT previstos son exclusivamente sobre esas vistas; no queda SELECT directo permitido sobre ninguna tabla base. 045 rechaza permisos directos antiguos sobre cualquiera de las seis tablas originales, sin revocarlos automáticamente. Las vistas todavía exponen todas sus filas: SQL restringido en JDBC no impide leer las filas concedidas si sus credenciales se usan directamente; el filtro por actor no es una política VPD en Oracle. La cuenta pertenece solo al backend, con rutas académicas aún cerradas. Las pruebas de autorización por persona y la validación efectiva de estas definiciones/permisos en Oracle continúan pendientes.

**Tailscale pendiente:** Jesús informa pruebas guardadas, pero la captura descrita no especifica protocolo. Falta recibir los resultados corregidos TCP/UDP y revisar el JSON completo y los permisos efectivos. Online/DNS no prueba aislamiento de puertos. Esta revisión no realiza nuevas consultas de red ni pruebas Oracle.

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

## Revisión previa de mínimo privilegio con tres vistas: 2026-11-16

Esta comprobación previa quedó sustituida por la entrega final de seis vistas registrada al final del documento. En esta etapa JdbcCourseQueries usaba V_ESTUDIANTES_CURSOS y V_PROFESORES_CURSOS, ambas con ID/USUARIO_ID, además de V_USUARIOS_CURSOS con ID/ROL/ESTADO. Los seis SELECT previstos se repartían entre tres tablas y tres vistas. El acceso directo a las tres tablas de usuarios/perfiles debía denegarse; las columnas sobrantes de las otras tres tablas estaban pendientes de minimizar.

El DBA debe revisar y respaldar antes de conceder CREATE VIEW directamente a MONITOR_IA_V2, sin ADMIN OPTION; Jesús confirmó que ese privilegio falta. CAMPUS_APP se prepara bloqueada, con CREATE SESSION y sin roles. Solo después, como propietario en FREEPDB1, se revisa cada resultado en el orden **045 → 046 → 047 → 050 → 055**, conservando también 001_assert_target.sql en la misma carpeta. 046 valida todas las vistas existentes antes de crear únicamente las faltantes; no reemplaza objetos. No se ejecutó ninguno de estos pasos contra Oracle.

| Verificación local del 2026-11-16 | Resultado real |
|---|---|
| Java y javac seleccionados solo para el proceso | Temurin 21.0.13; sin cambiar variables persistentes ni la instalación corporativa |
| `mvnw.cmd -B verify`, sin habilitar el opt-in Oracle | BUILD SUCCESS en el padre y ocho módulos; **30 pruebas locales aprobadas**, cero fallos, errores u omisiones |
| `mvnw.cmd -B -o -pl backend -am -Poracle-readonly-it verify`, sin ORACLE_RUN_READ_ONLY_CHECKS | BUILD SUCCESS; **27 pruebas locales aprobadas y cuatro pruebas Oracle omitidas** antes de crear el contexto Oracle |
| `scripts/verify-structure.ps1` | **1.151 controles de metadatos, 74 de seguridad de cursos, 11 de plantilla Tailscale y 22 de estructura**, aprobados |
| Regresiones negativas sobre copias privadas de los scripts | Seis mutaciones inseguras rechazadas por el motivo esperado: permisos directos a estudiantes/profesores, TELEFONO oculto bajo alias, vista escribible, recuento que incluye vistas y ausencia del control propietario/PDB |
| Auditoría del contenido publicable y `git diff --check` | 124 archivos de texto revisados; sin hallazgos de secretos tras reconocer los fixtures negativos existentes, y sin errores de espacios |

Las 30 pruebas se distribuyen en contracts 2, domain 6, oracle-adapter 15 (seis JDBC y nueve de transporte), ML 3 y backend 4. La compilación de los módulos del reactor no modifica sus fuentes ni activa modelos. Android no forma parte del reactor. El primer intento del wrapper dentro del aislamiento falló con NullArray antes de compilar; la repetición aprobada fuera del aislamiento, con el usuario habitual y sin elevación administrativa, pasó. Registros ignorados por Git: `.runtime/oracle-v2/profile-views-maven.log`, `profile-views-maven-approved.log`, `profile-views-guard.log` y `profile-views-content-audit.json`.

Los controles y las seis mutaciones son estáticos; no ejecutan un motor SQL. Se revisaron CREATE VIEW, WITH READ ONLY y los metadatos usados frente a la documentación oficial de Oracle 26ai; la compilación y ejecución efectiva de los scripts en Oracle siguen pendientes. Las cuatro pruebas JDBC reales también siguen pendientes. Las **pruebas de políticas Tailscale NO se han ejecutado**; los 11 controles locales de plantilla no acreditan la política desplegada ni el aislamiento de puertos. No se consultó la red en esta revisión.

Los 16 archivos modificados permanecen sin preparar en el índice, sin commits ni publicación de esta revisión. Se conserva HEAD b17a676 y no se modifican main, ML, DL, Vaadin o Android. No hubo SQL remoto, DDL/DML, cambios de certificados, wallet, firewall o Tailscale, ni reinicios. Los resultados locales no autorizan la ejecución de los scripts: Jesús debe revisarlos antes de crear la cuenta o conceder permisos.

## Entrega final con seis vistas: 2026-11-16

Esta entrega sustituye el alcance de tres vistas de la revisión previa. Se completó la minimización de columnas de la consulta de cursos mediante las seis vistas del inventario actual. JdbcCourseQueries y el diagnóstico de cursos vacíos usan únicamente esas vistas. 050 contiene exactamente seis GRANT SELECT sobre vistas, sin GRANT OPTION ni permisos directos sobre tablas. 045 y 055 tienen la misma lista permitida. OracleReadOnlyIT valida las seis vistas y prepara denegaciones sobre las 38 tablas base y SYS.USER$, además de todas las columnas excluidas de perfiles/cursos/matrículas/asignaciones y PASSWORD_HASH.

Se conserva 001_assert_target.sql sin cambios, así como el DDL de las 38 tablas, las 273 columnas, las 30 identidades, los CSV y el manifiesto. El orden futuro es respaldo/revisión, concesión directa de CREATE VIEW al propietario sin ADMIN OPTION por el DBA, creación de CAMPUS_APP bloqueada con CREATE SESSION, y **045 → 046 → 047 → 050 → 055** como MONITOR_IA_V2 en FREEPDB1. Si hay permisos antiguos, colisiones o vistas diferentes, se detiene para revisión, sin REVOKE, reemplazo ni reinstalación automática. El DBA debe auditar también privilegios efectivos por roles, PUBLIC, ANY y esquema antes de desbloquear.

| Verificación final | Resultado efectivo |
|---|---|
| Java / javac | Temurin 21.0.13, seleccionado solo para el proceso |
| `mvnw.cmd -B verify` | BUILD SUCCESS en padre y ocho módulos; 30 pruebas aprobadas, cero fallos, errores u omisiones |
| `mvnw.cmd -B -o -pl backend -am -Poracle-readonly-it verify`, sin habilitar ORACLE_RUN_READ_ONLY_CHECKS | BUILD SUCCESS; 27 locales aprobadas y cuatro Oracle omitidas, antes de abrir su contexto |
| `scripts/verify-structure.ps1` | 1.151 controles de metadatos, 106 de seguridad de cursos, 11 de plantilla Tailscale y 22 de estructura aprobados |
| Regresiones negativas estáticas | 18 mutaciones inseguras rechazadas por el motivo esperado: seis permisos directos, seis vistas escribibles, tres expresiones bajo alias, recuento con columnas de vistas, falta de guarda y auditoría permisiva; hashes del SQL original conservados |
| Auditoría y diff | 124 archivos de texto revisados sin hallazgos de secretos tras reconocer fixtures negativos existentes; `git diff --check` aprobado |

El primer intento del wrapper dentro del aislamiento falló con NullArray antes de compilar. La repetición aprobada fuera del aislamiento con el usuario habitual pasó; no hubo elevación administrativa ni cambios persistentes de Java/Windows. Los registros privados permanecen ignorados en `.runtime/oracle-v2/six-views-maven.log`, `six-views-maven-approved.log`, `six-views-guard.log`, `six-views-mutations.log` y `six-views-content-audit.json`. La compilación de ML/DL/web solo genera artefactos ignorados; no modifica sus fuentes ni activa funcionalidades. Android no forma parte del reactor.

La sintaxis y los tipos de las proyecciones se revisaron con el DDL existente y la [documentación oficial de CREATE VIEW de Oracle 26ai](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CREATE-VIEW.html); los controles de definición usan [USER_VIEWS/TEXT_VC/READ_ONLY](https://docs.oracle.com/en/database/oracle/oracle-database/26/refrn/ALL_VIEWS.html). No se ejecutó un motor SQL ni se validó la compilación de estos scripts en Oracle. Siguen pendientes las cuatro pruebas JDBC reales, TCPS y las pruebas de autorización por persona en un entorno autorizado. Jesús informa pruebas Tailscale guardadas sin protocolo explícito; se prepararon las dos correcciones con TCP y UDP separados en una copia privada ignorada. Faltan sus resultados y la revisión del JSON completo y los permisos efectivos; Online/DNS y los 11 controles estáticos no acreditan aislamiento de puertos. La [guía Tailscale](TAILSCALE_ORACLE_COMPARTIDO.md) explica cómo integrar solo las pruebas conservando las reglas administrativas. La plantilla versionada ya tenía ambos protocolos explícitos y no necesitó cambios.

La autorización de esta etapa permite organizar los 16 archivos pendientes en dos commits locales: nueve de SQL/JDBC/pruebas/verificador y siete de documentación. Se revisa el contenido exacto del índice y se repite su auditoría antes de cada commit, sin `git add .`. Se guardó previamente una copia privada de los 16 archivos para conservar el estado recibido. No se publica la rama, no se reescriben commits y no se modifica main. No hubo SQL remoto, creación de CAMPUS_APP, cambios de Oracle/Tailscale/certificados/firewall ni reinicios. Jesús debe revisar esta entrega antes de autorizar su ejecución local.
