# Propuesta de autenticación y API de Mis cursos

La elección del mecanismo ya fue acordada: Spring Security propio, nueva
tabla de credenciales con BCrypt, cuenta técnica independiente y JWT sin
tabla de sesiones inicial. La [revisión actual de contratos](REVISION_CONTRATOS_ACADEMICOS_I1.md)
precisa los parámetros pendientes. Este texto conserva el análisis previo;
no debe interpretarse su selección de proveedor como una decisión aún abierta.

21 de noviembre de 2026. Para Jakelin, Jesús, Rose y el equipo de Monitor IA Campus.

El backend tiene preparado el caso de uso de lectura de cursos y su contrato
REST propuesto. Antes de habilitarlo, I1, I4 e I5 deben acordar una fuente real
de identidad y la respuesta que consumirán Vaadin y Android. Esta fase mantiene
cerradas las rutas académicas y trabaja sin conexión con Oracle.

## Estado de la implementación

Las cuatro pruebas OracleReadOnlyIT aprobadas validaron la conexión TCPS y la
identidad técnica de sesión, los permisos de lectura, la consulta vacía y la
denegación de acceso a tablas protegidas. No acreditan todavía la autenticación
de personas ni el nuevo SQL paginado con matrículas y asignaciones reales.

La preparación actual separa responsabilidades:

| Módulo | Responsabilidad |
| --- | --- |
| backend | Controlador propuesto, servicio de respuesta, errores sanitizados y enlace con Spring Security sin registrar |
| application | MyCourses, identidad confiable, consulta de actor y paginación acotada |
| domain | Usuario activo, identidad coincidente y rol estudiante o profesor |
| oracle-adapter | Consultas parametrizadas sobre las seis vistas autorizadas |
| contracts | DTO aditivos CourseSummaryV1 y MyCoursesPageV1 compatibles con Java 17 |
| api | Esquemas y propuesta OpenAPI separada del contrato compartido vigente |

El perfil `academic-courses` está desactivado por defecto. Activarlo no abre
la ruta: falta una fuente de identidad registrada y Spring Security mantiene
la denegación de las rutas académicas. GET `/api/v1/status` conserva PREPARATION
y las capacidades desactivadas que espera Android.

El recorrido preparado es MyCoursesController → MyCoursesService → MyCourses →
AcademicActorQueries y PagedCourseQueries → JdbcCourseQueries. El servicio HTTP
solo transforma el resultado al DTO; MyCourses conserva las reglas y la identidad.
AcademicApiExceptionHandler centraliza los errores del controlador con el formato
`detail`, sin cambiar los contratos compartidos ni el comportamiento de estado.

## Identidad académica propuesta

CAMPUS_APP identifica la conexión técnica del backend con Oracle. No identifica
al estudiante o profesor que solicita cursos. Las vistas autorizadas no exponen
credenciales de personas ni los datos necesarios para implementar un login local;
esta fase no añade login, emisor de tokens ni permisos para leer contraseñas.

La integración propuesta sigue esta secuencia:

1. Una fuente de autenticación acordada verifica la identidad de la persona.
2. El backend vincula el identificador verificado de esa fuente con un ID de
   usuario académico existente. Si no hay vínculo, deniega el acceso.
3. La integración de seguridad crea el principal interno `AcademicPrincipal`
   después de validar la identidad y resolver ese vínculo.
4. `SpringSecurityActorProvider` obtiene ese principal del contexto autenticado
   y entrega únicamente el ID al puerto `AuthenticatedActorProvider`.
5. MyCourses consulta el estado y rol actuales en las vistas. Solo admite a un
   estudiante o profesor activo con el mismo ID verificado.
6. La consulta JDBC vuelve a aplicar el alcance de matrícula o asignación, el
   estado activo y el rol permitido, junto con los filtros de paginación.

