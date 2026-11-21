# Fase 5 de estabilización e integración del backend

21 de noviembre de 2026. Rama i1/backend-oracle-integracion.

El backend tiene BUILD SUCCESS con Java 21 y 98 pruebas offline aprobadas, sin
fallos, errores ni omisiones. Está preparado para un checkpoint de desarrollo
revisado en esta rama. La publicación de rutas y la integración real de los
nuevos recorridos con Oracle requieren los acuerdos y ensayos indicados aquí.
No se realizó commit, push ni merge.

## Auditoría y correcciones

| Hallazgo | Corrección o resultado |
| --- | --- |
| La conversión de Spring aceptaba aliases booleanos y valores vacíos incompatibles con la propuesta | El controlador exige true/false y números decimales explícitos, sin signos ni espacios |
| Un GET con cuerpo se ignoraba en el controlador preparado | Se rechazan cuerpos declarados por longitud o Transfer-Encoding antes de consultar repositorios |
| Hikari 7.0.2 oculta la propiedad password al volcar dataSourceProperties, pero no la clave javax.net.ssl.trustStorePassword | Se fijan niveles WARN para Hikari, JDBC y Spring Web, y OFF para los loggers Oracle. Una prueba fuerza DEBUG en el logger raíz y comprueba que no salgan marcadores sintéticos del pool o de excepciones |
| Faltaban casos específicos de fallos de conexión y timeout de lectura | Se verifican respuestas 503 sanitizadas, una única llamada al repositorio y ausencia de reintentos implícitos |
| starter-validation no tenía usos y JUnit estaba declarado dos veces en backend | Se retiran el starter sin uso y la dependencia JUnit directa, ya provista por starter-test |
| Las propuestas no tenían un control de referencias o límites en CI | Nuevo verificador offline integrado en verify-structure |
| Faltaba un procedimiento reproducible de revisión de candidatos e índice Git | Nuevo review-checkpoint con inventario de ignorados, reglas de archivos privados y búsqueda heurística sin mostrar valores |

La inspección de Hikari se realizó sobre el JAR local usado por el proyecto.
El hallazgo describe un riesgo al activar DEBUG, no demuestra una filtración de
credenciales reales. La prueba usa únicamente marcadores de test y no crea un
pool, carga certificados ni abre conexiones.

La separación actual es coherente: el controlador valida transporte, el servicio
transforma DTO, MyCourses aplica el caso de uso y el adaptador conserva los
filtros en SQL. Las reglas de acceso siguen en domain/application. H2 continúa
solo en test. No se añadieron librerías, capas de autenticación ni refactorizaciones
de contratos compartidos. Las paginaciones de cursos y registros tienen filtros
distintos; no se mezclaron sus DTO o reglas para eliminar semejanzas de estructura.

## Estado de funcionalidades

| Funcionalidad | Estado actual |
| --- | --- |
| GET /api/v1/status | Operativa, comportamiento PREPARATION preservado |
| Mis cursos con paginación y cuatro campos | Flujo offline implementado y probado; ruta bloqueada |
| Identidad académica real | Pendiente de fuente verificada y vínculo con usuario existente; sin login ni tokens |
| ReadGrades y ReadAttendance | Servicios internos probados; sin beans, controladores o adaptadores Oracle nuevos |
| Contratos públicos de notas y asistencia | Propuestas separadas, sin modificar MyGrades ni el OpenAPI vigente |
| TCPS y permisos actuales | Cuatro pruebas reales históricas preservadas; no repetidas en esta fase |
| Nuevo SQL paginado de cursos | Verificado offline con H2; compatibilidad y recorrido real en Oracle aún pendientes |
| Escrituras, migraciones y ampliación de permisos | Fuera del alcance de esta entrega |

## Seguridad y resiliencia

