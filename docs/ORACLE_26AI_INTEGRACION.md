# Preparación Oracle 26ai e integración Java

Fecha de verificación: **12 de noviembre de 2026**, America/Lima. Rama: `i1/backend-oracle-integracion`.

> Informe histórico de preparación de la estructura. El equipo confirmó después la instalación de las 38 tablas en Oracle de Jesús. Para el estado actual, los manuales de conexión y la verificación completa del 2026-11-14 consulta [PREPARACION_CONEXION_ORACLE.md](PREPARACION_CONEXION_ORACLE.md). No repitas el instalador en el esquema ya creado.

La entrega contiene el DDL de las 38 tablas de los dos CSV recibidos y un primer adaptador JDBC de lectura. No es una migración de registros ni una integración completa validada con Oracle. No se contactó a la computadora de Jesús ni a Supabase.

## Incompatibilidades y aprobaciones pendientes

Estas decisiones se identifican antes de habilitar funcionalidades o cambiar contratos compartidos. Se deja una propuesta concreta para revisión; no se ejecuta DDL ni se publica nada.

| Tema | Incompatibilidad comprobada | Qué debe revisarse/aprobarse antes de continuar |
|---|---|---|
| Modelo inicial frente a CSV | Coinciden nombres en usuarios, cursos, matrículas, evaluaciones y notas, pero sus columnas/PK/FK difieren. Cinco tablas iniciales no existen en los CSV: asignaciones_docentes, preferencias, consentimientos, recomendaciones y alertas. | Usar la propuesta de 38 tablas para la nueva instalación. Si MONITOR_IA_V2 ya contiene objetos, aprobar un plan específico; no hay adaptación automática ni borrado. Jesús aún desconoce el estado del esquema. |
| Identidad académica | estudiantes.id y profesores.id son perfiles distintos de usuarios.id. | Mantener las FK originales y revisar las futuras APIs de notas/asignaciones con I1/I4/I5. El adaptador interno ya resuelve usuario→perfil→curso sin cambiar DTO. |
| Integridad de notas | El prototipo añadía curso_id, version, PK compuesta y FK a matrícula. En el CSV notas tiene PK id, UNIQUE(evaluacion_id, estudiante_id) y no contiene curso_id ni version. | Aprobar control de matrícula, concurrencia y transacciones antes de escritura. No se inventaron columnas ni las restricciones más fuertes del prototipo. |
| Peso/estados | El origen admite peso cero, conserva TARDE y TARDANZA, y no exporta CHECK de rol/estado de usuario/nota. | Validar valores reales antes de fijar enums o normalizarlos. El filtro interno usa los valores actuales del contrato: activo/admin/profesor/estudiante. No se deducen valores de datos que no tenemos. |
| Propuesta Course | CourseQueries posee cuatro campos; OpenAPI Course propone además descripcion y periodo. | I1/I4/I5 deben aprobar completar DTO/API y su autorización antes de abrir el endpoint. No cambió el contrato existente. |
| IDENTITY de preferencia | chatbot_proactive_preferences.owner_id tiene nextval y FK a usuarios.id. | Se reproduce esa estructura; cualquier corrección del generador de IDs debe aprobarse y revisar datos antes de importar. |
| JSON | Las 13 columnas de origen son json textual de PostgreSQL. Se propone JSON nativo de Oracle. | Antes de importar, aprobar cómo tratar claves duplicadas, documentos grandes y necesidad de representación textual exacta. Si se necesita preservación textual, revisar CLOB con validación JSON antes de ejecutar el DDL. |
| Semántica de datos | Oracle VARCHAR2 convierte cadena vacía en NULL; now() no conserva el instante de inicio de transacción de PostgreSQL. Fechas infinitas no tienen equivalencia directa. | Aprobar reglas de carga y perfilar registros reales; no hay transformaciones silenciosas ni importador en esta entrega. |
| Privilegios y red | MONITOR_IA_V2 es propietario, no cuenta de ejecución. El backend exige TCPS y certificado válido. | Aprobar la cuenta de aplicación y permisos mínimos; configurar TCPS antes de conectar desde otra PC. La plantilla SELECT de usuarios expone sus columnas al usuario SQL: revisar vistas restringidas antes de producción. No se añadió excepción TCP. |
| Seguridad/IA | Los CSV no incluyen RLS, funciones, triggers ni políticas de retención. Crear tablas no activa consentimiento ni autoriza biometría. | Diseñar autenticación Java, controles por fila y pruebas negativas; acordar con I2/I3 los datos/modelos permitidos antes de habilitar IA, visión o tareas proactivas. |

