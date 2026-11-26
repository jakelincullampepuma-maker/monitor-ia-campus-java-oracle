# Propuesta de integración del laboratorio DL con I1

Estado al 25 de noviembre de 2026. D7 entrega un laboratorio local en `dl/`. La composición con Spring Boot y los contratos compartidos requieren aprobación de Jakelin (I1).

Revisión D8. La aplicación Swing es otro consumidor local de `SyntheticLaboratory`. Conserva los tipos del puerto propuesto y permite elegir muestras de un catálogo fijo verificado. Las selecciones adicionales de la ventana no amplían los DTO HTTP ni el catálogo público propuesto. La evidencia histórica queda en la aplicación local. La preparación de modelos sigue siendo explícita e independiente del transporte.

## Arquitectura verificada

```mermaid
flowchart LR
  B[backend Spring Boot] --> A[application]
  B --> C[contracts Java 17]
  B --> O[oracle-adapter opt-in]
  O --> A
  A --> D[domain]
  D --> C
  L[dl · laboratorio local] --> A
  L --> E[DJL API · motores CPU por perfil]
```

Las flechas apuntan a la dependencia. El POM raíz agrega ocho módulos Maven. Android usa Gradle. `application` contiene `CourseQueries` y `ModelAvailability`. Esta última admite `PENDING`, `EXPERIMENTAL` y `VALIDATED`, con `activated=false` obligatorio. `AcademicAccess` vive en `domain`. `ApiStatus`, `CampusRole` y `LoginRequest` son DTO/tipos existentes de `contracts`. El backend de I3 publica `GET /api/v1/status` con `PREPARATION` y los tres indicadores apagados. Su filtro permite esa consulta y deniega las demás. El OpenAPI base también reseña login, usuarios, cursos, notas, chat, preferencias, recomendaciones y alertas como contratos de preparación. Ninguno se da por implementado a partir del PDF.

La consulta remota mostró `main`, I2, I3, I4 e I5 en `477137b`. I1 llegó a `3531841`, con migración, acceso JDBC de lectura por vistas y prueba TCPS en la rama de I1. Entre los archivos productivos auditados de `backend/src/main`, `application`, `domain`, `contracts` y `api`, su diferencia frente a `main` se limitó a `application-oracle.yml`. El controlador y el filtro de estado siguen siendo los de la base. La rama `integracion/i4-figma-vaadin` llegó a `3f60a40`, con vistas y puertos locales de preparación. Esas vistas se apoyan en datos de demostración y mantienen pendiente la conexión académica autenticada. La auditoría leyó los objetos de Git sin ejecutar los cambios Oracle ni incorporar ramas.

## Arquitectura propuesta para aprobación

```mermaid
flowchart LR
  Q[Operador autorizado] --> B[backend · seguridad y composición explícita]
  B --> A[application · puerto del laboratorio]
  B --> L[dl · adaptador del puerto]
  B --> C[contracts · DTO si se publica]
  L --> A
  L --> S[SyntheticLaboratory · muestras fijas]
  S --> E[Motores CPU opcionales]
  A --> D[domain]
  D --> C
```

`application` define un puerto Java libre de Spring, DJL, Vosk y tipos de `dl`. `dl` implementaría `DlLaboratoryAdapter`, que delegaría en `SyntheticLaboratory` y traduciría resultados. `backend` actuaría como raíz de composición y, mediante un perfil revisado por I1, dependería de `dl` y cerraría el adaptador al finalizar. La composición del adaptador no cargaría pesos. La apertura requeriría una acción de operador local independiente de HTTP. El proceso académico seguiría usando sus puertos actuales.

Se mantienen en `dl` los rasteres, archivos WAV, pesos, predictores, tensores, etiquetas internas, gramática, cajas de interés internas, duración de audio, transcripciones y detalle de diagnóstico. El transporte puede publicar nombre de componente, ID fijo de muestra, estado, motivo controlado, latencia, número de coincidencias, etiquetas de objetos o formas, etiqueta del dibujo, puntuación opcional e intención. Se omiten rutas, contenido multimedia, mensajes del motor, umbrales internos y datos académicos.

