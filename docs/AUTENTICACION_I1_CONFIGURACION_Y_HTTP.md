# Autenticación I1: claves externas, frontera HTTP y almacenamiento compartido

Ampliación del 25/11: ya están preparados los adaptadores JDBC de los tres
puertos y el DataSource independiente opcional. Véase el [estado de integración](CIERRE_I1_INTEGRACION_PREPARADA.md).
Las secciones siguientes conservan la revisión del 23/11; ningún login se activa.

Actualización del 23 de noviembre de 2026 sobre el checkpoint offline de 145
pruebas. Se reutilizan LoginAcademic, los puertos de credenciales/estado/actor,
BCrypt, Rs256AcademicTokens y los servicios académicos existentes.
No se registran beans, controladores, filtros o propiedades que activen login.

## Implementado y disponible para composición explícita

| Componente | Comportamiento verificable offline |
| --- | --- |
| JwtSigningConfiguration | Exige issuer HTTPS, audience de la propuesta, TTL 300, kid válido y ruta absoluta; rechaza campos desconocidos y configuración incompleta |
| PrivateJwtKeyFile | Abre solo en lectura un archivo externo al repositorio protegido, con ruta real externa, sin enlace simbólico final y permisos privados |
| ExternalJwtKeyLoader | Lee un JWK Set privado acotado, rechaza JSON ambiguo, claves incorrectas o débiles y comprueba la pareja RSA antes de usarla |
| AcademicLoginHttpHandler | Aplica validación HTTP y JSON estricta y delega en la fachada/caso de uso existentes |
| SharedLoginAttemptStore | Seudonimiza los contadores con HMAC y exige una reserva atómica con caducidad al nuevo puerto de infraestructura |
| AcademicAuthenticationPreparation | Compone las dependencias explícitas; si falta el backend compartido o un puerto de identidad falla antes de cargar claves |

La aplicación normal sigue arrancando cerrada sin claves porque la autenticación
no está registrada. La preparación explícita sí falla si faltan configuración,
claves o dependencias: AcademicAuthConfigurationException conserva solo un
mensaje fijo, sin ruta, material, mensaje del proveedor ni causa original.

## Fuente externa de claves

La configuración se construye explícitamente con cinco nombres: issuer,
audience, lifetime-seconds, key-id y key-file. No hay valores productivos
predeterminados, lecturas automáticas del entorno ni claves generadas.
La propuesta actual exige audience monitor-campus-academic-api y TTL 300.
Modificar esos acuerdos requerirá revisar la propuesta y su validación.

El adaptador de archivo recibe también la raíz absoluta del repositorio a
proteger. Rechaza rutas relativas, archivos dentro de esa raíz, rutas reales
que terminen dentro de ella, enlaces finales, archivos inexistentes y sistemas
de archivos sin un mecanismo de permisos soportado. En POSIX exige lectura del
propietario y ningún permiso de grupo/otros. En Windows exige una ACL con lectura
del propietario y sin concesiones ALLOW a otros principales, incluidas entradas
heredadas. Una ACL vacía o ilegible se rechaza. No cambia permisos ni archivos.

La operación deberá aprovisionar una ubicación privada y administrada, con
directorios padre protegidos y preferiblemente un montaje de secretos de solo
lectura. La comprobación de ruta no reemplaza la protección de esos directorios,
de enlaces físicos o de cambios concurrentes del sistema de archivos.
Los tests de permisos crean únicamente archivos temporales sin secretos fuera
del repositorio; las claves efímeras se mantienen en memoria.

Formato admitido por este adaptador:

- Un objeto JSON con únicamente keys, una lista de entre 1 y 8 claves.
- Todas RSA, use sig, alg RS256 y kid local único de 1 a 64 caracteres seguros.
- Campos públicos exactos: kty, kid, alg, use, n, e.
- Una sola entrada privada, correspondiente al kid activo, añade d, p, q, dp,
  dq y qi. Las claves anteriores se conservan únicamente como públicas.
- RSA de al menos 3072 bits. Se rechazan metadatos remotos y campos adicionales.
- Máximo 65536 bytes, UTF-8 estricto, límites de profundidad/cadenas y rechazo
  de duplicados. No se descargan claves por jku, x5u o URLs.

