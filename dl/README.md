# Inferencia experimental · I3

Fabián (I3) es responsable del diseño de inferencia, la visión experimental y la evaluación de motores y modelos en Java. D1 define los contratos de visión sintética. D2 verifica inferencia ONNX en CPU con un grafo matemático. D3 aplica el mismo motor a un detector de rostros ilustrados. D4 evalúa expresiones dibujadas con una red entrenada en Java. D5 evalúa YOLOX-S sobre objetos cotidianos sintéticos.

## Arquitectura

```mermaid
flowchart LR
    E["Raster sintético"] --> C["Contrato local de dl"]
    C --> D["Dobles JUnit de la Fase 01"]
    D --> R["Resultado, motivo y latencia"]
```

Los cuatro contratos reciben `SyntheticImage` y devuelven un `InferenceResult`. El paquete `pe.monitorcampus.dl` contiene los tipos de esta fase. Las firmas de los contratos usan tipos Java y tipos locales de `dl/`. `DjlCandidate` conserva su API y, al recibir un `ai.djl.Model` externo, expone su nombre y el estado `ModelAvailability("dl", EXPERIMENTAL, false)`. Los contratos de inferencia tienen un ciclo de uso independiente de ese candidato.

| Tipo | Responsabilidad |
|---|---|
| `SyntheticImage` | Raster de 8 bits en escala de grises, por filas desde la esquina superior izquierda. Valida dimensiones positivas y cantidad exacta de píxeles. Copia el arreglo al recibirlo y al devolverlo. |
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

## Privacidad y siguientes fases

Quien construye un `SyntheticImage` debe garantizar la procedencia sintética de los píxeles. La forma del raster valida sus dimensiones y longitud. Las pruebas se ejecutan sin cámaras, micrófonos, registros biométricos, datos académicos ni conexión a Oracle. Las futuras demostraciones con personas requerirán consentimiento informado, revisión institucional y un procedimiento de retirada y eliminación. Quedan excluidos la identificación de estudiantes, la vigilancia biométrica y el uso de expresiones para atribuir estados psicológicos, rendimiento o disciplina.

D3 localiza representaciones de rostros en entradas sintéticas. D4 clasifica trazos visibles en ilustraciones. D5 detecta objetos cotidianos en escenas sin personas. D6 evalúa comandos artificiales en español y figuras geométricas. `IdentityMatcher` y `LivenessChecker` siguen siendo contratos experimentales. La interfaz compartida queda pendiente de D7 e I1.
