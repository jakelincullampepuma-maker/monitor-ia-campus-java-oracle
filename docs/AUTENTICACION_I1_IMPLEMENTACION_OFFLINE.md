# Autenticación académica: implementación Java offline

Ampliación posterior: [configuración externa y HTTP estricto](AUTENTICACION_I1_CONFIGURACION_Y_HTTP.md).
Ese informe actualiza los pendientes de carga de claves, parser y almacenamiento.
El resultado de 145 pruebas de este documento se conserva como checkpoint histórico.

22 de noviembre de 2026. Esta implementación amplía la preparación anterior de
I1. La firma RS256 y la comprobación BCrypt son reales; los usuarios, claves,
credenciales y repositorios usados para probarlas existen solo en memoria de
test. No hay autenticación operativa con Oracle ni login publicado.

## Código implementado y recorrido

1. LoginAcademic recibe identificador exacto, caracteres de contraseña,
   recordarme=false y una clave de origen obtenida por un futuro adaptador
   servidor. No normaliza, recorta ni añade espacios a la contraseña.
2. PasswordInput crea una copia propia, rechaza vacío, NUL, Unicode mal formado
   y más de 72 bytes UTF-8; borra esa copia al terminar, también ante errores.
   El llamador debe borrar su propio char[]. La biblioteca BCrypt crea
   representaciones internas inmutables: no se promete borrado perfecto de JVM.
3. LoginAttemptGate es obligatorio antes de consultar credenciales. La política
   WindowedLoginAttemptGate exige reserva atómica de presupuestos global, por
   origen y por identificador, con ventana y límites explícitos. No hay límites
   de producción predeterminados ni almacenamiento alternativo permisivo.
4. AcademicCredentials aporta el vínculo exacto de la credencial con
   USUARIOS.ID. BCryptAcademicPasswordVerifier usa Spring Security Crypto:
   hashes BCrypt 2b, costes 12–14. Ante identificador inexistente hace una
   comprobación BCrypt con un hash de compensación explícito, sin cuenta ficticia.
   Su coste debe corresponder a la política operativa. Igualar trabajo básico
   no elimina todos los canales temporales ni sustituye límites perimetrales.
5. Se vuelve a consultar CredentialStateQueries después de BCrypt: ID y versión
   deben coincidir, la credencial debe estar habilitada y sin bloqueo vigente.
   AcademicActorQueries comprueba el mismo ID, estado activo y rol estudiante
   o profesor. Estado inválido y contraseña incorrecta devuelven el mismo 401.
6. Rs256AcademicTokens firma y verifica usando Nimbus JOSE + JWT 10.3.1,
   disponible en la caché local. El constructor exige claves RSA de al menos
   3072 bits y una política explícita. No genera ni carga claves de producción.
7. Reproduce la propuesta vigente: RS256, typ=at+jwt, kid de un mapa local
   aprobado, emisor HTTPS, audiencia exacta, sub como ID decimal canónico,
   cred_ver, token_use=access, jti UUID y vigencia de 300 segundos. iat=nbf,
   reloj estricto sin tolerancia añadida. Rechaza headers/claims extraños,
   otros algoritmos y tokens mayores de 8192 caracteres. Estos parámetros
   siguen sujetos a aprobación y no se cargan en producción.
8. AuthenticateAcademicToken verifica firma y claims antes de resolver estado
   y actor. En cada llamada vuelve a exigir versión actual, credencial habilitada,
   ausencia de bloqueo y usuario académico activo. Revalida la expiración después
   de las dependencias; no conserva una autorización entre peticiones.
9. VerifiedAcademicContextFilter puede proyectar ese resultado a AcademicPrincipal
   en Spring. Solo lee Authorization: Bearer; otros headers, query strings,
   cuerpos y roles de cliente no autentican. Limpia el contexto al entrar y en
   finally. No está registrado como filtro o bean.