El bytecode 17 de **contracts** se conserva porque Android depende de él. Backend, adaptador, application y domain continúan con Java 21 y Spring Boot 4.1.2. Subir contracts a release 21 afectaría al cliente compartido y no está incluido.

## Estructura SQL preparada

Entrada: [000_install.sql](../database/oracle/supabase-v2/000_install.sql). Instrucciones operativas: [manual de Jesús](../database/oracle/MANUAL_JESUS.md).

Se conservan nombres de tablas/columnas, orden, nulabilidad, precisión decimal, 38 PK, 19 UNIQUE, 11 CHECK y 65 FK. Los identificadores se emiten entre comillas en mayúsculas y se pueden consultar sin comillas con los nombres convencionales. No hay columnas UUID ni IDENTITY nativas en los CSV: los UUID proactivos son VARCHAR(36) sin generador de servidor. Las 30 expresiones nextval se convierten a IDENTITY BY DEFAULT, que permite IDs explícitos y rechaza NULL explícito donde el origen lo rechaza. Los parámetros/valores actuales de las secuencias no están en los CSV; se proponen inicio 1, incremento 1 y caché 100, pendientes de realineación al cargar datos. [Referencia CREATE TABLE de Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CREATE-TABLE.html).

| PostgreSQL | Columnas | Propuesta Oracle | Uso Java futuro |
|---|---:|---|---|
| integer | 95 | NUMBER(10,0), CHECK de rango de 32 bits | long para IDs / Integer nullable |
| bigint | 3 | NUMBER(19,0), CHECK de rango de 64 bits | Long |
| numeric(p,s) | 5 | NUMBER(p,s) conservando precisión/escala | BigDecimal |
| character varying(n) | 77 | VARCHAR2(n CHAR) | String |
| text | 12 | CLOB | String / Reader, con límites explícitos |
| boolean | 10 | BOOLEAN SQL nativo | boolean / Boolean nullable |
| json | 13 | JSON nativo | Codec JSON/JDBC por probar antes de uso |
| double precision | 7 | BINARY_DOUBLE | Double, revisar NaN/infinito en carga |
| bytea | 1 | BLOB | byte[] / stream, sin decodificar embeddings |
| date | 5 | DATE con CHECK de medianoche | LocalDate |
| time without time zone | 5 | INTERVAL DAY(1) TO SECOND(6), limitado de 0 a 24 h | Codec horario; LocalTime no representa 24:00 |
| timestamp without time zone | 28 | TIMESTAMP(6) | LocalDateTime |
| timestamp with time zone | 12 | TIMESTAMP(6) WITH TIME ZONE | OffsetDateTime |

Los 108 CHECK adicionales conservan rangos de 98 enteros, 5 fechas y 5 horas. Los cinco NUMBER decimales conservan los rangos derivados de precisión/escala. El CHECK original de peso permite 0; el de notas permite NULL y rango 0–20. No se agregan defaults a BOOLEAN, JSON, roles ni estados donde los CSV no los declaran. Los campos text llamados config_json/data_json/scores_json permanecen CLOB; su nombre no prueba una restricción JSON. [Tipos de datos de Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/Data-Types.html).

