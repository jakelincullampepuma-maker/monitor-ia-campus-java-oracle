# Preparación de conexión y módulos académicos

Fecha: 2026-11-13. Rama de trabajo: `i1/backend-oracle-integracion`. Se conservan los cambios locales anteriores. La instalación 38/273/30 y cero registros es información confirmada por el equipo, no una conexión verificada por esta entrega. Oracle 23.26.3.0.0 corresponde al producto 26ai Free informado. Se mantienen JDK 21, Spring Boot 4.1.2 y ojdbc11 23.26.4.0.0.

## Componentes revisados y preparados

`application.CourseQueries` ya define el puerto de lectura; `JdbcCourseQueries` ya lo implementa con parámetros, seis tablas cualificadas de MONITOR_IA_V2 y alcance por usuario activo, matrícula/asignación y rol. Se reutiliza sin añadir otro repositorio de cursos. Sus cinco pruebas JDBC usan dobles: no comprueban la gramática ni las decisiones de autorización en un servidor Oracle.

`OracleConfiguration` ya existía y se amplía con truststore Java explícito, cargado desde variables privadas. Rechaza URL sin TCPS, servicio distinto de FREEPDB1, parámetros de URL, credenciales vacías y propietario/SYS/SYSTEM. Valida archivo absoluto, tipo PKCS12/JKS, contraseña, al menos un certificado y ausencia de claves antes de abrir el pool. Fija DN matching, tiempos máximos de conexión/lectura, pool de hasta tres conexiones y zona de sesión -05:00. El flag JDBC readOnly no sustituye permisos de Oracle. No hay administrador de confianza permisivo ni se desactiva validación TLS.

El perfil Spring `oracle` es manual; el arranque normal carece de DataSource. No se ejecuta DDL/DML de arranque, Flyway o Liquibase. El estado HTTP no revela configuración Oracle y sigue en PREPARATION. Se conserva la seguridad que deniega todas las rutas salvo GET `/api/v1/status`, sin cuentas predeterminadas.

`OracleReadOnlyIT` usa un contexto Spring real y el mismo DataSource. Solo se descubre con el perfil Maven `oracle-readonly-it` y solo se habilita con `ORACLE_RUN_READ_ONLY_CHECKS=true`. Sus comprobaciones de sesión, metadatos, cursos vacíos y denegaciones están descritas en el manual de Jakelin. No necesita un usuario académico ficticio. La lectura directa limitada de cursos es diagnóstica; las reglas de `CourseQueries.visibleTo` todavía requieren una prueba con identidades autorizadas en un entorno de ensayo independiente.

`database/oracle/supabase-v2/050_course_read_grants.sql` ya prepara las seis concesiones; se conserva y no se ejecutó. No se repite el instalador ya aplicado ni se alteran tablas. La cuenta se provisiona manualmente dentro de FREEPDB1, separada del propietario, con CREATE SESSION y esos seis SELECT. Los permisos de USUARIOS incluyen campos sensibles; vistas restringidas y autorización probada son requisitos antes de producción. La auditoría considera privilegios de esquema propios de Oracle 26ai, roles y PUBLIC, además de permisos de objeto.

Manuales actuales: [Jesús](../MANUAL_CONEXION_JESUS.md) y [Jakelin](../MANUAL_CONEXION_JAKELIN.md). El [informe anterior](ORACLE_26AI_INTEGRACION.md) documenta la preparación de la estructura y conserva su alcance histórico.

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