El adaptador de Spring Security está implementado pero no registrado como bean.
No verifica credenciales, no crea autenticaciones y no convierte un nombre o
autoridad de Spring en un ID académico. Construir un `AcademicPrincipal` por sí
solo tampoco autentica a nadie. La futura integración debe garantizar que ese
principal provenga del flujo verificado anterior.

El cliente no envía su propio usuario, estudiante, profesor o rol como prueba
de autorización. Los roles transportados por una eventual credencial no
sustituyen el rol y estado de las vistas. El curso usado como cursor tampoco
concede acceso al curso ni modifica el alcance académico.

La propuesta OpenAPI incluye bearer como opción de diseño. Antes de adoptarla
hay que decidir el emisor y las reglas de validación; no existe un validador de
tokens configurado. Para Vaadin se debe acordar cómo su sesión de servidor usa
esa identidad al llamar al backend. Android necesita definir cómo obtiene,
conserva, renueva y elimina la credencial. Ningún cliente recibe credenciales
Oracle ni accede directamente mediante JDBC.

## Endpoint y respuesta propuestos

GET `/api/v1/me/cursos` representa los cursos de la identidad autenticada.
La [propuesta OpenAPI](../api/proposals/my-courses-v1.openapi.json) es aditiva y
no cambia `/api/cursos`, el esquema Course vigente ni las respuestas de estado.
Su publicación requiere acuerdo I1, I4 e I5.

Cada elemento contiene exclusivamente estos datos de Oracle:

| Campo JSON | Columna | Tipo del DTO |
| --- | --- | --- |
| id | ID | long |
| codigo | CODIGO | String |
| nombre | NOMBRE | String |
| activo | ACTIVO | boolean |

No se completan descripción, período, nombres de personas u otros atributos
ausentes. El esquema Course vigente que exige descripción y período sigue intacto;
los clientes deben acordar el uso de CourseSummaryV1 para esta nueva ruta.

La respuesta MyCoursesPageV1 contiene `items`, `limit`, `hasNext` y `nextAfterId`.
Una página autorizada sin cursos devuelve una lista vacía, sin inventar datos.
Este ejemplo describe el formato propuesto, no una ejecución contra Oracle:

```json
{"items":[],"limit":20,"hasNext":false,"nextAfterId":null}
```

| Parámetro | Regla |
| --- | --- |
| afterId | ID de curso no negativo; predeterminado 0 |
| limit | Entero de 1 a 100; predeterminado 20 |
| activo | Boolean opcional; sin filtro se incluyen ambos estados |

El orden es siempre ID ascendente. El adaptador consulta hasta `limit + 1`
filas para detectar otra página y devuelve como cursor el último ID entregado
solo si hay más resultados. No calcula un total ni garantiza una instantánea
entre peticiones. Cambiar el cursor o filtro conserva las restricciones de
matrícula y asignación. Se rechazan parámetros desconocidos o repetidos y no
se admite ordenamiento o SQL aportado por el cliente.

Los valores presentes no pueden estar vacíos. Cursor y límite se escriben con
dígitos decimales sin signos ni espacios; activo acepta solo true o false. Los
cuerpos GET se rechazan antes de consultar repositorios y los headers no
establecen la identidad académica.

| Estado futuro de la ruta | Significado |
| --- | --- |
| 200 | Página autorizada, también cuando está vacía |
| 400 | Filtros, cursor o límite inválidos |
| 401 | Falta una identidad autenticada válida |
| 403 | Usuario sin vínculo académico autorizado, inactivo o con rol no admitido |
| 500 | Resultado interno incompatible con el contrato de consulta |
| 503 | Consulta temporalmente no disponible |

Los errores usan `detail` sin SQL, credenciales ni información personal. Estos
son los comportamientos preparados del controlador para cuando se habilite;
actualmente la cadena de seguridad bloquea las rutas académicas con 401 antes
de ejecutar el caso de uso. El nuevo caso de uso no ofrece acceso administrativo.

## Alcance de Oracle

Las seis vistas participan internamente en la autorización y lectura; no se
publican como seis endpoints independientes.