La configuración de autorización conserva denyAll para todas las rutas salvo
GET /api/v1/status. El perfil academic-courses permanece apagado por defecto y
no existe una fuente de identidad registrada. Una identidad creada solamente
en test tampoco consigue abrir la cadena real: responde 403. Solicitudes sin
identidad real con headers, parámetros o cuerpos que la simulan responden 401
antes de resolver repositorios. Las pruebas independientes del controlador
verifican además el rechazo del cuerpo y de parámetros no permitidos.

Se conserva el formato de error detail para 400, 401, 403, 500 y 503. Las
excepciones de conexión y lectura se traducen sin SQL, causas internas o valores
privados en la respuesta. No se convierten fallos en listas vacías ni se añade
un mecanismo de reintentos que pueda repetir autenticaciones fallidas.

Los tiempos actuales de OracleConfiguration no cambiaron: conexión Oracle de
5000 ms, lectura de 10000 ms, espera del pool de 10000 ms e inicialización de
1000 ms. El pool mantiene máximo 3 y mínimo inactivo 0. Estos valores necesitan
validación de red real antes de ajustarse. Un timeout de conexión no acredita
un fallo de handshake TLS; certificate_required sigue requiriendo diagnóstico
del handshake y no se resuelve aumentando tiempos ni desactivando validación.

La protección de logs corresponde a la configuración actual. No autoriza activar
DEBUG/TRACE explícito en estos paquetes ni JSSE fuera de una sesión diagnóstica
privada revisada. Los registros privados históricos se conservan ignorados y
no se certifican libres de secretos ni aptos para publicar.

## Propuestas para Vaadin y Android

La [propuesta de cursos](../api/proposals/my-courses-v1.openapi.json) conserva
GET /api/v1/me/cursos con id, codigo, nombre y activo. La
[propuesta de registros](../api/proposals/academic-records-v1.openapi.json)
añade únicamente especificaciones de estas posibles rutas:

| Ruta propuesta | Destino y condición futura |
| --- | --- |
| GET /api/v1/me/cursos/{courseId}/notas | Estudiante autenticado; destino derivado del servidor y matrícula vigente |
| GET /api/v1/me/cursos/{courseId}/asistencias | Estudiante autenticado; destino derivado del servidor y matrícula vigente |
| GET /api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas | Profesor asignado; usuario destino matriculado |
| GET /api/v1/cursos/{courseId}/estudiantes/{studentUserId}/asistencias | Profesor asignado; usuario destino matriculado |

studentUserId es un destino de consulta, nunca la identidad del actor ni el ID
del perfil ESTUDIANTES. El futuro controlador deberá aplicar la restricción de
rol de la ruta además de llamar al caso de uso; la regla administrativa interna
de AcademicAccess no se publica en esta propuesta.

Cada nota propuesta contiene id, evaluacionId y nota, preservando null. Cada
asistencia contiene id, sesionId y estado. Se omiten de los elementos los IDs
internos de alcance, promedios, nombres inventados y datos biométricos. Las páginas
mantienen items, limit, hasNext y nextAfterId, con orden por ID y límite de 1 a
100. No hay DTO compartidos nuevos ni handlers para estas cuatro rutas.

Los controles de propuestas validan JSON, referencias locales, estados de
implementación y límites de parámetros/respuestas. No sustituyen una validación
formal completa de OpenAPI ni pruebas de clientes o endpoints aún inexistentes.

## Decisiones que deben acordar Jesús Rose e I1

| Decisión | Alcance pendiente |
| --- | --- |
| Autenticación real | Fuente, validación, vínculo con USUARIOS.ID existente y ciclo de credenciales/sesiones |
| Rutas y campos | Versión, nombres y mapeo de las nuevas respuestas sin romper clientes actuales |
| Roles y destinos | Separación de lecturas propias, profesor asignado y eventual administración |
| Notas | Visibilidad de pendientes/publicadas y eventual cálculo de promedios, sin inventarlos ahora |
| Asistencia | Significado de TARDE/TARDANZA y necesidad futura de fechas o períodos |
| Oracle | Proyecciones mínimas propuestas, privacidad y autorización independiente de cualquier SELECT adicional |
| Ensayos reales | Disponibilidad del servidor, datos e identidades existentes aprobados; nuevos recorridos de solo lectura |

