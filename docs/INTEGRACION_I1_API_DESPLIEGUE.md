# Integración de la API académica y despliegue del backend I1

Rose y Jesús pueden revisar los contratos propuestos y preparar sus consumidores
sin acceso directo a Oracle. La API académica permanece cerrada; el único
endpoint operativo continúa siendo GET `/api/v1/status` en `PREPARATION`.

## Cursos y registros académicos

| Propuesta GET | Caso de uso preparado | Condición de acceso futura |
| --- | --- | --- |
| `/api/v1/me/cursos` | `MyCourses` | Estudiante o profesor activo; alcance de matrícula o asignación |
| `/api/v1/me/cursos/{courseId}/notas` | `ReadGrades.readOwn` | Estudiante activo; destino derivado del servidor |
| `/api/v1/me/cursos/{courseId}/asistencias` | `ReadAttendance.readOwn` | Estudiante activo; destino derivado del servidor |
| `/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas` | `ReadGrades.readAssignedStudent` | Profesor activo asignado; estudiante destino matriculado |
| `/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/asistencias` | `ReadAttendance.readAssignedStudent` | Mismo alcance de profesor |

Las cuatro últimas rutas no tienen controladores, DTO compartidos nuevos ni
adaptadores Oracle. Sus contratos están en
[academic-records-v1.openapi.json](../api/proposals/academic-records-v1.openapi.json).
Los métodos específicos de rol rechazan las rutas de profesor para un estudiante
y las rutas propias para un profesor. Tampoco publican la regla administrativa
que conserva el método interno anterior `execute`.

La [propuesta de cursos](../api/proposals/my-courses-v1.openapi.json) conserva
solo `id`, `codigo`, `nombre` y `activo`. Los registros propuestos de notas usan
`id`, `evaluacionId` y `nota`; los de asistencia, `id`, `sesionId` y `estado`.
No se añaden descripción, período, promedios, identidades internas o biometría.

## Paginación y ejemplos sintéticos

El [paquete de ejemplos](../api/proposals/examples/academic-read-examples.json)
contiene peticiones y respuestas sintéticas, rotuladas como propuestas no
publicadas. No contiene contraseñas, tokens ni registros extraídos de Oracle.
Describe una primera página, continuación, página vacía, notas nulas, los cuatro
estados de asistencia y errores sanitizados. Por ejemplo:

```http
GET /api/v1/me/cursos?limit=1
GET /api/v1/me/cursos?limit=1&afterId=3000000001
```

Estos ejemplos no incluyen una credencial de prueba ni autorizan un ensayo real.
Cuando exista autenticación, la petición usará el mecanismo aprobado. Ningún
header, query o cuerpo puede seleccionar el usuario o rol del solicitante.
`studentUserId` en una ruta de profesor selecciona el destino, nunca autentica.

Las páginas tienen `items`, `limit`, `hasNext` y `nextAfterId`. El orden es ID
ascendente; límite predeterminado 20 y máximo 100. El cursor es el último ID
entregado únicamente cuando existe otra fila autorizada. La última página y la
página vacía tienen `hasNext: false` y `nextAfterId: null`. No hay total ni
garantía de instantánea entre peticiones. Mantener el mismo filtro al continuar.

Cursor y límite se envían con dígitos decimales; `activo` acepta solo `true` o
`false`. Se rechazan vacíos, duplicados, parámetros desconocidos y cuerpos GET.
Una nota nula no equivale a cero ni prueba que esté publicada. `TARDE` y
`TARDANZA` se conservan separados hasta acordar su semántica.

## Compatibilidad preparada para clientes

`ProposedApiCompatibilityTest` compara los ejemplos con la serialización del
DTO real de cursos y los consume con Jackson y Gson 2.13.2, la versión declarada
actualmente en Android. Gson se incorpora al backend únicamente con alcance
test. La prueba usa una proyección de consumidor Jackson exclusiva de test;
no constituye una modificación del cliente Vaadin ni garantiza la deserialización
directa de sus futuros DTO.

