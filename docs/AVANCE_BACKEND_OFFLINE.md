# Avance offline del backend

21 de noviembre de 2026. Rama i1/backend-oracle-integracion.

Este informe corresponde al cierre de las fases 1 a 4 de preparación offline.
El resultado de ese cierre fue BUILD SUCCESS con Java 21 y 94 pruebas aprobadas, sin
fallos, errores ni omisiones. Esta entrega continúa la preparación anterior
de 66 pruebas; el inventario siguiente corresponde solo a esta continuación.

El estado actual y la estabilización posterior están en el [informe de fase 5](FASE5_ESTABILIZACION_BACKEND.md),
con 98 pruebas offline aprobadas y las propuestas de integración pendientes.

## Funcionalidades preparadas

Mis cursos recorre MyCoursesController, MyCoursesService, MyCourses, los puertos
académicos y el repositorio paginado existente. El servicio HTTP transforma la
página al DTO de cuatro campos sin duplicar la autorización. Conserva orden
por ID, límites de 1 a 100 y las restricciones por matrícula o asignación.

Los errores de cursos mantienen el contrato `{detail}` para 400, 401, 403, 500
y 503. AcademicApiExceptionHandler está limitado al controlador de cursos.
Las respuestas no incorporan mensajes de excepciones, SQL o credenciales. Un
argumento inválido dentro del repositorio se trata como error interno; los
parámetros inválidos del cliente continúan respondiendo 400.

Las pruebas HTTP verifican JSON exacto, continuidad de páginas, aislamiento
de estudiantes y profesores, identidad ausente o no vinculada, usuarios
inactivos y fallos de lectura. Los dobles de identidad y datos solo están en
src/test. Otra prueba conserva los filtros de seguridad reales e inserta una
identidad de test para demostrar que denyAll continúa denegando el acceso.

ReadGrades y ReadAttendance preparan lecturas internas con autorización,
comprobación de alcance y paginación acotada. No tienen adaptadores JDBC,
beans, controladores ni contratos REST. La [preparación de notas y asistencia](PREPARACION_NOTAS_ASISTENCIA.md)
describe las reglas y las cuatro proyecciones Oracle candidatas sin crearlas.

## Estado de las rutas

| Ruta o funcionalidad | Estado |
| --- | --- |
| GET /api/v1/status | Operativa con el comportamiento PREPARATION anterior |
| GET /api/v1/me/cursos | Propuesta implementada para preparación; perfil apagado por defecto y seguridad denegada |
| Notas | Servicio interno; sin endpoint ni acceso Oracle nuevo |
| Asistencia | Servicio interno; sin endpoint ni acceso Oracle nuevo |
| Login y emisión de tokens | Sin implementar |

No se acepta un usuario o rol aportado por el cliente como identidad. La
autenticación real sigue siendo un requisito para abrir rutas. La
[propuesta de autenticación y cursos](PROPUESTA_AUTENTICACION_MIS_CURSOS.md)
conserva los acuerdos pendientes con I4 e I5 sin cambiar contratos compartidos.

## Verificación realizada

Cada etapa se compiló y probó con Java 21 mediante
`mvnw.cmd -o -B -pl backend -am verify`, sin el perfil oracle-readonly-it.
Las cifras de esta tabla corresponden a cada ejecución, no se suman entre sí.

| Etapa | Pruebas | Fallos | Errores | Omisiones | Resultado |
| --- | ---: | ---: | ---: | ---: | --- |
| Flujo REST de cursos | 66 | 0 | 0 | 0 | BUILD SUCCESS |
| Errores y seguridad | 67 | 0 | 0 | 0 | BUILD SUCCESS |
| Flujo HTTP offline | 75 | 0 | 0 | 0 | BUILD SUCCESS |
| Servicios internos y revisión final | 94 | 0 | 0 | 0 | BUILD SUCCESS |

Los XML nuevos de Surefire confirman la ejecución final:

| Módulo | Pruebas aprobadas |
| --- | ---: |
| contracts | 4 |
| domain | 10 |
| application | 28 |
| oracle-adapter | 24 |
| backend | 28 |

También pasaron los 1151 controles de metadatos, 106 de acceso a cursos, 11 de
plantillas de acceso privado y 22 estructurales. Son comprobaciones locales;
no ejecutan SQL Oracle. El JAR final no contiene H2, librerías ni fixtures de
test. Las consultas SQL probadas con H2 no acreditan compatibilidad Oracle.

Las cuatro pruebas JDBC históricas y la corrección TLS_VERSION se conservaron.
Su informe Failsafe no cambió y no forma parte de las 94 pruebas offline.
Esta entrega no accedió a Oracle ni cambió certificados, truststore o permisos.

## Archivos creados

