# Autenticación académica propia para revisión

Esta entrega diseña autenticación con Spring Security, BCrypt en una nueva
CREDENCIALES_ACADEMICAS vinculada a USUARIOS.ID, una cuenta Oracle independiente
y JWT firmado sin tabla de sesiones inicial. Esos son los acuerdos comunicados
por Jesús. Los contratos y SQL siguen propuestos: no hay login, claves JWT,
usuarios nuevos ni consultas Oracle ejecutados por esta entrega.

Actualización 25/11/2026: ya existe implementación offline de BCrypt/JWT,
sin beans de autenticación productiva ni apertura de rutas. La evidencia y
los seis bloqueos están en [revisión técnica](REVISION_SEIS_BLOQUEOS_I1.md).
Las validaciones históricas de esta propuesta no equivalen a aprobación DBA.

## Identificador y fuente de credenciales

La propuesta reutiliza USUARIOS.USERNAME como identificador exacto. El esquema
versionado ya lo define con 50 caracteres y UNIQUE. No se duplica en la tabla
de credenciales ni se deduce una identidad de nombres, email o headers.
El equipo debe ratificar USERNAME frente a otras opciones antes de implementar.
La solicitud propuesta hereda el mínimo de tres caracteres del contrato previo
y reduce el máximo a 50. Jesús debe comprobar si existen USERNAME de uno o dos
caracteres; si los hay, revisar el esquema nuevo antes de aprobar, sin cambiar
automáticamente usuarios. Los tipos, semántica CHAR y unicidad del esquema
versionado son candidatos: deben contrastarse con metadatos reales.
No se recorta, cambia de mayúsculas ni normaliza: la consulta usa comparación
binaria con parámetros y deniega resultados ambiguos.

La PK USUARIO_ID de CREDENCIALES_ACADEMICAS es también FK a
MONITOR_IA_V2.USUARIOS.ID, sin borrado en cascada: una credencial por usuario
existente. No hay autoalta, segundo identificador, duplicación de roles ni
registro desde el cliente. Un ID recibido en JSON no sustituye la contraseña.

Se propone que la nueva tabla sea la única fuente del nuevo login. El
PASSWORD_HASH de USUARIOS permanece intacto: sin lectura, fallback, copia,
sincronización, actualización ni migración automática. Antes de activar,
Jesús y el equipo deben confirmar esta fuente única y revisar si algún sistema
anterior sigue autenticando con ese campo. No se mantienen dos verificaciones
alternativas dentro del nuevo backend.

El DDL versionado declara USUARIOS.PASSWORD_HASH NOT NULL. La nueva tabla no
resuelve esa obligación para futuras altas. Hasta acordar con el equipo y DBA
la transición y retirar consumidores antiguos, el alta de usuarios queda
bloqueada: no generar hashes ficticios, copiar contraseñas, sincronizar dos
fuentes ni alterar la columna real para sortearla. Las filas existentes no se
modifican. La política de transición requiere aprobación separada.

USUARIOS también contiene INTENTOS_FALLIDOS, BLOQUEADO_HASTA y ULTIMO_LOGIN.
No se escriben ni se interpretan silenciosamente como parte del nuevo mecanismo.
Jesús debe confirmar si el bloqueo anterior sigue siendo una restricción global.
Si lo es, se necesitará una proyección y semántica temporal aprobadas para
respetarlo antes de activar, sin borrar bloqueos ni ignorarlos por conveniencia.
La propuesta actual separa bloqueo de credencial y ESTADO académico; no afirma
que esa separación ya esté aprobada para consumidores anteriores.

## Propietario y separación de cuentas

| Componente propuesto | Función y permisos |
| --- | --- |
| MONITOR_IA_V2 | Conserva las 38 tablas; nueva proyección V_USUARIOS_AUTH con ID, USERNAME, ROL y ESTADO, sin PASSWORD_HASH |
| MONITOR_AUTH_OWNER | Propietario schema-only de una tabla y dos vistas; sin contraseña ni CREATE SESSION. REFERENCES limitado a USUARIOS.ID para la FK |
| CAMPUS_AUTH | Cuenta técnica del backend: CREATE SESSION y SELECT en tres vistas específicas. Sin DML, DDL, roles, ANY, privilegios de esquema ni GRANT OPTION |
| CAMPUS_APP | Conserva exclusivamente su alcance académico actual y seis vistas; sin acceso a credenciales ni nuevas concesiones |
| DBA autorizado | Aprovisionamiento, bloqueo, cambio de credenciales y despliegue mediante procedimientos privados revisados; sus privilegios nunca se transfieren al runtime |