### Firmas Java propuestas para application

```java
public interface SyntheticLaboratoryPort {
    java.util.List<ComponentStatus> statuses();
    Outcome<FaceResult> detectFace(FaceFixture fixture);
    Outcome<ExpressionResult> classifyExpression(ExpressionFixture fixture);
    Outcome<ObjectResult> detectObjects(ObjectFixture fixture);
    Outcome<VoiceResult> recognizeCommand(VoiceFixture fixture);
    Outcome<FigureResult> classifyFigure(FigureFixture fixture);
}

enum Component { YUNET, EMOSCAN, YOLOX_S, VOICE, FIGURES }
enum FaceFixture { ILLUSTRATED_FACE_01 }
enum ExpressionFixture { DRAWN_EXPRESSION_01 }
enum ObjectFixture { BOTTLE_SCENE_01 }
enum VoiceFixture { TTS_COURSES_01 }
enum FigureFixture { GEOMETRIC_FIGURE_01 }
enum LabState { NOT_LOADED, READY, UNAVAILABLE, CLOSED }
enum LabError {
    INVALID_FIXTURE, MISSING_RESOURCE, INVALID_RESOURCE, INVALID_CONFIGURATION,
    ENGINE_UNAVAILABLE, COMPONENT_UNAVAILABLE, INFERENCE_ERROR, CLOSE_ERROR
}
enum VisibleExpression { SMILE, FROWN, NEUTRAL }
enum Shape { CIRCLE, TRIANGLE, SQUARE }
enum CommandIntent {
    SHOW_COURSES, SHOW_GRADES, SHOW_SCHEDULE, SHOW_ATTENDANCE, SHOW_RECOMMENDATIONS, HELP, UNKNOWN
}

record ComponentStatus(Component component, LabState state,
                       java.util.Optional<LabError> issue, ModelAvailability availability) {}
sealed interface Outcome<T> permits Success, Failure {}
record Success<T>(T value, long latencyNanos) implements Outcome<T> {}
record Failure<T>(LabError code, long latencyNanos) implements Outcome<T> {}
record FaceResult(int detectionCount) {}
record ExpressionResult(java.util.Optional<VisibleExpression> visibleExpression,
                        java.util.Optional<Double> confidence) {}
record ObjectResult(java.util.List<String> objectLabels) {}
record VoiceResult(CommandIntent intent) {}
record FigureResult(Shape label, double confidence) {}
```

Los tipos son un boceto de `application` y se separarían en archivos o tipos anidados durante la integración. Si I1, I4 e I5 acuerdan compartir DTO HTTP, `contracts` los representaría con clases Java 17 sin records, rutas ni dependencias de motor. La lista vacía de hallazgos, la abstención de EmoScan y la intención `UNKNOWN` son resultados válidos. `READY` se traduce a `ModelAvailability(EXPERIMENTAL, false)`. Los estados restantes mantienen `PENDING, false`. Un error de inferencia afecta a la invocación. Un error de cierre bloquea reapertura de ese componente en la misma fachada. Los códigos del puerto son una propuesta, diferenciados de los `InferenceResult` e `Issue` locales.

### Transporte opcional con aprobación de I1

La entrega local cubre la fase. Si el equipo necesita transporte en una fase posterior, se propone `POST /api/v1/lab/dl/{component}/runs` con JSON de un único `fixtureId` del catálogo. Una consulta de estado autenticada `GET /api/v1/lab/dl/components` reutilizaría la lista del puerto. El cuerpo rechazaría multipart, Base64, URLs, rutas locales y campos desconocidos. Ejemplos sintéticos:

```json
{"fixtureId":"TTS_COURSES_01"}
```