10. Se reutilizan SpringSecurityActorProvider, MyCoursesService, MyCourses,
    AcademicReadAuthorizer, ReadGrades y ReadAttendance. Las reglas de matrícula
    y asignación siguen en los casos de uso; no se confía en el rol de una
    respuesta de login o un header como autorización.

AcademicIdentityPolicy comparte la validación temporal con el nuevo verificador.
El antiguo VerifiedAcademicActorProvider queda como preparación genérica, sin
registrarlo. El JWT nuevo no usa SessionStateQueries ni trata jti como una
sesión persistida. No existe un adaptador de sesiones “siempre activas”.

## Representación HTTP preparada y rutas cerradas

AcademicLoginFacade prepara los cuatro campos propuestos access_token,
token_type, expires_in y rol, con Cache-Control: no-store y Pragma: no-cache.
Los errores son {detail} fijo: 400, 401, 429 con Retry-After, 503 y 500.
No incluye causas de repositorio, SQL o identificadores.

Es una fachada interna sin controlador. Faltan el parser HTTP estricto y sus
controles de tamaño 4096 bytes, duplicados, campos desconocidos, query,
Content-Type, 413/415 y CSRF/orígenes, antes de registrar login. No se presenta
esta fachada como un endpoint HTTP completo o disponible.

| Ruta | Estado de la aplicación real |
| --- | --- |
| GET /api/v1/status | Comportamiento anterior intacto |
| POST /api/v1/auth/login | Sin controlador ni bean; cadena real lo deniega |
| GET /api/v1/me/cursos | Preparado, perfil apagado y cadena denyAll |
| Notas propias / profesor | Servicios internos; sin endpoints ni JDBC nuevo |
| Asistencia propia / profesor | Servicios internos; sin endpoints ni JDBC nuevo |

Las pruebas HTTP positivas usan MockMvc standalone con el filtro real y tokens
firmados con claves efímeras. No instalan esos componentes en producción.
BackendBoundaryTest exige que no haya beans de autenticación y que incluso
un JWT válido del ensayo no abra cursos con la configuración real.

## Puertos que podrán conectarse a CAMPUS_AUTH

| Puerto | Fuente propuesta, pendiente de aprobación y adaptador |
| --- | --- |
| AcademicCredentials.findByIdentifier | V_CREDENCIALES_LOGIN y vínculo exacto con V_USUARIOS_AUTH; consulta parametrizada sin ambigüedades |
| CredentialStateQueries.findByUserId | V_CREDENCIALES_ESTADO, sin hash, versión y bloqueo actuales |
| AcademicActorQueries.findByUserId | Estado y rol actuales de V_USUARIOS_AUTH; comprobar semántica antes de reutilizar el adaptador de cursos |
| LoginAttemptGate / AtomicStore | Almacenamiento compartido, atómico y acotado, fuera de permisos de lectura Oracle; solución por aprobar |
| Claves y política JWT | Custodia privada, emisor/audiencia aprobados y carga explícita, no archivos del repositorio |

El almacén de intentos debe reservar todos los presupuestos o ninguno, aplicar
TTL, acotar cardinalidad, soportar concurrencia y varias instancias, y proteger
las claves de origen/identificador. Deben revisarse pseudonimización, retención,
proxies confiables, bloqueo abusivo de cuentas y límite de solicitudes inválidas
antes de la aplicación. Una ventana fija permite ráfagas en el límite entre
ventanas. Sin almacén no se registra login; si falla se responde 503, sin bypass.

La versión por usuario permite revocación global al incrementar
VERSION_CREDENCIAL. No hay revocación individual de jti, refresh ni cierre
global basado solo en borrar el token del cliente. Cambio de contraseña,
aprovisionamiento y bloqueo requieren un proceso administrativo aprobado que
actualice hash/versión de forma atómica. Los puertos actuales son de lectura.
Una modificación concurrente puede producirse después de una comprobación;
la siguiente petición debe leer la nueva versión y rechazar el token.

## Checklist para integración autorizada

- [ ] Jesús/DBA: aprobar tipos y FK a MONITOR_IA_V2.USUARIOS.ID, identificador
  exacto, unicidad y semántica de activo/bloqueado, incluidos bloqueos legacy.
