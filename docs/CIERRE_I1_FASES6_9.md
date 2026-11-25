# Cierre independiente de I1 en fases 6 a 9

Este documento conserva la evidencia histórica del 21/11. Para el estado actual
y los pendientes concretos, véase [integración preparada I1](CIERRE_I1_INTEGRACION_PREPARADA.md).

21 de noviembre de 2026. Rama `i1/backend-oracle-integracion`, a partir del
checkpoint local `e5e92a2`. La preparación independiente de estas fases está
implementada y validada offline: BUILD SUCCESS con Java 21.0.13 y 119 pruebas,
sin fallos, errores ni omisiones. No se hizo un nuevo commit ni push.

El backend aún no ofrece autenticación real ni una API académica habilitada.
Ese cierre de integración requiere las decisiones y ensayos que se detallan
abajo. No se presenta la preparación como una entrega productiva completa de I1.

## Cumplimiento por responsabilidad

| Responsabilidad I1 | Resultado verificable | Estado y límite |
| --- | --- | --- |
| Backend Spring Boot | Arranque de preparación, estado y separación controlador/servicio/aplicación/repositorio preservados | Implementado; `/api/v1/status` no cambió |
| Mis cursos | Flujo completo offline, cuatro campos, paginación por ID, filtros y autorización | Implementado offline; ruta bloqueada, nuevo SQL paginado pendiente de ensayo Oracle |
| Identidad y sesión | Política temporal, emisor/audiencia, sesión vigente, vínculo exacto, usuario y rol actuales | Preparado; no hay verificador, registro real de vínculos/sesiones ni beans de autenticación |
| Reglas académicas | Lectura propia de estudiante y de estudiante asignado para profesor, sin acceso cruzado | Implementadas offline para notas/asistencia; sin endpoints ni consultas Oracle nuevas |
| Errores y resiliencia | 400/401/403/500/503 sanitizados; indisponibilidad de identidad no se convierte en acceso permitido | Implementado en la preparación de cursos; sin reintentos de credenciales |
| Oracle | Adaptador de cursos restringido a las seis vistas; pruebas TCPS históricas preservadas | Conexión anterior validada; sin acceso real durante estas fases |
| Contratos y clientes | Propuestas, ejemplos rotulados, lectura Jackson/Gson y bytecode Java 17 | Preparados; sin cambiar contratos vigentes ni fuentes de Vaadin/Android |
| Configuración y despliegue | Revisión de loopback, perfiles, secretos, logs, TCPS y límites | Documentado; infraestructura, autenticación y apertura requieren revisión posterior |

## Fase 6 de autenticación

El paquete `application.identity` contiene `VerifiedAcademicActorProvider` y
sus modelos y puertos. Parte de una sesión verificada por un futuro proveedor;
no interpreta credenciales ni crea un login. Comprueba política explícita,
revocación/estado actual, vínculo exacto `(issuer, subject)` y usuario académico
activo con rol conocido. Revalida la expiración después de resolver dependencias.

No se seleccionan valores de producción para proveedor, audiencia, duración o
registro. El acceso falla si falta una dependencia, sesión o vínculo. Las claves
no se normalizan ni se deducen de email o datos HTTP. Los mensajes de error y
representaciones diagnósticas no exponen sus valores. La
[preparación de identidad](AUTENTICACION_I1_PREPARACION.md) define la frontera
que deberá satisfacer el adaptador real.

## Fase 7 de servicios académicos

Mis cursos conserva su implementación y pruebas anteriores. ReadGrades y
ReadAttendance incorporan `readOwn` y `readAssignedStudent`, que fijan el rol y
el origen del destino antes de resolver matrícula y asignación. Reutilizan los
controles existentes de página, orden, alcance y errores; el método interno
anterior `execute` conserva su política y no publica administración.

No se transforman notas nulas, calculan promedios ni fusionan estados de
asistencia. La política de publicación de notas sigue sin decidirse. Las cuatro
proyecciones Oracle candidatas y los SELECT que habría que aprobar permanecen
documentados en [preparación de notas y asistencia](PREPARACION_NOTAS_ASISTENCIA.md).
No se crearon vistas ni adaptadores para ellas; las tablas base siguen fuera
del alcance autorizado.