```json
{"component":"VOICE","fixtureId":"TTS_COURSES_01","state":"READY","activated":false,"latencyNanos":12000000,"result":{"intent":"SHOW_COURSES"}}
```

```json
{"component":"FIGURES","state":"UNAVAILABLE","code":"COMPONENT_UNAVAILABLE"}
```

Propuesta de HTTP para revisión. `400` para ID o entrada inválida, `401` sin autenticación, `403` sin permiso, `413` por tamaño, `429` por cuota, `503` por indisponibilidad y `500` con código estable para fallo de inferencia. Las respuestas de error se alinearán con el formato seguro que confirme I1. Por defecto queda denegado. Requeriría identidad verificada en Spring Security, HTTPS y permiso dedicado a operadores del laboratorio, separado de roles académicos. El backend aplicaría el permiso a cada operación. Nunca se obtendría rol, permisos o identidad del cuerpo. Usar CSRF conforme al transporte acordado y aplicar una lista de valores permitidos. Propuesta inicial de límites para validar con I1: JSON de hasta 1 KiB, 6 ejecuciones/minuto por operador, 1 ejecución global simultánea y 5 s de espera del cliente. Un timeout no cancela de forma segura una llamada nativa en curso. Mantener ocupada la plaza hasta que termine y validar eventual aislamiento de proceso. Auditar evento, componente, código y duración, sin contenido, credenciales, rutas ni transcripciones.

### Gestión de modelos y restricciones

El operador selecciona artefactos fijados en un directorio local de confianza, de solo lectura para el servicio y sin escritura por clientes. La configuración se valida al abrir cada componente. El backend propuesto no permitiría suministrar rutas o subir modelos por HTTP. Resolver y verificar rutas locales antes de usar, conservar catálogo de versiones, hashes y avisos, verificar memoria bajo carga y autorizar cada perfil. Vosk lee su árbol verificado mediante una biblioteca que vuelve a abrir archivos. El directorio debe ser inmutable para los actores concurrentes durante verificación y apertura. La voz entrega intenciones sin despachar acciones. La identificación y prueba de vida siguen como contratos experimentales sin adaptador. Se excluyen vigilancia, tracking, inferencia psicológica y datos de personas.

## Responsabilidades, archivos y aceptación

| Responsable | Trabajo sujeto a coordinación | Archivos candidatos |
|---|---|---|
| Fabián (I3) | Mantener catálogo sintético, hashes y evidencias, medir memoria y latencia, implementar el adaptador tras acordar el puerto. | `dl/`, documentación del laboratorio. |
| Jakelin (I1) | Aprobar puerto, estado, perfiles, límites, políticas de seguridad y composición. Coordinar revisión de dependencias y despliegue aislado. | `application/src/main/java/pe/monitorcampus/application/lab/`, `backend/pom.xml`, configuración y pruebas en `backend/`. |
| I1 con I4 e I5 | Aprobar versión y representación HTTP y clientes, solo si se decide publicar. Acordar errores, autenticación, transporte y manejo de indisponibilidad. | `contracts/`, `api/openapi.json`, `web/` y `android/` en sus ramas respectivas. |
| I1 con I3 | Revisar POM compartido solo si se cambia la política de versiones o perfiles. | `pom.xml` raíz, si resulta necesario. |

Verificar reactor y dependencias con y sin perfiles. Agregar pruebas de mapeo de cada resultado y error a DTO, seguridad negativa y autorización explícita, cierre del contexto sin cargar motores, y un arranque de prueba aislado con modelos locales. Probar 400/401/403/413/429/503 y campos o fixtureIDs no permitidos. Simular fallos de motor y de cierre, verificar aislamiento del flujo académico, ausencia de Oracle y de nuevos endpoints con el perfil deshabilitado. Hacer pruebas de contrato con I4 e I5 antes de conectar vistas. La primera demostración visual puede consumir las evidencias locales, con casos de éxito, abstención e indisponibilidad etiquetados y sin autenticación simulada como si fuese real.