- [ ] Jesús/DBA: revisar SQL, propietario sin login, cuenta técnica separada y
  tres SELECT mínimos. Ejecutar solo en ventana autorizada. CAMPUS_APP y sus
  seis SELECT permanecen intactos.
- [ ] I1 y Jesús: aprobar fuente única nueva, sin fallback a PASSWORD_HASH
  anterior, y proceso privado de aprovisionamiento/cambio con BCrypt y versión.
- [ ] I1/despliegue: aprobar emisor, audiencia, custodia/rotación de RSA,
  claves públicas locales, relojes sincronizados y separación de pools TCPS.
- [ ] I1/equipo: aprobar límites, origen confiable, infraestructura atómica,
  retención y contingencia; nunca reemplazarla por un permiso en memoria local.
- [ ] I1: implementar adaptadores de lectura CAMPUS_AUTH y carga privada de
  configuración; no crear usuarios durante una solicitud.
- [ ] I1/Rose/Jesús: aprobar DTO versionado de login, parser HTTP, HTTPS,
  CSRF/CORS, errores, expiración y almacenamiento seguro del token en clientes.
- [ ] I1: registrar filtro y rutas solamente con autorización expresa; integrar
  cursos sin aceptar ID de actor del cliente. Ensayar revocación y caídas.
- [ ] Jesús e I1: aprobar vistas mínimas, publicación/visibilidad de notas,
  estados de asistencia y permisos antes de crear adaptadores JDBC de registros.
- [ ] I1: implementar esos adaptadores y API con restricciones repetidas en SQL.
- [ ] Rose: integrar Vaadin server-side, sesión de UI protegida y tratamiento de
  400/401/403/429/503, sin guardar tokens en URLs o logs.
- [ ] Jesús: integrar Android con almacenamiento protegido, eliminación local,
  reautenticación y aislamiento entre usuarios.
- [ ] Equipo: ejecutar ensayos reales autorizados y pruebas integradas de los
  cuatro servicios. Los cuatro éxitos JDBC históricos no prueban el nuevo login.

## Archivos de esta implementación

Veintiún archivos nuevos:

~~~text
application/src/main/java/pe/monitorcampus/application/auth/AcademicCredentials.java
application/src/main/java/pe/monitorcampus/application/auth/AcademicTokenIssuer.java
application/src/main/java/pe/monitorcampus/application/auth/AcademicTokenVerifier.java
application/src/main/java/pe/monitorcampus/application/auth/AuthenticateAcademicToken.java
application/src/main/java/pe/monitorcampus/application/auth/CredentialStateQueries.java
application/src/main/java/pe/monitorcampus/application/auth/InvalidAcademicLogin.java
application/src/main/java/pe/monitorcampus/application/auth/LoginAcademic.java
application/src/main/java/pe/monitorcampus/application/auth/LoginAttemptGate.java
application/src/main/java/pe/monitorcampus/application/auth/LoginThrottled.java
application/src/main/java/pe/monitorcampus/application/auth/PasswordInput.java
application/src/main/java/pe/monitorcampus/application/auth/PasswordVerification.java
application/src/main/java/pe/monitorcampus/application/auth/WindowedLoginAttemptGate.java
backend/src/main/java/pe/monitorcampus/backend/security/AcademicLoginFacade.java
backend/src/main/java/pe/monitorcampus/backend/security/BCryptAcademicPasswordVerifier.java
backend/src/main/java/pe/monitorcampus/backend/security/Rs256AcademicTokens.java
backend/src/main/java/pe/monitorcampus/backend/security/VerifiedAcademicContextFilter.java
backend/src/test/java/pe/monitorcampus/backend/AcademicSignedHttpFlowTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AcademicCryptographyTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AcademicLoginFlowTest.java
backend/src/test/java/pe/monitorcampus/backend/security/AuthTestSupport.java
docs/AUTENTICACION_I1_IMPLEMENTACION_OFFLINE.md
~~~