V_CREDENCIALES_LOGIN permite al componente de login recuperar el hash.
V_CREDENCIALES_ESTADO excluye ese hash y sirve para revalidar tokens.
V_USUARIOS_AUTH pertenece al dueño de USUARIOS; no se crea una vista cross-schema
con necesidad de delegar SELECT WITH GRANT OPTION. Todas son WITH READ ONLY.
La cuenta de autenticación no obtiene SELECT sobre tablas base.

El SQL propone USERS y cuota de 10 MB para el propietario; Jesús debe aprobar
tablespace, cuota, perfiles y nombres. CAMPUS_AUTH nace NO AUTHENTICATION y
ACCOUNT LOCK: no es utilizable. El DBA deberá preparar después un procedimiento
privado para asignar su secreto técnico y activarla. No se incluyen contraseñas
reales, de ejemplo ni comandos con literales de contraseña.

## Campos propuestos de CREDENCIALES_ACADEMICAS

| Campo | Tipo | Justificación |
| --- | --- | --- |
| USUARIO_ID | NUMBER(10,0), PK y FK | Coincide con el ID versionado; positivo y hasta 2147483647 |
| PASSWORD_BCRYPT | VARCHAR2(60 BYTE) | BCrypt crudo con salt y coste embebidos; no contraseña ni cifrado reversible |
| HABILITADA | NUMBER(1,0), 0 o 1, default 0 | Nueva credencial permanece deshabilitada hasta aprobar el aprovisionamiento |
| VERSION_CREDENCIAL | NUMBER(10,0), default 1 | Invalida conjuntamente los tokens del usuario al cambiar credenciales o bloquear |
| BLOQUEADA_HASTA | TIMESTAMP(6) WITH TIME ZONE, nullable | Bloqueo administrativo temporal; no se confunde con una sesión |
| CREADA_EN | TIMESTAMP(6) WITH TIME ZONE | Fecha inicial UTC equivalente, conservando zona |
| ACTUALIZADA_EN | TIMESTAMP(6) WITH TIME ZONE | Control de cambios administrativos |
| PASSWORD_CAMBIADA_EN | TIMESTAMP(6) WITH TIME ZONE | Fecha del último cambio de contraseña |

No hay contador automático de intentos, token de recuperación, refresh_token
ni tabla de sesiones. Los cambios administrativos deben actualizar tiempos y
aumentar VERSION_CREDENCIAL de forma atómica. Las fechas no se actualizan solas:
no se propone un trigger. Antes de llegar al máximo de versión se debe detener
y revisar; jamás volver a una versión anterior ni reutilizar IDs borrados.

## BCrypt y aprovisionamiento

Propuesta a aprobar: BCrypt versión 2b, coste inicial 12, permitiendo futuros
costes 13 y 14 después de medir rendimiento. La columna exige 60 bytes y formato
compatible. El adaptador offline usa BCryptPasswordEncoder explícito, versión
$2B y coste 12; el almacenamiento no lleva
prefijo {bcrypt}. Usar el DelegatingPasswordEncoder por defecto sin adaptar ese
formato sería incompatible. No se registra como bean ni se habilita login.
Las pruebas generan y verifican hashes reales en memoria y contrastan el
patrón del CHECK propuesto; no prueban su ejecución en Oracle.