Nimbus interpreta las claves y firma/verifica una prueba sin usuario ni sesión.
Se comprueban los parámetros CRT y también el exponente privado mediante una
segunda representación JCA: un proveedor puede usar CRT e ignorar un d inválido.
No se emite un JWT de usuario durante la carga. Los buffers propios se limpian,
pero no se promete borrar todas las representaciones inmutables de JVM/Nimbus.

Un JWK privado no está cifrado por su formato: debe provenir de un montaje
privado del gestor de secretos aprobado. No es un documento para enviar al
equipo, incluir en ZIP/Git, servir como JWKS público o mezclar con el truststore
TCPS. ExternalJwtKeySource permite otro adaptador de custodia aprobado sin
cambiar el caso de uso. No hay recarga automática ni descarga de dependencias;
la rotación y custodia de producción siguen pendientes de despliegue aprobado.

## Frontera HTTP de login

AcademicLoginHttpHandler no tiene anotación de controlador ni bean. Solo el
harness de test registra POST /api/v1/auth/login en MockMvc standalone.

El handler exige:

- POST y HTTPS reconocido por el contenedor; X-Forwarded-Proto por sí solo no
  satisface este requisito. Los proxies confiables deben configurarse aparte.
- Ausencia de query string y exactamente un Content-Type application/json,
  con charset UTF-8 opcional, sin compresión ni parámetros adicionales.
- Rechazo de Content-Length duplicado, ambiguo o incompatible con
  Transfer-Encoding; longitud real coherente si se declara.
- Máximo 4096 bytes, también sin Content-Length: lee como máximo 4097 antes de
  rechazar. Los límites temporales de lectura pertenecen al contenedor/proxy.
- UTF-8 y un único objeto JSON, sin campos duplicados, desconocidos, comentarios,
  comillas alternativas, coerciones de tipos o contenido posterior.
- identificador y password obligatorios; recordarme solo omitido o false.
  No se aceptan rol, userId ni identificadores académicos adicionales.

La validación de contraseña reutiliza LoginAcademic/PasswordInput: 1–72 bytes
UTF-8, sin NUL, Unicode mal formado, trim o truncamiento. El identificador
conserva su valor exacto; se corrigió su conteo a 3–50 puntos de código Unicode
para respetar el contrato JSON, en lugar de unidades UTF-16.

Errores de entrada: 400, 413 o 415, con detail fijo. Se conservan 401 uniforme
para rechazo académico, 429 con Retry-After y 503 para dependencias indisponibles.
La respuesta válida conserva los cuatro campos y no-store/no-cache propuestos.
El parser no modifica el ObjectMapper compartido; limpia sus buffers propios y
no conserva excepciones del deserializador ni imprime cuerpos.

La clave de origen la entrega un futuro adaptador de servidor confiable. El
handler no la toma de headers enviados por el cliente, JSON o query, ni la usa
como prueba de identidad. No hay login basado en cookies, autoalta ni refresh.

## Limitador: preparado, sin backend real

SharedLoginBudgetBackend es el puerto nuevo de infraestructura. Su única
operación debe comprobar e incrementar todos los contadores o ninguno, de forma
atómica y compartida entre instancias, con caducidad real y cardinalidad acotada.
No existe una implementación productiva ni un almacén local alternativo.

SharedLoginAttemptStore transforma origen/identificador/ventana en claves HMAC
con una clave externa de al menos 256 bits y namespace explícito. El backend
recibe contadores opacos, límites y expiración; no nombres de usuario o IP.
La clave HMAC no se genera en producción ni se obtiene del cliente.
Debe ser igual entre las instancias que comparten presupuestos y custodiarse
fuera del repositorio. Cambiar namespace o clave reinicia la correspondencia de
los contadores y exige una estrategia operativa, no una rotación automática.

Se verifica la expiración devuelta y se rechazan fallos, respuestas inválidas
o una reserva que terminó después de vencer su ventana. WindowedLoginAttemptGate
también rechaza ese último caso. No hay reintentos implícitos ni permiso por
defecto cuando el almacenamiento falla.