Los contratos compartidos siguen compilados para Java 17; se comprueba su
bytecode. Los ejemplos incluyen IDs superiores a `Integer.MAX_VALUE`, texto UTF-8
y curso inactivo. Los clientes deben usar `long`/`Long`, preservar nulos y no
inventar campos. Si una pantalla procesa IDs como números JavaScript, el equipo
debe acordar el manejo de enteros fuera de su precisión exacta antes de publicar.

Las pruebas también contrastan las proyecciones de notas/asistencia con sus
esquemas propuestos, validaciones internas y estados; los errores de ejemplo
con los handlers reales de cursos. No reemplazan una validación completa de
OpenAPI, compilaciones de Vaadin/Android, emulador ni integración con identidad.

## Errores y comportamiento actual

| Estado preparado | Tratamiento del consumidor |
| --- | --- |
| 400 | Corregir los parámetros, sin reintentar la misma petición |
| 401 | Resolver autenticación mediante el flujo acordado |
| 403 | Presentar acceso denegado sin suponer que el recurso existe |
| 500 | Mostrar fallo genérico; no interpretar una lista vacía |
| 503 | Indisponibilidad temporal de identidad o lectura; no repetir credenciales automáticamente |

El contrato de error conserva `{ "detail": "mensaje fijo" }`; los clientes no
deben tomar decisiones de autorización comparando el texto. La cadena actual
bloquea peticiones académicas anónimas con 401 y autenticadas con 403 antes del
controlador. Los ejemplos 200 describen el comportamiento preparado, no rutas
utilizables ahora.

## Configuración de desarrollo revisada

El backend escucha por defecto en `127.0.0.1:8080`, no registra DataSource en
preparación y mantiene `spring.sql.init.mode=never`. No hay migraciones
automáticas, cuentas por defecto utilizables ni login. Las identidades y datos
sintéticos están limitados a tests y ejemplos de propuestas.

La verificación JVM se ejecuta con JDK 21 y `mvnw.cmd -o -B -pl backend -am verify`,
sin perfil `oracle-readonly-it`, sin perfil `oracle` y sin credenciales Oracle.
El perfil `academic-courses` no basta para abrir rutas: falta la identidad real
y la cadena de seguridad mantiene `denyAll`.

## Condiciones antes de desplegar e integrar

1. Aprobar los detalles de la autenticación propia ya elegida: vínculo directo
   de credenciales, JWT, política temporal y control de versión por usuario,
   según la [revisión actual](AUTENTICACION_ACADEMICA_JWT_REVISION.md).
   La preparación genérica anterior de sesiones no se registra como un
   mecanismo ficticio para suplir la ausencia de una tabla de sesiones.
2. Aprobar rutas, campos, semántica de notas/estados y versiones con I1/I4/I5.
3. Definir destino, origen HTTPS público, proxy y terminación TLS. El enlace TCPS
   backend–Oracle conserva su CA y verificación de identidad independientes.
4. Inyectar secretos por el mecanismo privado del despliegue. No incluirlos en
   argumentos, repositorio, ejemplos, imágenes de despliegue o logs. Los clientes
   nunca reciben las variables de `CAMPUS_APP` o del truststore.
5. Conservar los límites del pool y timeouts hasta validar la red real. Los
   fallos de lectura no se convierten en éxito vacío ni generan reintentos de
   autenticación. Un timeout no demuestra `certificate_required`.
6. Mantener los niveles seguros de logs y JSSE desactivado. DEBUG/TRACE explícito
   y diagnósticos TLS requieren una sesión privada revisada.
7. Acordar los orígenes web necesarios antes de configurar CORS. No añadir
   comodines, desactivar Spring Security o eliminar protecciones CSRF para
   suplir la integración pendiente.
8. Autorizar pruebas reales de solo lectura del nuevo SQL paginado y aislamiento
   con usuarios y datos existentes aprobados. Las cuatro pruebas JDBC históricas
   acreditan el alcance anterior; no sustituyen esos ensayos.
9. Revisar por separado la activación de rutas, credenciales revocadas/expiradas,
   pérdida de Oracle y criterios de disponibilidad. `/api/v1/status` no es una
   comprobación de disponibilidad académica u Oracle.

Esta entrega no cambia perfiles, direcciones, listener, timeouts, configuración
TLS ni infraestructura. La compilación y los ensayos reales de cada cliente
corresponden a sus módulos y responsables.