## Fase 8 de integración

La [guía de API y despliegue](INTEGRACION_I1_API_DESPLIEGUE.md) reúne rutas,
reglas, errores y condiciones de activación. El
[paquete de ejemplos](../api/proposals/examples/academic-read-examples.json)
contiene solo datos sintéticos. Las propuestas de registros identifican ahora
los métodos internos específicos de cada rol; sus estados siguen siendo
`PROPOSED_NOT_IMPLEMENTED`.

Las pruebas de consumo comparan el JSON del DTO real de cursos con los ejemplos,
comprueban IDs de 64 bits, UTF-8, cursos inactivos, páginas vacías y cursores nulos.
Gson 2.13.2 coincide con el lector declarado por Android y solo se agrega a
dependencias de test. La proyección Jackson de consumidor existe solo en test.
No se ejecutaron compilaciones de aplicaciones Vaadin/Android ni se afirma que
esa integración de pantalla o autenticación esté terminada.

## Fase 9 de verificación

La última compilación completa usó `mvnw.cmd -o -B -pl backend -am verify`, sin
perfil Oracle o Failsafe y con variables privadas retiradas del proceso de
pruebas. Los XML nuevos de Surefire confirman:

| Módulo | Pruebas | Fallos | Errores | Omisiones |
| --- | ---: | ---: | ---: | ---: |
| contracts | 4 | 0 | 0 | 0 |
| domain | 10 | 0 | 0 | 0 |
| application | 43 | 0 | 0 | 0 |
| oracle-adapter | 24 | 0 | 0 | 0 |
| backend | 38 | 0 | 0 | 0 |
| Total | 119 | 0 | 0 | 0 |

La fase 6 verificó 110 pruebas del reactor backend. Después, la fase 7 verificó
57 pruebas de contracts/domain/application y la fase 8 verificó el reactor
completo con 119. Se informa el último total, sin sumar ejecuciones repetidas.
Las 21 pruebas nuevas respecto al checkpoint cubren 11 riesgos de identidad,
4 entradas de lectura por rol, 5 comprobaciones de contrato y el nuevo error
de indisponibilidad de identidad. Las pruebas anteriores de aislamiento,
autorización HTTP, logs y fallos Oracle offline siguen aprobadas.

También pasaron 762 controles de propuestas, 1151 de metadatos, 106 de acceso a
cursos, 11 de plantillas privadas y 23 de estructura. Son comprobaciones estáticas
complementarias; no se cuentan como pruebas JUnit ni como consultas Oracle.
El JAR generado no contiene Gson, H2 o bibliotecas/clases de test. El XML
histórico de Failsafe conserva sus cuatro éxitos y no se actualizó en este build.

## Decisiones exactas para Jesús Rose e I1

| ID | Decisión o entrega requerida | Coordinación | Condición para darla por resuelta |
| --- | --- | --- | --- |
| D1 | Proveedor y mecanismo real de identidad | I1, Jesús y Rose | Fuente y tipo de credencial aprobados; sin autenticación simulada |
| D2 | Emisor, audiencia, claves, vigencia máxima y política de reloj | I1 y responsable del proveedor | Configuración explícita y pruebas con credenciales válidas, expiradas e inválidas |
| D3 | Fuente y gobierno del vínculo exacto con USUARIOS.ID | I1 y Jesús, revisión de Rose | Procedencia aprobada, unicidad por emisor/sujeto, deshabilitación y usuario existente; sin autoalta |
| D4 | Identificador, estado, revocación, logout y renovación de sesión | I1, Jesús y Rose | Registro o mecanismo verificable, comportamiento ante caída y aislamiento entre sesiones |
| D5 | Manejo de credenciales en Vaadin y Android | Rose con I1; Jesús con I1 | Ciclo de sesión de cada cliente y transporte HTTPS definidos; sin credenciales Oracle en UI |
| D6 | Contrato versionado de cursos y paginación | I1, Rose y Jesús | Aprobar cuatro campos, ruta, filtro, cursor, nulos, errores e IDs de 64 bits; mantener contrato anterior |
| D7 | Visibilidad de notas | I1, Jesús y Rose | Definir pendientes/publicadas, historial y posibles promedios antes de exponerlos; determinar datos autorizados necesarios |
| D8 | Semántica y campos de asistencia | I1, Jesús y Rose | Resolver TARDE/TARDANZA y necesidad de fechas o períodos sin inferir datos |
| D9 | Vistas mínimas y nuevos SELECT para notas/asistencia | I1 y Jesús | Proyecciones y privacidad aprobadas, tablas base denegadas y revisión explícita del test que hoy exige exactamente seis permisos |
| D10 | Identidades y datos existentes para ensayos reales | Jesús e I1 | Autorización de una ventana de solo lectura que pruebe cursos, aislamiento y nuevo SQL paginado; sin crear datos ahora |
| D11 | Destino de despliegue, HTTPS, proxy y orígenes CORS | I1, Rose y Jesús | Configuración de secretos y transporte revisada; no abrir rutas mediante comodines o desactivar seguridad |
| D12 | Activación e integración de cada cliente | I1, Rose y Jesús | Pruebas negativas reales, compilaciones de clientes, tratamiento de indisponibilidad y revisión de apertura por separado |