Estos acuerdos condicionan publicar e integrar. El backend interno y sus pruebas
pueden seguir desarrollándose sin esperar una conexión Oracle.

## Pruebas e inventario de esta fase

La compilación se ejecutó con mvnw.cmd -o -B -pl backend -am verify, Java 21,
perfil de preparación y sin oracle-readonly-it. Los XML nuevos de Surefire
confirman:

| Módulo | Ejecutadas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 28 | 0 | 0 | 0 |
| oracle-adapter | 24 | 0 | 0 | 0 |
| backend | 32 | 0 | 0 | 0 |
| Total | 98 | 0 | 0 | 0 |

Las cuatro pruebas añadidas cubren entradas ambiguas, cuerpos GET, timeouts sin
reintentos y privacidad de logs. Se amplió la prueba existente de seguridad para
combinar headers Bearer/usuario/rol con un cuerpo falsificado. No se duplicaron
las pruebas anteriores de autorización o paginación para aumentar el total.

También pasaron los controles de propuestas y estructura. El JAR no contiene H2,
fixtures, librerías de test ni el motor de validación retirado. El XML histórico
de Failsafe conserva sus cuatro éxitos y no cuenta como ejecución nueva.

Archivos nuevos:

- [academic-records-v1.openapi.json](../api/proposals/academic-records-v1.openapi.json)
- [BackendLoggingTest.java](../backend/src/test/java/pe/monitorcampus/backend/BackendLoggingTest.java)
- [verify-api-proposals.ps1](../scripts/verify-api-proposals.ps1)
- [review-checkpoint.ps1](../scripts/review-checkpoint.ps1)
- [FASE5_ESTABILIZACION_BACKEND.md](FASE5_ESTABILIZACION_BACKEND.md)

Archivos modificados:

- [my-courses-v1.openapi.json](../api/proposals/my-courses-v1.openapi.json)
- [MyCoursesController.java](../backend/src/main/java/pe/monitorcampus/backend/MyCoursesController.java)
- [MyCoursesHttpFlowTest.java](../backend/src/test/java/pe/monitorcampus/backend/MyCoursesHttpFlowTest.java)
- [MyCoursesSecurityTest.java](../backend/src/test/java/pe/monitorcampus/backend/MyCoursesSecurityTest.java)
- [backend/pom.xml](../backend/pom.xml)
- [application.yml](../backend/src/main/resources/application.yml)
- [verify-structure.ps1](../scripts/verify-structure.ps1)
- [api/README.md](../api/README.md)
- [AVANCE_BACKEND_OFFLINE.md](AVANCE_BACKEND_OFFLINE.md)
- [PREPARACION_NOTAS_ASISTENCIA.md](PREPARACION_NOTAS_ASISTENCIA.md)
- [PROPUESTA_AUTENTICACION_MIS_CURSOS.md](PROPUESTA_AUTENTICACION_MIS_CURSOS.md)

## Revisión de Git y checkpoint

Se inspeccionaron status, diff, índice y candidatos incluidos los archivos nuevos.
La revisión de nombres de artefactos privados y búsqueda heurística de secretos
no encontró hallazgos; el índice está vacío. La revisión enumera los ignorados
sin mostrar sus valores ni publicar sus contenidos. Se verifican las reglas
para logs, truststores, claves, archivos de entorno y carpetas privadas.

Los resultados locales de revisión quedan en .runtime, que permanece ignorado.
El análisis no revisa todo el historial Git ni acredita todos los formatos de
secreto posibles. Las fixtures revisadas de esta preparación contienen solo
datos sintéticos y no forman cuentas o credenciales de producción.

La rama está lista para guardar un checkpoint de desarrollo revisado que conserve
estas propuestas como pendientes. No hay staging, commit, push o merge realizados.
Oracle, permisos, certificados, truststore, módulos de compañeros y contratos
compartidos vigentes no se modificaron en esta fase.