JSON nativo usa representación binaria y no acepta claves duplicadas; hay que revisar este punto con los datos originales antes de cargar. Su límite documentado es 32 MB. [JSON nativo](https://docs.oracle.com/en/database/oracle/oracle-database/26/adjsn/json-data-type.html), [tipos Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/Data-Types.html).

Las FK se añaden después de todas las tablas y PK/UNIQUE, sin ON DELETE CASCADE ni ON UPDATE inventados. Las definiciones originales no incluyen esas acciones. El generador verifica columnas, tipos y claves referenciadas, y calcula el orden padre-hijo. `usuarios.creado_por` es una autorreferencia; no hay ciclos entre tablas en estos metadatos. Se crean 47 índices adicionales para las FK que no están cubiertas por el prefijo de PK/UNIQUE. No se afirman índices secundarios, parciales o funcionales de Supabase que no aparezcan en los CSV.

El propietario/PDB se comprueban antes de cada etapa; crear tablas exige un esquema completamente vacío. Las etapas fallan ante el primer error, sin ignorar ORA-00955 ni sustituir objetos. Los dos scripts antiguos se bloquean al ejecutarlos en modo script y conservan su cuerpo solo como referencia histórica. DDL hace COMMIT implícito: la instrucción de salida con ROLLBACK no elimina objetos ya creados.

El manifiesto [manifest.json](../database/oracle/supabase-v2/manifest.json) contiene traducción por columna/restricción, hashes SHA-256 de los CSV originales, índices, identidades y orden de dependencias. La realineación opcional posterior a importación usa START WITH LIMIT VALUE, que bloquea la tabla y obtiene el máximo existente; no está en el instalador. [ALTER TABLE de Oracle](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/ALTER-TABLE.html).

Las reglas acotadas de `.gitattributes` conservan los bytes originales de esos dos CSV para sus hashes y fijan LF en los archivos auxiliares generados. El verificador compara el contenido del manifiesto tras interpretar JSON, para admitir las diferencias de formato entre PowerShell 5 y 7. Se probó con PowerShell 5 local; la ejecución en PowerShell 7/Linux sigue pendiente del CI.

## Inventario completo

| Tabla | Columnas | Restricciones de origen | FK |
|---|---:|---:|---:|
| `alembic_version` | 1 | 1 | 0 |
| `asignaciones_profesor` | 5 | 5 | 3 |
| `asistencias` | 9 | 5 | 2 |
| `auditoria` | 7 | 2 | 1 |
| `campus_datasets` | 9 | 3 | 2 |
| `campus_evaluacion_tema` | 3 | 3 | 2 |
| `campus_examen_autorizacion` | 7 | 4 | 2 |
| `campus_examen_consentimiento` | 5 | 3 | 2 |
| `campus_experimentos` | 13 | 4 | 2 |
| `campus_expresiones_sinteticas` | 4 | 4 | 1 |
| `campus_horarios` | 6 | 5 | 1 |
| `campus_incidencias` | 12 | 7 | 5 |
| `campus_materiales` | 11 | 4 | 3 |
| `campus_model_versions` | 12 | 5 | 2 |
| `campus_recomendacion_feedback` | 5 | 4 | 2 |
| `campus_resultados_inferencia` | 8 | 5 | 4 |
| `campus_temas` | 3 | 3 | 1 |
| `campus_transcripciones` | 8 | 2 | 1 |
| `chat_historial` | 5 | 2 | 1 |
| `chatbot_proactive_actions` | 19 | 6 | 4 |
| `chatbot_proactive_audit` | 5 | 3 | 2 |
| `chatbot_proactive_notifications` | 12 | 4 | 2 |
| `chatbot_proactive_preferences` | 4 | 2 | 1 |
| `chatbot_proactive_worker` | 2 | 1 | 0 |
| `consentimientos_emoscan_personal` | 5 | 2 | 1 |
| `consentimientos_expresiones` | 5 | 2 | 1 |
| `cursos` | 7 | 2 | 0 |
| `emoscan_historial` | 9 | 4 | 3 |
| `estudiantes` | 6 | 4 | 1 |
| `evaluaciones` | 7 | 4 | 2 |
| `matriculas` | 5 | 5 | 3 |
| `metricas_modelo` | 7 | 1 | 0 |
| `notas` | 7 | 6 | 3 |
| `predicciones` | 6 | 2 | 1 |
| `profesores` | 4 | 3 | 1 |
| `rostros` | 8 | 3 | 1 |
| `sesiones_clase` | 8 | 4 | 1 |
| `usuarios` | 14 | 4 | 1 |
| **Total** | **273** | **133** | **65** |

## Java: implementado y pendiente

| Módulo | Revisión y resultado |
|---|---|
| backend | Conserva API de preparación y denyAll para el resto. La prueba comprueba ausencia tanto de DataSource como de CourseQueries sin perfil oracle. No se añadió endpoint académico. |
| oracle-adapter | Nuevo JdbcCourseQueries implementa el puerto existente con NamedParameterJdbcTemplate, esquema cualificado MONITOR_IA_V2 y bind de identidad. OracleConfiguration publica el bean solo en perfil oracle, valida FREEPDB1/puerto y rechaza propietario/SYS/SYSTEM. No configura SQL de inicialización ni cambia la zona de sesión. Se mantiene TCPS y verificación de identidad del servidor. |
| application | CourseQueries ya proporciona el puerto y proyección de cuatro campos necesarios para esta lectura. No se cambiaron interfaces compartidas ni se creó un servicio de login ficticio. Futuros casos de uso deben recibir identidad autenticada del servidor y coordinar transacciones. |
| domain | AcademicAccess compara IDs de usuario; no puede recibir directamente estudiantes.id. Revisado, sin cambiar su contrato. Antes de implementar notas, el servicio debe resolver estudiante.usuario_id y asignación del curso. No existe ese servicio todavía. |
| contracts | CampusRole/login/status conservados; no se expone password_hash ni se cambia bytecode 17. La ampliación de Course/User/Grade necesita acuerdo de clientes. |

La consulta retorna cada curso visible una sola vez con EXISTS. Admin activo puede ver todos; profesor activo necesita asignación a su perfil; estudiante activo necesita matrícula a su perfil. Roles desconocidos/inactivos no cumplen el filtro SQL. Se conserva el indicador activo del curso, incluso si es false. Este comportamiento está implementado en SQL, **pero su corrección y permisos efectivos deben comprobarse en Oracle con usuarios cruzados**. El método recibe solo ID de usuario autenticado; no recibe un rol del cliente. Un ID válido pasado manualmente al adaptador no equivale a autenticación.

El mapper usa getBoolean para BOOLEAN SQL y parámetros preparados para la identidad; cierra recursos mediante Spring JDBC. Errores SQL se propagan como DataAccessException, sin devolver datos de muestra como si fueran reales. No se añadió ORM, JPA ni un repositorio genérico de CRUD. [JDBC de Spring](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html).

No hacen falta 38 entidades ORM para crear el esquema. La siguiente descomposición es un **plan de entidades, repositorios y servicios pendientes**, no clases ya implementadas:

| Familia / tablas | Entidades y repositorios propuestos | Servicios y controles necesarios |
|---|---|---|
| usuarios, estudiantes, profesores | UsuarioIdentidad, Estudiante, Profesor; UsuarioRepository y PerfilAcademicoRepository | Autenticación, bloqueo, hash verificado, resolución de IDs, sin campos de seguridad en DTO |
| cursos, asignaciones_profesor, matriculas, evaluaciones, notas | Curso, AsignacionProfesor, Matricula, Evaluacion, Nota; CourseQueries implementado, restantes repositorios pendientes | Lectura autorizada; escrituras transaccionales, inscripción y control de concurrencia |
| sesiones_clase, campus_horarios, campus_temas, campus_evaluacion_tema | SesionClase, Horario, Tema, EvaluacionTemaKey compuesta | Calendario, codecs de horas, solapamientos y alcance por curso |
| asistencias, auditoria | Asistencia, EventoAuditoria; repositorios independientes | Idempotencia sesión/usuario y auditoría mínima sin secretos |
| consentimientos_expresiones, consentimientos_emoscan_personal, campus_examen_autorizacion, campus_examen_consentimiento | Consentimientos separados, AutorizacionExamen y ConsentimientoExamenKey compuesta | Versiones, revisión, revocación y finalidades independientes |
| rostros, emoscan_historial, campus_expresiones_sinteticas, campus_incidencias | ReferenciaBiometrica, HistorialExpresion, ExpresionSintetica, Incidencia | Acceso sensible, retención y revisión humana; sin activación en esta entrega |
| campus_materiales, campus_recomendacion_feedback, campus_transcripciones | Material, Feedback, Transcripcion | Acceso por propietario/curso, límites CLOB y codecs JSON |
| campus_datasets, campus_experimentos, campus_model_versions, campus_resultados_inferencia, metricas_modelo, predicciones | Dataset, Experimento, VersionModelo, ResultadoInferencia, Metrica, Prediccion | Contratos con I2/I3, procedencia y evaluación; sin entrenamiento/inferencia al arrancar |
| chat_historial, chatbot_proactive_actions, chatbot_proactive_audit, chatbot_proactive_notifications, chatbot_proactive_preferences, chatbot_proactive_worker | Mensaje y entidades proactivas con repositorios separados | Privacidad, ámbitos, deduplicación y planificación; worker pendiente y desactivado |
| alembic_version | Solo compatibilidad histórica del esquema | No ejecutar Alembic/Python ni usar su versión para migraciones Java |

La persistencia futura de JSON, BLOB, horarios de 24:00, NULL y tipos con zona requiere codecs y pruebas específicas. Mantener claves compuestas como value objects y separar puertos de aplicación de detalles JDBC. No se han inventado pantallas, reglas de pesos, activaciones ni modelos de datos adicionales.

## Zona horaria sin ALTER SESSION

La rama de integración retira `connectionInitSql = ALTER SESSION SET TIME_ZONE = '-05:00'`. No introduce un setter Oracle, `ORA_SDTZ`, un logon trigger ni cambios de zona global de JVM como sustitución. La mínima conserva la lectura de SESSIONTIMEZONE, que Oracle puede devolver como offset o región; exige un valor disponible, no una zona fija. No se asume que SESSIONTIMEZONE coincida con DBTIMEZONE o con Lima. [Referencia SESSIONTIMEZONE](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/SESSIONTIMEZONE.html).

Implicaciones para futuras lecturas, sin cambiar los tipos o datos reales:

| Tipo Oracle | Tratamiento y límite |
|---|---|
| DATE / TIMESTAMP | No contienen zona; DATE también puede contener hora. No inferir un instante UTC ni aplicar -05:00 automáticamente. Usar la semántica de fecha/hora local acordada; LocalDate solo cuando la columna realmente representa una fecha sin hora. |
| TIMESTAMP WITH TIME ZONE | Conservar el offset con OffsetDateTime; convertir a Instant solo cuando el contrato representa un instante. La proyección auth propuesta BLOQUEADA_HASTA ya utiliza esa lectura; no se valida su existencia aquí. |
| TIMESTAMP WITH LOCAL TIME ZONE | Oracle lo normaliza a la zona de base y lo devuelve según la zona de sesión. No habilitar un nuevo lector de este tipo bajo la restricción actual sin revisar su política y ensayarlo expresamente. |

Las diferencias de tipos proceden de la [referencia oficial de tipos](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/Data-Types.html). Para TIMESTAMP WITH LOCAL TIME ZONE, la [guía JDBC](https://docs.oracle.com/en/database/oracle/oracle-database/26/jjdbc/Oracle-extensions.html) indica inicializar `OracleConnection.setSessionTimeZone` antes de leerlo: ese método cambia la sesión y **no está autorizado como alternativa**. CURRENT_TIMESTAMP/LOCALTIMESTAMP dependen de la zona de sesión; no usarlos como prueba de que la sesión está en Lima. [CURRENT_TIMESTAMP](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/CURRENT_TIMESTAMP.html).

Los cursos actuales solo proyectan ID, CODIGO, NOMBRE y ACTIVO; la mínima lee identidad y transporte. Ninguno necesita conversiones temporales. La prueba offline inicia Hikari contra H2 en memoria con conexiones que rechazan creación de statements: comprueba que arranque y préstamo no soliciten SQL de inicialización. No acredita el tráfico interno del driver Oracle al autenticar; eso requiere el ensayo real autorizado. Los controles TCPS, DN matching, truststore, tiempos de espera y permisos permanecen iguales. No se habilitan rutas ni autenticación productivas.

## Verificación real de esta entrega

**Maven: BUILD SUCCESS en padre y ocho módulos**, JDK Microsoft 21.0.13 y Maven Wrapper 3.9.16, sin cambiar Java 8 ni PATH persistente del sistema. Spring Boot continúa en 4.1.2. Comando local con caché y JDK ya disponibles:

```powershell
$env:JAVA_HOME = 'C:\ruta\al\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:SPRING_PROFILES_ACTIVE = 'preparation'
.\mvnw.cmd -B verify
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verify-structure.ps1
```

La ejecución verificada utilizó además `-o` y `-Dmaven.repo.local=RUTA_CACHE_LOCAL` con una caché temporal existente. Un primer intento offline detectó una dependencia Vaadin ausente; el intento con red la resolvió. Los siguientes errores AccessDeniedException al cerrar JAR desde javac se resolvieron repitiendo Maven fuera del sandbox con autorización. No se cambió código de Vaadin para resolverlos. El resultado final tiene código de salida 0; no se ocultan los intentos fallidos. Registro local ignorado: `.runtime/oracle-v2/verify-approved.log`.

| Módulo | JUnit ejecutadas | Fallos / errores / omitidas |
|---|---:|---|
| contracts | 2 | 0 / 0 / 0 |
| domain | 6 | 0 / 0 / 0 |
| application | 0 | Sin pruebas propias |
| oracle-adapter | 11 | 0 / 0 / 0 |
| ml | 3 | 0 / 0 / 0 |
| dl | 0 | Sin pruebas propias |
| backend | 4 | 0 / 0 / 0 |
| web | 0 | Sin pruebas propias |
| **Total** | **26** | **0 / 0 / 0** |

Hay ocho pruebas nuevas: cinco de JDBC con dobles JDK y tres de transporte/configuración. Comprueban bind, mapeo BOOLEAN, resultados vacíos, recurso liberado ante errores, identidad inválida antes de obtener conexión y rechazo de configuraciones inseguras. Los dobles no ejecutan un motor SQL; las aserciones sobre SQL no acreditan autorización efectiva en Oracle. El backend vuelve a probar que no hay base ni puerto JDBC en el arranque normal.

La comprobación PowerShell ejecuta **1.143 controles de metadatos offline**, incluyendo cobertura de tablas/columnas, nulabilidad/defaults, nombres de restricciones, FK de origen, hashes y regeneración reproducible; también rechaza un default desconocido sin producir SQL. Son controles estáticos, no 1.143 pruebas de integración ni una validación de gramática Oracle. El verificador estructural del repositorio también los invoca.

No se ejecutaron DDL/DML, autenticación, TCPS, roles de Oracle, lectura de cursos con Oracle, navegador, pruebas de Android, ML/DL ni empaquetado Vaadin de producción en esta tarea. Se compiló web en el reactor; eso no sustituye esas pruebas. Los informes anteriores de VERIFICACION.md conservan su fecha y alcance histórico.

## Pasos para conectar y continuar

1. Jesús ejecuta solo el inventario de lectura y confirma si el esquema está vacío, producto, charset y cuota.
2. Revisar las decisiones pendientes de la primera tabla; si hay objetos existentes, diseñar la coexistencia sin borrarlos. Revisar JSON nativo antes de instalar si la preservación textual es requisito.
3. Aplicar el instalador manualmente en el destino aprobado; guardar evidencia de sus conteos/validación. No permitir que CI o Spring ejecute DDL.
4. Configurar TCPS, host/certificado, truststore y cuenta de ejecución con SELECT revisado. No hay credenciales de ejemplo utilizables ni .env.
5. Planificar prueba Oracle aislada para BOOLEAN, CLOB/JSON/BLOB/fechas/horas, IDENTITY explícitos, FK, límites y errores. Comparar permisos con dos estudiantes/dos profesores, un admin y usuarios inactivos/desconocidos; verificar datos cruzados denegados.
6. Implementar autenticación y resolver los contratos con I4/I5 antes de exponer cursos/notas. Aprobar transacciones y concurrencia antes de escrituras. Coordinar familias ML/DL con I2/I3 sin editar sus módulos.
7. Cuando existan exportaciones de registros autorizadas, preparar ETL Java, carga por dependencias, recuentos, controles de calidad y realineación de IDENTITY; no están disponibles en estos CSV.

Solo se modificaron archivos de la rama de trabajo local. No se ejecutaron push, merge, Pull Request ni commit, ni cambios en main u otras ramas. Los directorios de ML, DL, Vaadin, Android y los contratos/API compartidos se conservaron.

La denominación Oracle 26ai usa numeración 23.26.x; el guard comprueba como mínimo soporte 23+ y el operador debe confirmar el producto real. [Referencia oficial de versiones Oracle](https://www.oracle.com/database/technologies/instant-client/precompiler-downloads.html).