| Vista | Uso |
| --- | --- |
| V_USUARIOS_CURSOS | Identidad académica existente, rol y estado |
| V_ESTUDIANTES_CURSOS | Vínculo del usuario con su perfil de estudiante |
| V_PROFESORES_CURSOS | Vínculo del usuario con su perfil de profesor |
| V_CURSOS_LECTURA | ID, CODIGO, NOMBRE y ACTIVO |
| V_MATRICULAS_CURSOS | Cursos del estudiante |
| V_ASIGNACIONES_CURSOS | Cursos asignados al profesor |

Las vistas limitan las columnas disponibles. El backend conserva el filtro por
persona; disponer de SELECT sobre una vista no autoriza a entregar todas sus
filas. La consulta previa `CourseQueries.visibleTo(long)` y la corrección de
TLS_VERSION se conservan. La nueva variante paginada reutiliza su consulta de
acceso y añade los límites dentro de SQL sin ampliar permisos.

## Decisiones para coordinar

| Decisión pendiente | Coordinación propuesta |
| --- | --- |
| Fuente real de identidad y mecanismo de autenticación | I1 con Jesús, Rose y el equipo |
| Vínculo verificable entre identidad externa y usuario académico existente | I1 con Jesús; definir procedencia y disponibilidad del vínculo sin ampliar permisos en esta fase |
| Si se adopta bearer, emisor, audiencia, validación, expiración y revocación | I1 con I4 e I5 antes de implementar seguridad |
| Sesión de Vaadin y manejo de credenciales de Android | Rose e I1 para web; Jesús e I1 para Android |
| Ruta versionada, cuatro campos, paginación, filtros y errores | Acuerdo I1, I4 e I5 antes de publicar o adaptar clientes |
| Estado de la base y disponibilidad de identidades y datos autorizados para ensayos | Jesús e I1; no insertar datos ni crear usuarios durante esta preparación |

El contrato actual no permite resolver por sí solo el vínculo con una fuente
externa. Debe definirse su origen antes de programar el login o habilitar el
adaptador de identidad. ML y DL continúan con sus módulos y contratos propios;
esta preparación no les entrega acceso a Oracle.

## Validación antes de habilitar

Las pruebas offline usan dobles de repositorio, contextos de seguridad solo de
prueba y H2 en memoria. Cubren identidades aisladas de estudiantes y profesores,
estados y roles denegados, parámetros, paginación y bloqueo HTTP. Los datos de
estas pruebas no se guardan en Oracle y no se empaquetan como cuentas de acceso.
H2 no certifica la ejecución del nuevo SQL paginado en Oracle.

La habilitación requiere el contrato acordado, autenticación verificada con su
vínculo académico, revisión de autorización y pruebas negativas. Cuando Oracle
vuelva a estar disponible, se deben autorizar ensayos de solo lectura del nuevo
recorrido con identidades y datos existentes aprobados. Los resultados JDBC
anteriores siguen siendo evidencia de la conexión técnica, no de esa integración
pendiente. Cualquier apertura de rutas será un cambio posterior revisado.

La [preparación interna de notas y asistencia](PREPARACION_NOTAS_ASISTENCIA.md)
permite continuar el backend sin esperar a Oracle. No añade endpoints ni permisos.

## Preparación de identidad de fase 6

El [recorrido de identidad preparado](AUTENTICACION_I1_PREPARACION.md) implementa
validación temporal, emisor/audiencia explícitos, sesión vigente, vínculo exacto
y usuario académico activo mediante puertos sin registrar. Reutiliza
AuthenticatedActorProvider y no sustituye un verificador real ni decide dónde
guardar los vínculos. Las fallas de dependencias generan un error sanitizado de
indisponibilidad; no abren acceso ni se presentan como una sesión válida.

La [guía de integración y despliegue](INTEGRACION_I1_API_DESPLIEGUE.md) reúne
ejemplos sintéticos, pruebas de consumo JSON y las condiciones para conectar
Vaadin y Android. Los acuerdos de esta propuesta siguen pendientes.
