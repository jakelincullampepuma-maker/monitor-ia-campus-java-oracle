# Preparación de identidad académica del backend I1

Estado al 22/11/2026: se añadió la
[implementación interna BCrypt/RS256 offline](AUTENTICACION_I1_IMPLEMENTACION_OFFLINE.md).
Login, filtro y fuente de credenciales siguen sin registrarse en producción.
Las secciones siguientes describen la preparación genérica original, que no
se usa como registro ficticio de sesiones para los nuevos JWT.

Actualización de acuerdos: el equipo eligió autenticación propia Spring Security,
BCrypt en una tabla separada y JWT sin tabla de sesiones inicial. El diseño
revisable está en [autenticación JWT](AUTENTICACION_ACADEMICA_JWT_REVISION.md).
Los puertos descritos debajo conservan su preparación genérica anterior; su
registro de sesiones no se implementará mediante un adaptador "siempre activo".
No hay nueva autenticación registrada en producción.

La fase 6 original prepara la validación de una identidad ya verificada y su vínculo con
un usuario académico existente. No implementa login, verificación criptográfica,
emisión de tokens ni almacenamiento de sesiones. Todos los componentes nuevos
son clases y puertos internos sin beans, filtros o rutas registrados.

## Recorrido preparado

`VerifiedAcademicActorProvider` implementa `AuthenticatedActorProvider` y recibe
dependencias explícitas. Puede alimentar los casos de uso existentes cuando un
adaptador real y revisado suministre las dependencias. El recorrido es:

1. `VerifiedSessionSource` entrega metadatos después de verificar la credencial
   con el proveedor real. La ausencia de sesión deniega el acceso.
2. `AcademicIdentityPolicy` comprueba emisor y audiencia exactos, inicio de
   validez, emisión, expiración y duración máxima explícitamente configurada.
3. `SessionStateQueries` consulta el estado actual de esa sesión y de esa
   identidad. Sesión ausente, revocada o con claves diferentes se rechaza.
4. `AcademicIdentityLinks` busca el vínculo habilitado por `(issuer, subject)`.
   El vínculo debe corresponder exactamente a la identidad solicitada y aportar
   un `USUARIOS.ID` positivo existente, nunca un ID de perfil de estudiante.
5. `AcademicActorQueries` vuelve a comprobar ese usuario, su estado activo y un
   rol académico conocido. Los roles del proveedor o del cliente no se utilizan.
6. Se comprueba de nuevo la vigencia temporal antes de devolver el ID, para
   rechazar una sesión que expire durante la resolución de sus dependencias.
7. El caso de uso y su repositorio mantienen sus reglas de rol, matrícula,
   asignación y alcance. La identidad resuelta no concede acceso por sí sola.

No se almacena la identidad, el vínculo o la autorización entre llamadas.
`ExternalSubject`, `VerifiedSession` y los resultados de vínculos y sesiones
ocultan sus valores en `toString`. No transportan contraseñas ni tokens sin
procesar. Las excepciones de dependencias se sustituyen por
`AcademicIdentityUnavailable`, sin conservar mensajes o causas sensibles; el
manejador de cursos prepara un 503 con `detail` fijo.

## Requisitos del futuro verificador

El adaptador que implemente `VerifiedSessionSource` debe comprobar una credencial
real antes de construir `VerifiedSession`. Crear este record o un
`AcademicPrincipal` no verifica nada. El código preparado no interpreta headers,
parámetros, email, roles o nombres de Spring como identidad académica.

Si se acuerda un mecanismo de tokens, se elegirá un verificador mantenido para
ese mecanismo y se revisarán emisor, audiencia, tipo de credencial, claves,
vigencia y revocación. No se escribirá un verificador criptográfico artesanal.
Si se elige sesión de servidor, el adaptador deberá aportar garantías
equivalentes y un identificador de sesión verificable. La fuente y semántica de
ese identificador siguen pendientes; no se genera uno para suplirlas.

La política no selecciona un proveedor, audiencia o duración predeterminados y
no se carga desde propiedades de producción. Su comprobación temporal actual
es estricta: `issuedAt <= ahora`, `notBefore <= ahora` y `expiresAt > ahora`, sin
tolerancia añadida. El tiempo procede de un `Clock` inyectado. Antes de registrar
la integración habrá que aprobar esa política y sincronizar los relojes.

## Gobierno del vínculo con Oracle

Las seis vistas autorizadas no contienen un registro de identidades externas.
No se deduce el vínculo comparando email, nombres o IDs enviados por el cliente.
Tampoco se permite que la primera petición cree un usuario o cambie su vínculo.

El equipo debe definir quién mantiene el registro, dónde reside, cómo se revisan
sus cambios y cómo se garantiza una única vinculación habilitada para cada clave
exacta `(issuer, subject)`. No se normalizan mayúsculas, espacios o dominios para
convertir una identidad en otra. El proveedor debe entregar claves canónicas.
El puerto devuelve `Optional<Link>`; su futuro adaptador debe rechazar duplicados
y no elegir arbitrariamente una fila. Un vínculo ausente se deniega.

El almacenamiento podría ser externo u otra proyección autorizada, según el
acuerdo. No se creó ninguna tabla, vista, permiso o adaptador JDBC de vínculos
ni de sesiones. `CAMPUS_APP` continúa siendo únicamente la cuenta técnica.

## Integración con Spring Security

`SpringSecurityActorProvider` conserva su función de leer un principal interno
ya autenticado. No se lo registró ni se alteró `SecurityConfiguration`.
Un futuro adaptador HTTP debe resolver la sesión y el vínculo en cada petición
antes de crear el contexto autenticado; no debe conservar un ID resuelto como
prueba indefinida de autorización. La lectura académica vuelve a comprobar
estado y alcance en su propio recorrido.

GET `/api/v1/me/cursos` permanece denegado incluso con un principal de prueba
autenticado. El perfil `academic-courses` sigue apagado por defecto. Notas y
asistencia no tienen endpoints ni beans de lectura registrados.

## Pruebas negativas y límites

Las pruebas usan metadatos, reloj y repositorios sintéticos en `src/test`. Cubren
identidad ausente, emisor o audiencia distintos, expiración exacta y durante una
consulta, tiempos futuros, exceso de duración, revocación, claves cruzadas,
vínculos ausentes o deshabilitados, actores inactivos o distintos, aislamiento
entre peticiones y fallos sanitizados de dependencias. Una sesión expirada no
alcanza el repositorio de cursos.

Estas pruebas acreditan las reglas internas. La verificación de credenciales,
el registro real de vínculos y sesiones y la integración HTTP requieren el
proveedor aprobado y sus propios ensayos. Las reglas de rechazo no se sustituyen
por un acceso permitido cuando una dependencia está indisponible.