| Módulo | Archivo |
| --- | --- |
| application | [AcademicAuthenticationRequired.java](../application/src/main/java/pe/monitorcampus/application/AcademicAuthenticationRequired.java) |
| application | [AcademicReadAuthorizer.java](../application/src/main/java/pe/monitorcampus/application/AcademicReadAuthorizer.java) |
| application | [AcademicReadScope.java](../application/src/main/java/pe/monitorcampus/application/AcademicReadScope.java) |
| application | [AcademicRecordAccessQueries.java](../application/src/main/java/pe/monitorcampus/application/AcademicRecordAccessQueries.java) |
| application | [AcademicRecordPage.java](../application/src/main/java/pe/monitorcampus/application/AcademicRecordPage.java) |
| application | [AcademicRecordPageRequest.java](../application/src/main/java/pe/monitorcampus/application/AcademicRecordPageRequest.java) |
| application | [AttendanceQueries.java](../application/src/main/java/pe/monitorcampus/application/AttendanceQueries.java) |
| application | [GradeQueries.java](../application/src/main/java/pe/monitorcampus/application/GradeQueries.java) |
| application | [ReadAttendance.java](../application/src/main/java/pe/monitorcampus/application/ReadAttendance.java) |
| application | [ReadGrades.java](../application/src/main/java/pe/monitorcampus/application/ReadGrades.java) |
| application test | [AcademicRecordsTest.java](../application/src/test/java/pe/monitorcampus/application/AcademicRecordsTest.java) |
| backend | [AcademicApiExceptionHandler.java](../backend/src/main/java/pe/monitorcampus/backend/AcademicApiExceptionHandler.java) |
| backend | [AcademicErrorResponses.java](../backend/src/main/java/pe/monitorcampus/backend/AcademicErrorResponses.java) |
| backend | [MyCoursesService.java](../backend/src/main/java/pe/monitorcampus/backend/MyCoursesService.java) |
| backend test | [MyCoursesHttpFlowTest.java](../backend/src/test/java/pe/monitorcampus/backend/MyCoursesHttpFlowTest.java) |
| domain | [AttendanceStatus.java](../domain/src/main/java/pe/monitorcampus/domain/AttendanceStatus.java) |
| docs | [PREPARACION_NOTAS_ASISTENCIA.md](PREPARACION_NOTAS_ASISTENCIA.md) |
| docs | [AVANCE_BACKEND_OFFLINE.md](AVANCE_BACKEND_OFFLINE.md) |

## Archivos modificados

| Módulo | Archivo |
| --- | --- |
| application | [MyCourses.java](../application/src/main/java/pe/monitorcampus/application/MyCourses.java) |
| backend | [CoursesPreparationConfiguration.java](../backend/src/main/java/pe/monitorcampus/backend/CoursesPreparationConfiguration.java) |
| backend | [MyCoursesController.java](../backend/src/main/java/pe/monitorcampus/backend/MyCoursesController.java) |
| backend | [SecurityConfiguration.java](../backend/src/main/java/pe/monitorcampus/backend/SecurityConfiguration.java) |
| backend test | [MyCoursesControllerTest.java](../backend/src/test/java/pe/monitorcampus/backend/MyCoursesControllerTest.java) |
| backend test | [MyCoursesSecurityTest.java](../backend/src/test/java/pe/monitorcampus/backend/MyCoursesSecurityTest.java) |
| backend test | [BackendBoundaryTest.java](../backend/src/test/java/pe/monitorcampus/backend/BackendBoundaryTest.java) |
| domain | [AcademicAccess.java](../domain/src/main/java/pe/monitorcampus/domain/AcademicAccess.java) |
| domain test | [AcademicAccessTest.java](../domain/src/test/java/pe/monitorcampus/domain/AcademicAccessTest.java) |
| docs | [PROPUESTA_AUTENTICACION_MIS_CURSOS.md](PROPUESTA_AUTENTICACION_MIS_CURSOS.md) |
| api | [README.md](../api/README.md) |

Son 18 archivos nuevos y 11 modificados respecto al inicio de esta continuación.
Los archivos ya pendientes de la preparación anterior permanecen en la rama y
no se atribuyen de nuevo a esta entrega. No hay commit ni push.

## Decisiones para publicar e integrar

I1, Rose y Jesús deben acordar la fuente de identidad y su vínculo con usuarios
académicos existentes, el manejo de credenciales o sesiones en cada cliente y
la ruta y respuesta versionadas de cursos. Para notas y asistencia hacen falta
campos públicos, reglas de publicación y estados, proyecciones Oracle revisadas
y una autorización separada para cualquier nuevo SELECT.

Los servicios y pruebas internos quedan disponibles para continuar el backend.
La publicación HTTP y la validación de los nuevos recorridos contra Oracle
requieren esos acuerdos y ensayos posteriores de solo lectura autorizados.

## Continuación de fases 6 a 9

El [informe de cierre independiente I1](CIERRE_I1_FASES6_9.md) actualiza este
inventario después del checkpoint local de fases anteriores. La última
verificación completa tiene BUILD SUCCESS con Java 21 y 119 pruebas offline,
sin fallos, errores ni omisiones. Las cifras anteriores describen sus respectivas
etapas; no se suman como si fueran ejecuciones de casos diferentes.

Se preparó un proveedor interno de identidad verificada con vigencia de sesión,
vínculo exacto y puertos de revocación sin implementación o registro de producción.
Notas y asistencia incorporan entradas separadas por rol y destino. Se añadieron
ejemplos sintéticos, pruebas de consumo Jackson/Gson y una guía de despliegue.
Las rutas académicas siguen cerradas y los contratos compartidos vigentes no
cambiaron. Oracle no se contactó y las cuatro pruebas JDBC históricas se conservan.
