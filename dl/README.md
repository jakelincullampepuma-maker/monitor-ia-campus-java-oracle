# Inferencia experimental · I3

Fabián (I3) es responsable del diseño de inferencia, la visión experimental y la evaluación de motores y modelos en Java. D7 coordina los experimentos de visión, voz y figuras en un laboratorio local con muestras fijas y prepara la propuesta de integración con I1.

## Arquitectura

```mermaid
flowchart LR
    CLI["Demostración Java"] --> L["SyntheticLaboratory"]
    L --> F["Catálogo de muestras sintéticas"]
    L --> P["Sesiones independientes por componente"]
    P --> E["YuNet · EmoScan · YOLOX-S · Vosk · Figuras"]
    L --> A["ModelAvailability de application"]
```

Los cuatro contratos de visión iniciales usan `SyntheticImage` e `InferenceResult`. Objetos, voz y figuras tienen tipos específicos. `DjlCandidate` conserva su API y, al recibir un `ai.djl.Model` externo, expone su nombre y el estado `ModelAvailability("dl", EXPERIMENTAL, false)`. El laboratorio usa ese contrato de estado de `application` y mantiene las sesiones y los resultados propios de `dl/`.

| Tipo | Responsabilidad |
|---|---|
| `SyntheticImage` | Raster de 8 bits en escala de grises. Limita dimensiones a 2.048 por lado y área a 2.097.152 píxeles. Valida longitud exacta y copia el arreglo al recibirlo y al devolverlo. |
| `BoundingBox` | Origen no negativo, ancho y alto positivos en píxeles. El borde derecho e inferior son exclusivos. `fitsWithin(image)` comprueba los límites de un resultado frente a su entrada. |
| `Score` | Valor finito en el intervalo cerrado [0, 1]. La operación determina el significado del valor. |
| `FaceDetector` | Devuelve `Detections`. Cada `Detection` contiene una caja dentro de la imagen y una confianza. `Detections` conserva una copia de solo lectura de la lista. |
| `IdentityMatcher` | Compara un par de muestras sintéticas y devuelve una similitud opcional, sin identificadores ni umbral de identidad. |
| `LivenessChecker` | Devuelve una `Assessment` de una señal simulada, con `Verdict` y confianza. |
| `EmotionCandidate` | Devuelve una `Prediction` opcional de expresión visible. `Expression` admite sonrisa, ceño fruncido y expresión neutra en escenas sintéticas. |
| `InferenceResult` | Define `Success<T>` y `Failure<T>`. Ambos informan tiempo de procesamiento local en nanosegundos, incluido cero cuando no se realiza procesamiento. |

## Puntuaciones, estados y errores

Las puntuaciones mayores representan más respaldo para la detección, el veredicto o la expresión indicada, o mayor similitud entre muestras en `IdentityMatcher`. Su interpretación depende del experimento. D1 carece de calibración, umbrales y métricas de precisión.

- `Success` entrega un valor. Una lista vacía indica que el detector terminó sin hallazgos. `Optional.empty()` indica que no se obtuvo una comparación válida o que el clasificador se abstuvo. En prueba de vida, `INCONCLUSIVE` es un veredicto válido junto con `SIGNAL_PRESENT` y `SIGNAL_ABSENT`.
- `Failure(UNAVAILABLE, ...)` indica que faltan recursos para ejecutar la solicitud. `Failure(INFERENCE_ERROR, ...)` indica que el procesamiento se intentó y no pudo completarse.
- Se requieren argumentos no nulos. Los constructores rechazan referencias nulas con `NullPointerException` y números fuera de dominio con `IllegalArgumentException`. Los fallos de procesamiento de entradas válidas se entregan mediante `Failure`.

## Ejemplo sintético

El siguiente doble de prueba devuelve una caja fija. Sus puntuaciones y tiempos son valores de prueba.

```java
import java.util.List;
import pe.monitorcampus.dl.*;

var image = new SyntheticImage(2, 2, new byte[] {0, 32, 32, 0});
FaceDetector simulated = input -> new InferenceResult.Success<>(
        new FaceDetector.Detections(List.of(
                new FaceDetector.Detection(new BoundingBox(0, 0, 2, 2), new Score(0.75)))),
        12);
InferenceResult<FaceDetector.Detections> example = simulated.detect(image);

FaceDetector noDetections = input ->
        new InferenceResult.Success<>(new FaceDetector.Detections(List.of()), 8);
FaceDetector unavailable = input ->
        new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
```