Seis archivos modificados:

~~~text
application/src/main/java/pe/monitorcampus/application/identity/AcademicIdentityPolicy.java
backend/pom.xml
backend/src/main/java/pe/monitorcampus/backend/security/AcademicPrincipal.java
backend/src/test/java/pe/monitorcampus/backend/BackendBoundaryTest.java
docs/AUTENTICACION_I1_PREPARACION.md
scripts/review-checkpoint.ps1
~~~

La excepción del escáner para crear el principal se limita al filtro verificado,
sin anotaciones de registro, con una única creación de autenticación y limpieza
del contexto. Otros fixtures de producción siguen rechazados. La heurística
no sustituye las pruebas de firma, flujo HTTP y ausencia de beans.

Estos son los cambios de esta ejecución, además de los entregables de revisión
anteriores ya pendientes. SQL, contratos, configuraciones TLS y código de
Vaadin/Android no se alteraron en esta etapa. Los ZIP anteriores siguen siendo
fotos de la revisión anterior, no paquetes de estas clases nuevas. Los auxiliares
locales de compilación y sus informes permanecen ignorados en .runtime.

## Validación

BUILD SUCCESS con Java 21.0.13. Comando del reactor:

~~~powershell
.\mvnw.cmd -o -B -pl backend -am -P!oracle-readonly-it verify
~~~

Las variables Oracle y opciones JVM/Maven heredadas se retiraron del proceso
de prueba; se usó el perfil preparation. Se utilizaron únicamente dependencias
ya disponibles en caché, sin descargas.

| Módulo | Ejecutadas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 43 | 0 | 0 | 0 |
| oracle-adapter | 24 | 0 | 0 | 0 |
| backend | 64 | 0 | 0 | 0 |
| Total | 145 | 0 | 0 | 0 |

Los XML nuevos de Surefire corresponden a la ejecución final del 22/11/2026,
21:38:27–21:39:59 de Lima. No se suman repeticiones de etapas: las 22 nuevas
pruebas se agregan a las 123 anteriores. Primero pasaron siete pruebas de
criptografía; después, quince de login/flujo firmado. Se corrigieron un nombre
de enum del test y una expectativa HTTP para conservar el rechazo 400 existente
de parámetros desconocidos. También se verifica el esquema bearer, sin cambiar
el token, para admitir el token_type devuelto por la propuesta. El último reactor
incluye todas las correcciones.

Se comprueban BCrypt real, Unicode/espacios, 72 bytes UTF-8, firma válida,
alteración, otra clave, emisor/audiencia/algoritmo incorrectos, claims y tiempos
inválidos, revocación por versión, bloqueo y estado académico. El flujo firmado
verifica paginación, cuatro campos, aislamiento entre usuarios/roles, notas y
asistencia propias y de profesor asignado, identidad inactiva y 400/401/403/503.

Pasaron 873 controles de propuestas, 59 del diseño auth/SQL, 1151 de metadatos,
106 de acceso a cursos, 11 de plantillas privadas y 24 de estructura. Son
comprobaciones estáticas, no JUnit ni ejecución de SQL. La revisión heurística
de Git examinó 219 candidatos con cero hallazgos e índice vacío; no certifica
todo el historial o registros privados ignorados. git diff --check pasó.

La inspección del JAR confirma Nimbus incluido y ausencia de clases de test,
dependencias de test y archivos de claves/truststores. Los registros nuevos de
la compilación no contienen patrones de JWT, BCrypt ni claves privadas.
Los cuatro SQL originales siguen idénticos a la entrega previa para revisión.

El XML histórico de Failsafe se conserva sin modificaciones. No se ejecutaron
JDBC ni SQL. /api/v1/status, SecurityConfiguration, OracleConfiguration,
OracleReadOnlyIT y DTO compartidos permanecen intactos. La rama sigue en
i1/backend-oracle-integracion, ahead 2 / behind 1, sin sincronización,
commit, push, merge o rebase.