El doble de test demuestra la composición con una operación atómica concurrente
entre dos adaptadores. No acredita persistencia, TTL real, tolerancia a fallos
o atomicidad de un producto remoto. Antes de activar habrá que aprobar e
implementar ese backend, su transacción/script, autenticación de infraestructura,
timeouts, capacidad y política de origen confiable. Si se usa un clúster deberá
garantizar atomicidad de todos los contadores. Los límites siguen sin defaults
productivos. La ventana fija y los controles perimetrales requieren revisión.

## Conexión futura con CAMPUS_AUTH y revocación

La composición usa los puertos existentes, sin duplicar repositorios:

| Puerto | Responsabilidad del futuro adaptador aprobado |
| --- | --- |
| AcademicCredentials | Búsqueda exacta y única de credencial vinculada a USUARIOS.ID, hash BCrypt y estado inicial |
| CredentialStateQueries | Estado/bloqueo y versión actuales, sin cachear una autorización entre peticiones |
| AcademicActorQueries | El mismo usuario existente, activo y con rol académico vigente |

Las vistas V_CREDENCIALES_LOGIN, V_CREDENCIALES_ESTADO y V_USUARIOS_AUTH
siguen siendo propuestas, no objetos disponibles que este código dé por creados.
No se escribió SQL nuevo ni un adaptador JDBC basado en supuestos. CAMPUS_AUTH
no se configura ni se conecta; CAMPUS_APP conserva su separación y permisos.

AuthenticateAcademicToken conserva la comprobación por petición de versión,
estado y expiración, incluida la expiración durante la resolución de dependencias.
Una diferencia de versión se rechaza; una dependencia caída no concede acceso.
Esto no demuestra revocación inmediata real: faltan el adaptador Oracle, el
proceso aprobado que incremente versión y los ensayos de concurrencia/latencia.
Una petición puede haber superado su comprobación antes del cambio. No hay
revocación por jti, registro de sesiones ni refresh.

## Pendientes concretos para activación

1. Jesús/DBA e I1: revisar y aprobar SQL, tipos, unicidad, FK y significado
   de activo/bloqueado/versionado; ejecutar únicamente en ventana autorizada.
   Aprobar aprovisionamiento y cambios de contraseña/versión sin fallback legacy.
2. I1: implementar y probar los adaptadores de los tres puertos con el esquema
   finalmente aprobado, cuenta/pool CAMPUS_AUTH separado y TCPS preservado.
3. Operación/I1: aprobar custodia, formato/ACL/montaje de claves, issuer, relojes
   y rotación. No basta con poner una clave en una propiedad del proyecto.
4. I1/equipo: seleccionar e implementar el almacenamiento compartido y verificar
   atomicidad, TTL, timeouts, límites y origen confiable con ensayos reales.
5. Rose/Jesús/I1: aprobar contratos de login/cursos y almacenamiento seguro de
   tokens en Vaadin/Android; coordinar HTTPS, proxies, CSRF/CORS y expiración.
6. Autorizar por separado el registro de beans/filtro/controlador y la apertura
   de login/cursos; ensayar extremo a extremo, fallos y revocación antes de uso real.

Notas y asistencia conservan sus servicios internos y reglas; no se publican
endpoints ni consultas Oracle adicionales. Sus vistas/visibilidad aún requieren
aprobación antes de completar la integración académica.

## Archivos y validación

Quince archivos nuevos, con rutas relativas al repositorio:

~~~text
application/src/main/java/pe/monitorcampus/application/auth/SharedLoginBudgetBackend.java
backend/src/main/java/pe/monitorcampus/backend/security/AcademicAuthConfigurationException.java
backend/src/main/java/pe/monitorcampus/backend/security/AcademicAuthenticationPreparation.java
backend/src/main/java/pe/monitorcampus/backend/security/AcademicLoginHttpHandler.java
backend/src/main/java/pe/monitorcampus/backend/security/ExternalJwtKeyLoader.java
backend/src/main/java/pe/monitorcampus/backend/security/ExternalJwtKeySource.java
backend/src/main/java/pe/monitorcampus/backend/security/JwtSigningConfiguration.java
backend/src/main/java/pe/monitorcampus/backend/security/PrivateJwtKeyFile.java
backend/src/main/java/pe/monitorcampus/backend/security/SecretJson.java
backend/src/main/java/pe/monitorcampus/backend/security/SharedLoginAttemptStore.java
backend/src/test/java/pe/monitorcampus/backend/security/AcademicAuthenticationPreparationTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AcademicLoginHttpBoundaryTest.java
backend/src/test/java/pe/monitorcampus/backend/security/ExternalJwtConfigurationTest.java
backend/src/test/java/pe/monitorcampus/backend/security/SharedLoginAttemptStoreTest.java
docs/AUTENTICACION_I1_CONFIGURACION_Y_HTTP.md
~~~