## Archivos de esta continuación

Los siguientes son los archivos de producto, test y documentación pendientes
respecto al checkpoint. Los logs y auxiliares locales permanecen ignorados en
`.runtime`; no forman parte de esta lista ni se prepararon para un commit.

```text
A api/proposals/examples/academic-read-examples.json
M api/proposals/academic-records-v1.openapi.json
M api/README.md
A application/src/main/java/pe/monitorcampus/application/identity/ExternalSubject.java
A application/src/main/java/pe/monitorcampus/application/identity/VerifiedSession.java
A application/src/main/java/pe/monitorcampus/application/identity/VerifiedSessionSource.java
A application/src/main/java/pe/monitorcampus/application/identity/AcademicIdentityLinks.java
A application/src/main/java/pe/monitorcampus/application/identity/SessionStateQueries.java
A application/src/main/java/pe/monitorcampus/application/identity/AcademicIdentityPolicy.java
A application/src/main/java/pe/monitorcampus/application/identity/AcademicIdentityUnavailable.java
A application/src/main/java/pe/monitorcampus/application/identity/VerifiedAcademicActorProvider.java
M application/src/main/java/pe/monitorcampus/application/AcademicReadAuthorizer.java
M application/src/main/java/pe/monitorcampus/application/ReadGrades.java
M application/src/main/java/pe/monitorcampus/application/ReadAttendance.java
A application/src/test/java/pe/monitorcampus/application/identity/VerifiedAcademicActorProviderTest.java
A application/src/test/java/pe/monitorcampus/application/AcademicRecordRoutesTest.java
M backend/pom.xml
M backend/src/main/java/pe/monitorcampus/backend/AcademicApiExceptionHandler.java
M backend/src/test/java/pe/monitorcampus/backend/BackendBoundaryTest.java
M backend/src/test/java/pe/monitorcampus/backend/MyCoursesControllerTest.java
A backend/src/test/java/pe/monitorcampus/backend/ProposedApiCompatibilityTest.java
A docs/AUTENTICACION_I1_PREPARACION.md
A docs/INTEGRACION_I1_API_DESPLIEGUE.md
A docs/CIERRE_I1_FASES6_9.md
M docs/PROPUESTA_AUTENTICACION_MIS_CURSOS.md
M docs/PREPARACION_NOTAS_ASISTENCIA.md
M docs/AVANCE_BACKEND_OFFLINE.md
M scripts/verify-api-proposals.ps1
```

## Estado de seguridad y entrega

El código de producción no añade verificadores falsos, credenciales, filtros
de autenticación o beans de identidad. La cadena real conserva `denyAll` salvo
GET `/api/v1/status`; el perfil académico sigue apagado y notas/asistencia no
tienen controladores. Se conservan TCPS, el truststore y la corrección TLS_VERSION.

Los contratos compartidos, módulos de compañeros, configuración Oracle y
ramas permanecen intactos. Los cambios están sin staging, commit o push. Antes
de guardarlos en otro checkpoint se requiere una revisión y autorización
independientes. La búsqueda local de secretos es heurística; no certifica todo
el historial Git ni el contenido de trazas privadas ignoradas.