Una simulación fija resultados para verificar el contrato. La inferencia real de D2 carga un grafo ONNX verificado, ejecuta su operador con tensores sintéticos y contrasta la salida y latencia observadas.

## Compilación y pruebas en Windows

Desde la raíz del repositorio, ajustar la ruta al JDK 21 local en la sesión de PowerShell y usar el Wrapper.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
java -version
.\mvnw.cmd --version
.\mvnw.cmd -B -ntp -pl dl -am clean test
.\mvnw.cmd -B -ntp -pl dl -am compile
```

El primer uso del Wrapper aprovisiona Maven y resuelve los artefactos declarados. En un entorno con caché existente se puede indicar su ruta con `-Dmaven.repo.local=<ruta>` y usar `MAVEN_USER_HOME` para el directorio que contiene la distribución del Wrapper. `-am` incluye los módulos requeridos por `dl/`. Los casos ordinarios usan datos sintéticos y dejan el motor nativo fuera del classpath.

## Inferencia CPU de D2

El perfil Maven `onnx-cpu` incorpora el adaptador oficial DJL para ONNX Runtime. `pe.monitorcampus.dl.onnx.OnnxAddModel` abre el fixture `test_add` desde una ruta local, verifica su SHA-256 y ejecuta dos tensores `FLOAT32` en CPU. `OnnxAddDemo` valida la suma y mide carga, latencia y memoria. Los contratos de visión de D1 y el estado inactivo de `DjlCandidate` siguen disponibles.

Consulta [Inferencia ONNX en CPU](ONNX-CPU.md) para la procedencia del fixture, las licencias, los comandos de integración y demostración, y los resultados medidos en Windows.

## Detección facial sintética de D3

`OnnxFaceDetector` implementa `FaceDetector` con el modelo YuNet local verificado. La demostración de Java genera cuatro escenas procedurales y exporta PNG con cajas y puntuaciones. Una sesión cerrada devuelve `UNAVAILABLE`, un fallo de procesamiento devuelve `INFERENCE_ERROR` y una escena sin detecciones devuelve una lista vacía exitosa.

Consulta [Detección de rostros sintéticos en CPU](VISION-CPU.md) para obtener el modelo fijado, ejecutar las pruebas nativas y la demostración, y revisar el falso negativo del caso parcialmente visible.

## EmoScan experimental de D4

`EmoScanClassifier` implementa `EmotionCandidate` para clasificar `SMILE`, `FROWN` y `NEUTRAL` según rasgos visibles de ilustraciones procedurales. La red se entrena por una llamada explícita y puede abstenerse. La evaluación exporta un PNG y una fila de resultados por cada muestra de prueba, incluidos los errores.

Consulta [EmoScan en CPU](EMOSCAN-CPU.md) para conocer las particiones, la comparación con la regla geométrica, las métricas y los comandos.

## Detección experimental de objetos de D5

`OnnxObjectDetector` implementa `ObjectDetector`. Recibe un raster `RgbImage`, abre YOLOX-S en CPU desde un archivo local verificado y devuelve cajas y confianza para botellas, tazas y pelotas. La demo opera sobre escenas propias de Java2D.

Consulta [YOLOX en CPU](YOLO-CPU.md) para verificar el modelo, reproducir la evaluación y revisar el CSV, incluidos los objetos omitidos.

## Voz y red neuronal experimental de D6

El perfil `voice-cpu` habilita el reconocimiento local de comandos en WAV con Vosk y un vocabulario en español. La red de figuras se entrena en Java y se exporta a ONNX para inferencia explícita con `onnx-cpu`. Los experimentos son independientes y tienen demostraciones separadas.

- [Reconocimiento de voz en CPU](VOICE-CPU.md)
- [Red neuronal de figuras](NEURAL-NETWORK.md)

## Laboratorio de D7

`SyntheticLaboratory` consulta estado y coordina cinco experimentos con resultados tipados. Cada componente se abre y cierra por separado. Al construir la fachada no se cargan modelos, no se entrenan redes y no se accede a dispositivos. `ModelAvailability` conserva `activated=false`, incluso para sesiones listas localmente. `onnx-cpu` agrega DJL/ONNX Runtime para YuNet, YOLOX-S y Figuras. `voice-cpu` agrega Vosk y usa la versión existente de JNA. La ejecución ordinaria funciona sin estos perfiles ni modelos externos.

- [API, modelos, licencias y reproducción del laboratorio](LABORATORIO-CPU.md)
- [Propuesta de arquitectura, contratos, DTO y seguridad para I1](INTEGRACION-I1.md)

El puerto futuro pertenecería a `application`, el adaptador a `dl` y la composición a `backend` con autorización de Jakelin. La dependencia actual `dl → application → domain → contracts` evita ciclos. I1 aprobaría límites, seguridad y despliegue. I4 e I5 revisarían DTO y presentación si se aprueba transporte. Fabián mantendría la ejecución local, los perfiles y la evaluación sintética.

En Windows x64 con JDK 21.0.10 y Maven Wrapper 3.9.16, el reactor de `dl` pasó 78 pruebas ordinarias, 92 con ONNX y 96 con ambos perfiles. Las 4 pruebas de voz también se ejecutaron por separado. Hubo cero fallos, errores y omisiones. Las seis demostraciones anteriores se ejecutaron por separado en carpetas temporales. Los conjuntos ampliados incluyen las pruebas de los conjuntos menores.

## Matriz D1–D7

| Fase | Entrega y verificación | Estado |
|---|---|---|
| D1 | Contratos de visión, resultados, límites de caja y dobles JUnit. | Implementado como API local. Identificación y prueba de vida permanecen como contratos experimentales sin implementación. |
| D2 | Grafo `test_add` ejecutado en DJL/ONNX CPU con comparación numérica. | Verificado en laboratorio. |
| D3 | YuNet en cuatro escenas ilustradas. Tres coincidencias y un rostro parcial omitido. | Experimental. |
| D4 | EmoScan en dibujos. 69/81 aciertos frente a 60/81 de la regla geométrica. | Experimental. |
| D5 | YOLOX-S en ocho escenas sin personas. Siete coincidencias, tres omisiones, cero falsos positivos observados. | Experimental. |
| D6 | Vosk, 12/12 comandos de ensayo y cinco abstenciones de control. Figuras, 72/72 frente a 62/72 del comparador. | Experimental. Figuras se entrenó en Java e infiere con DJL/ONNX. Entrenamiento mediante DJL pendiente. |
| D7 | Fachada local, resultados separados, cierre y aislamiento comprobados, propuesta para I1. | Implementado localmente. Puerto compartido, composición efectiva con application/backend y contratos de clientes requieren coordinación. |

## Laboratorio visual de D8

La aplicación de escritorio reúne cinco experimentos, métricas e información técnica. Cada ejecución distingue inferencia en vivo de evidencia histórica. Swing mantiene la ventana reactiva con un trabajador para cargas, inferencias, lectura de evidencias y reproducción de WAV. Las entradas procedurales provienen de los generadores existentes y el catálogo de evidencias se verifica por SHA-256. La UI conserva `ModelAvailability.activated=false`.

En D8 se verificaron 86 pruebas ordinarias, 100 con ONNX y 105 con ambos perfiles, sin fallos, errores ni omisiones. La ventana real se comprobó en Windows. La evaluación prolongada ejecutó 1.080 inferencias en tres ciclos por componente.

La Fase 08.1 añade indicadores por resultado, controles compactos y gráficos Java2D de F00 a F08 y por módulo. Las cifras de Inicio proceden de la auditoría histórica D8. La validación de la revisión se registra en el apéndice del informe de auditoría.

- [Configuración, lanzador y reproducción técnica](GUI-LABORATORIO.md)
- [Manual de usuario](MANUAL-DE-USUARIO.md)
- [Guion para la exposición](GUIA-DE-EXPOSICION.md)
- [Auditoría y validación final](AUDITORIA-FINAL.md)
- [Propuesta de integración para I1](INTEGRACION-I1.md)

## Privacidad y alcance

Quien construye un `SyntheticImage` debe garantizar la procedencia sintética de los píxeles. La forma del raster valida sus dimensiones y longitud. Las pruebas se ejecutan sin cámaras, micrófonos, registros biométricos, datos académicos ni conexión a Oracle. Las futuras demostraciones con personas requerirán consentimiento informado, revisión institucional y un procedimiento de retirada y eliminación. Quedan excluidos la identificación de estudiantes, la vigilancia biométrica y el uso de expresiones para atribuir estados psicológicos, rendimiento o disciplina.

El laboratorio trabaja con un catálogo sintético registrado. Identificación y prueba de vida permanecen como contratos experimentales sin implementación operativa. EmoScan clasifica rasgos de dibujos, YOLOX-S se usa en escenas de objetos sin personas y la voz entrega intenciones sin ejecutar operaciones académicas. La red de figuras se entrenó en Java e infiere con DJL/ONNX. El entrenamiento directo mediante DJL sigue pendiente. La integración efectiva con Spring Boot y `application` requiere aprobación y coordinación con I1.