Spring recomienda ajustar el coste según el hardware. BCrypt tiene un límite
de entrada de 72 bytes; la validación debe contar UTF-8, no solo caracteres.
Véanse [Spring Password Storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)
y [OWASP Password Storage](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#input-limits-of-bcrypt).

El login acepta 1 a 72 bytes para comprobar exactamente lo introducido; no
normaliza, recorta, transforma a minúsculas, trunca o prehashea. Rechaza NUL y
Unicode mal formado antes de codificar, sin sustituir caracteres silenciosamente.
LoginRequest.schema.json y su copia en OpenAPI declaran ahora maxLength 72,
x-max-utf8-bytes 72 y ninguna transformación. maxLength cuenta puntos de código,
no bytes: la validación autoritativa está en PasswordInput antes de BCrypt.
72 ASCII, 36 caracteres é o 18 emojis de cuatro bytes alcanzan el mismo límite.
Los DTO Java siguen siendo transporte, sin validación implícita de constructor.
La política de alta propuesta exige al menos 15 caracteres Unicode y como
máximo 72 bytes UTF-8, rechaza contraseñas comprometidas y no impone composición
arbitraria. El mínimo y el procedimiento deben aprobarse; no se aplica a datos
existentes mediante scripts.
No están implementados alta ni cambio de contraseña. El cálculo de hash
preparado usa el mismo PasswordInput; no constituye un flujo de aprovisionamiento.

El aprovisionamiento futuro requiere verificar presencialmente o por un canal
institucional aprobado que la persona corresponde a un USUARIOS.ID existente.
La persona elige su contraseña mediante entrada oculta en una herramienta
administrativa de confianza, o un flujo HTTPS dedicado que aún no existe.
La herramienta calcula BCrypt en memoria y entrega únicamente el hash mediante
binds a un procedimiento administrativo privado. Hash, usuario y contraseña no
se incorporan a SQL versionado, archivos, historial, Git, capturas ni logs.
El DBA habilita la fila tras verificar su vínculo y deja evidencia de la
operación sin material de autenticación.

No se distribuyen contraseñas compartidas o temporales reutilizables. Si el
equipo exige claves temporales o cambio obligatorio inicial, deberá aprobar
un flujo específico antes de aprovisionar: no se simula con el login.

## Flujo propuesto del login

1. HTTPS, JSON máximo 4096 bytes, campos exactos y sin duplicados. Solo
   identificador, password y recordarme omitido/false. No query parameters.
2. Limitar intentos por origen, identificador y presupuesto global antes del
   cálculo costoso. La política también cubre identificadores inexistentes.
   Sin rate limiter revisado no se habilita el login. Su almacenamiento se
   aprobará según despliegue; no se escribe en Oracle con CAMPUS_AUTH.
3. Buscar por USERNAME con binds usando la cuenta de autenticación. No registrar
   el DTO, hash o resultados. No hay fallback a USUARIOS.PASSWORD_HASH.
4. Comparar con PasswordEncoder. La ausencia de cuenta o su inhabilitación
   mantienen un coste de verificación comparable, usando una comprobación
   interna equivalente sin crear cuentas ficticias. No se promete tiempo
   constante del recorrido completo.
5. Exigir credencial habilitada, sin bloqueo vigente, usuario activo y rol
   estudiante/profesor. admin no recibe acceso académico por este contrato.
6. Releer estado y versión después del BCrypt; si cambiaron, denegar. Emitir
   solo después de verificar el estado actual y firmar correctamente.
7. Responder con access_token, token_type=bearer, expires_in y rol. Sin nombre,
   refresh_token ni secretos Oracle. Cache-Control: no-store y Pragma: no-cache.

401 usa el mismo detail propuesto: "Credenciales académicas no válidas." para
usuario ausente, contraseña errónea, cuenta bloqueada/deshabilitada, usuario
inactivo o rol no admitido. No se devuelve 404 de cuenta ni 423 diferenciador.
400, 413, 415, 429, 500 y 503 mantienen {detail} con mensajes fijos.
429 incorpora Retry-After; 503 nunca equivale a credenciales incorrectas.
Proteger también logs del proxy, trazas de bodies y cabeceras Authorization.

## JWT sin sesiones persistentes

Parámetros propuestos, todavía sin configuración productiva: RS256 con RSA de
al menos 3072 bits, validez máxima 300 segundos y tolerancia de reloj cero,
compatible con la política temporal estricta preparada. El dominio HTTPS del
issuer está pendiente. La audiencia candidata es monitor-campus-academic-api.
Las máquinas deben tener hora sincronizada.

Cabecera: alg fijo RS256, typ at+jwt y kid de un registro local de claves.
Claims: iss, aud, sub, iat, nbf, exp, jti, cred_ver y token_use=access.
sub es el USUARIOS.ID decimal canónico positivo obtenido después de autenticar,
nunca un ID de una petición. El token está firmado, no cifrado; no transporta
datos de perfil, hash o contraseña. rol de respuesta no es autoridad.

La validación verificará firma, algoritmo permitido, clave conocida, tipo de
token, issuer y audience exactos; requerirá todos los claims, nbf=iat,
exp-iat=300, vigencia actual y límites numéricos. Rechazará alg=none,
confusión HMAC/RSA, kid desconocido, tokens modificados o campos temporales
ausentes. No seguirá URLs jku/x5u del token. Las claves privadas se guardarán
fuera de Git y separadas del truststore Oracle; no se generan en esta entrega.
Una librería mantenida y los componentes oficiales Spring JWT harán la
verificación; no se implementará criptografía propia. Referencias:
[Spring JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
y [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725.html).

En cada petición, además de verificar JWT, CAMPUS_AUTH leerá estado de la
credencial y usuario, comparará cred_ver y comprobará rol actual. Sin caché
de autorización. Error de esa dependencia: 503 y ningún acceso. CAMPUS_APP
seguirá comprobando matrícula/asignación dentro de sus consultas académicas.
La clave pública o el rol de UI por sí solos no otorgan acceso.

Esto no es una tabla de sesiones: hay una versión por usuario, sin registro
por token. El backend no puede revocar un único jti ni enumerar sesiones.
Logout inicial elimina el token del cliente; una copia sigue siendo válida
hasta exp salvo bloqueo/cambio de versión del usuario o retirada de la clave.
No existe endpoint logout/refresh propuesto ni renovación silenciosa.

Bloqueo, cambio de contraseña o baja de credencial deben aumentar la versión
en la misma operación administrativa. Así se invalidan todos los tokens de
ese usuario al revalidar. Desbloquear no reduce la versión ni reactiva tokens
anteriores. La baja académica se aplica en la lectura de ESTADO. Un cambio de
rol se evalúa desde Oracle y no desde claims viejos. Revocación por dispositivo
o sesión exigiría un acuerdo nuevo.

## Encaje con la preparación existente

VerifiedAcademicActorProvider y SessionStateQueries representan un diseño
genérico anterior que exige un registro real de sesiones. No se registran,
alteran ni adaptan mediante un "siempre activo". jti no se usará como prueba
ficticia de sesión. El futuro camino JWT necesitará un adaptador específico
con verificación real, vínculo directo y control de versión, conservando
AuthenticatedActorProvider y las reglas académicas ya probadas.

SpringSecurityActorProvider solo acepta un AcademicPrincipal ya verificado;
registrarlo solo no autentica. Un futuro adaptador creará ese principal en
el contexto de cada petición después de los controles anteriores y lo
limpiará al finalizar. No se tomará actor/rol de headers, query o cuerpos.
No se modifica SecurityConfiguration: todas las rutas siguen cerradas salvo
GET /api/v1/status. CSRF no se desactiva por este diseño.

## Clientes y despliegue para revisar

Rose debe validar el nuevo contrato y guardar el JWT del lado servidor Vaadin,
sin exponerlo en localStorage, URLs, DOM ni logs. La sesión de UI necesita
cookies seguras, CSRF y expiración coordinada; no equivale a una sesión
persistente de la API. Proteger también el formulario de login contra CSRF.

Jesús debe validar en Android el transporte HTTPS, tratamiento de 401/403/429/503
y eliminación del token al salir. Se propone token solo en memoria inicial;
persistencia y protección Keystore requieren aprobación específica.
recordarme=true no prolonga el token: se rechaza.

Ningún cliente recibe CAMPUS_AUTH, CAMPUS_APP o contraseñas de truststore.
Oracle conserva TCPS y verificación DNS/CA con conexiones separadas para cada
cuenta. La implementación necesitará dos DataSource explícitamente calificados,
con secretos técnicos separados: no cambiar ORACLE_DB_USER de CAMPUS_APP para
reutilizar el bean actual como conexión de autenticación. Las variables nuevas
se diseñarán al implementar, sin valores privados en configuración compartida.
CORS/orígenes, proxy y límites deben revisarse antes de activar. Nunca
se aceptan claves JWT recibidas del cliente ni un datasource alternativo de
lectura con permisos del propietario.