Cinco modificados:

~~~text
application/src/main/java/pe/monitorcampus/application/auth/LoginAcademic.java
application/src/main/java/pe/monitorcampus/application/auth/WindowedLoginAttemptGate.java
backend/src/test/java/pe/monitorcampus/backend/BackendBoundaryTest.java
docs/AUTENTICACION_I1_IMPLEMENTACION_OFFLINE.md
scripts/review-checkpoint.ps1
~~~

La revisión de secretos añade detección de material JWK privado. No se cambian
dependencias ni contratos compartidos. Los auxiliares/informes locales de
compilación se conservan ignorados en .runtime.

BUILD SUCCESS con Java 21.0.13, Maven offline y perfil oracle-readonly-it
desactivado. El reactor completo terminó el 23/11/2026 a las 00:02:25 de Lima;
la comprobación de informes finalizó a las 00:02:27. Comando:

~~~powershell
.\mvnw.cmd -o -B -pl backend -am -P!oracle-readonly-it verify
~~~

| Módulo | Ejecutadas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 43 | 0 | 0 | 0 |
| oracle-adapter | 24 | 0 | 0 | 0 |
| backend | 81 | 0 | 0 | 0 |
| Total | 162 | 0 | 0 | 0 |

Se agregan 17 pruebas a las 145 previas, sin sumar repeticiones. Cubren:

- Seis: carga/configuración externa, permisos, ausencia de archivos de claves
  efímeras, rechazo de material ambiguo, débil o incoherente.
- Seis: HTTPS/JSON, entrada y límites reales/declarados, Unicode, headers/query,
  errores seguros y delegación al login BCrypt existente.
- Tres: claves opacas, fallo/caducidad del backend y concurrencia entre adaptadores.
- Dos: dependencias obligatorias y recorrido completo compuesto con puertos
  de test, incluyendo cambio de versión, inactividad e indisponibilidad.

El primer ensayo detectó un exponente incoherente aceptado al usar CRT; se
corrigió y las pruebas de configuración y el reactor final pasaron.
Las pruebas existentes de JWT vencido/manipulado, firma/algoritmo/emisor/
audiencia incorrectos y aislamiento académico se conservan aprobadas.
BackendBoundaryTest también exige ausencia de los nuevos beans y rutas cerradas.

Pasaron 873 controles de propuestas, 59 del diseño auth/SQL, 1151 de metadatos,
106 de acceso a cursos, 11 de plantillas privadas y 24 de estructura. Son
controles estáticos, no consultas Oracle. Los XML Surefire son nuevos y el
XML JDBC histórico de Failsafe permanece sin modificaciones.

No se ejecutan SQL ni JDBC ni se modifica la divergencia Git. Los ejemplos y
contratos SQL/API anteriores se conservan como propuestas para revisión.

La revisión heurística de 234 candidatos detectó cero hallazgos e índice vacío.
El JAR excluye clases/dependencias de test y archivos de claves; los logs nuevos
no muestran patrones de JWT, BCrypt, claves privadas o parámetros JWK privados.
Es una revisión local de candidatos y artefactos, no una certificación de todo
el historial o de antiguos registros privados ignorados.

La comparación con la instantánea inicial confirmó 101 archivos protegidos
intactos: contratos, SQL, adaptadores Oracle, dominio, clientes y configuraciones/
prueba JDBC protegidas. git diff --check pasó. /api/v1/status y la cadena
denyAll conservan su comportamiento.

La rama permanece i1/backend-oracle-integracion, HEAD 81fd49e, ahead 2 / behind 1,
sin fetch, sincronización, commit, push, merge ni rebase. Hay 63 archivos locales
pendientes contando las propuestas previas; esta etapa cambió 20 archivos
(15 nuevos y 5 modificados). No se preparó ningún archivo en el índice.
