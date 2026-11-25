# Laboratorio local D7 en Java

`SyntheticLaboratory` coordina cinco experimentos independientes. Cada uno usa una muestra del catálogo integrado. Al construir la fachada se crean cinco estados `NOT_LOADED`. La consulta de estado no carga clases del motor nativo ni modelos. La preparación explícita de EmoScan construye pesos con sus dibujos de entrenamiento. Figuras carga el ONNX generado previamente por Java en D6 para inferencia con DJL. El entrenamiento de figuras mediante DJL queda pendiente.

| Componente | Muestra de catálogo | Motor y recurso |
|---|---|---|
| YuNet | `ILLUSTRATED_FACE_01`, dibujo de 320 × 380 | DJL/ONNX Runtime CPU y YuNet 2023mar verificado. |
| EmoScan | `DRAWN_EXPRESSION_01`, primer dibujo etiquetado de la partición de prueba | Java CPU y corpus propio. |
| YOLOX-S | `BOTTLE_SCENE_01`, una botella dibujada en 418 × 320 | DJL/ONNX Runtime CPU y YOLOX-S 2022nov FP32 verificado. Umbral D5 de 0,50 en la demo. |
| Voz | `TTS_COURSES_01`, `01-cursos.wav` emitido por síntesis de Windows en D6 | Vosk/JNA y `vosk-model-small-es-0.42`. Devuelve una intención. |
| Figuras | `GEOMETRIC_FIGURE_01`, círculo de prueba de D6 | DJL/ONNX Runtime CPU y pesos exportados por el entrenamiento Java de D6. |

## API local

```java
SyntheticLaboratory();
List<Status> statuses();
Status status(Component component);
Status openYuNet(Path model);
Status prepareEmoScan();
Status openYoloX(Path model, double threshold);
Status openFigures(Path model);
InferenceResult<FaceDetector.Detections> detectFaces();
InferenceResult<Optional<EmotionCandidate.Prediction>> classifyExpression();
InferenceResult<ObjectDetector.Detections> detectObjects();
InferenceResult<VoiceRecognizer.Recognition> recognizeCommand();
InferenceResult<ShapeOnnxSession.Scores> classifyFigure();
Status unload(Component component);
void close();

// Clase VoskLaboratory, disponible con voice-cpu
static Status open(SyntheticLaboratory lab, Path model, Path wav);
```

`Status` contiene componente, motor, estado, motivo y `ModelAvailability`. `READY` registra disponibilidad `EXPERIMENTAL` con `activated=false`. El estado `UNAVAILABLE` diferencia recurso ausente, inválido, configuración inválida o fallo de motor según la etapa. Los errores de una invocación se devuelven en `InferenceResult` con códigos y latencia. Las listas vacías, la abstención y `UNKNOWN` son resultados válidos. La fachada solo ofrece operaciones sobre las muestras del catálogo. Las clases de inferencia que reciben rasteres o archivos siguen siendo API local para los experimentos y pruebas de cada fase.

La sesión de un componente se carga y se cierra explícitamente. Una segunda apertura de una sesión en uso conserva la actual. Para cambiar configuración, descargarla con `unload` y abrirla de nuevo. La descarga espera a que termine la inferencia de ese componente. Componentes distintos tienen cerrojos independientes. El cierre global es repetible y sella los componentes antes de retornar. Si un cierre ordinario falla, registra `CLOSE_ERROR`, bloquea reapertura de ese componente en la misma fachada y sigue cerrando los demás. Los adaptadores liberan predictor y modelo por separado. Los motores deben ejecutarse en un proceso local de confianza. Los fallos fatales de la JVM o del código nativo requieren aislamiento de proceso para un despliegue.

## Recursos y licencias

- Dimensiones de raster hasta 2.048 por lado, con hasta 2.097.152 píxeles y longitud exacta de arreglo antes de copiar. Figuras admite 12–512 por lado y extrae 144 características. Los detectores preparan tensores fijos de 640 × 640.
- YuNet y YOLOX-S cargan los mismos bytes que verifican por tamaño y SHA-256. Figuras exige 9.759 bytes y SHA-256 `875c411a2564319378734c813591d6497a7bb617b9557400930d820f47eac92f`. El directorio local de modelos debe ser de confianza. Vosk verifica 14 archivos por SHA-256, hasta 32 entradas enumeradas y un total de hasta 96 MiB.
- El lector WAV limita la entrada a 1.100.000 bytes y a 10 segundos. Acepta mono PCM16 entre 16 y 48 kHz y convierte a 16 kHz. El laboratorio lee y congela los 76.254 bytes del WAV registrado antes de cargar Vosk. Solo acepta el SHA-256 `85eeb6d2adb90627f49d41275aea4a490dccae76858effb0fce26579e2f92f91`. Conservar la copia exacta de D6. Otra versión de la voz TTS puede producir bytes diferentes y exigir registro separado. Los diagnósticos de la biblioteca nativa pueden escribir información local en stderr. Los resultados y las evidencias de la fachada solo incluyen datos de las muestras fijas y códigos controlados.
- DJL es Apache-2.0 y ONNX Runtime es MIT. YuNet usa MIT. YOLOX-S, Vosk y el modelo pequeño en español usan Apache-2.0. El POM de JNA declara Apache-2.0 o LGPL-2.1-or-later. EmoScan y Figuras usan corpus procedurales y pesos propios. Los avisos se mantienen si se redistribuyen artefactos. Ver [ONNX](ONNX-CPU.md), [YuNet](VISION-CPU.md), [YOLOX](YOLO-CPU.md), [Voz](VOICE-CPU.md) y [Figuras](NEURAL-NETWORK.md).

## Ejecución reproducible en Windows

PowerShell desde la raíz del repo. Usar la caché y los experimentos anteriores del espacio de trabajo. Cada perfil requiere la copia local de sus modelos. `-o` conserva el modo fuera de línea.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$work = (Resolve-Path '..\work').Path
$env:MAVEN_USER_HOME = Join-Path $work 'fase00-maven-wrapper'
$cache = Join-Path $work 'fase00-maven-repository'
$out = Join-Path (Resolve-Path '..\outputs').Path 'fase07-integracion'
$add = Join-Path $work 'fase02-test_add.onnx'
$yunet = Join-Path $work 'face_detection_yunet_2023mar.onnx'
$yolo = Join-Path $work 'object_detection_yolox_2022nov.onnx'
$shapes = Join-Path $work 'fase06-figuras.onnx'
$vosk = Join-Path $work 'vosk-model-small-es-0.42'
$voice = (Resolve-Path '..\outputs\fase06-voz').Path
$wav = Join-Path $voice 'wav\01-cursos.wav'

$m = @('-o','-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
$onnx = @("-Ddl.onnx.model=$add","-Ddl.yunet.model=$yunet",
          "-Ddl.yolox.model=$yolo","-Ddl.lab.figures=$shapes")
$audio = @("-Ddl.voice.model=$vosk","-Ddl.voice.output=$voice","-Ddl.lab.wav=$wav")
$selection = '*Test,OnnxAddModelIT,OnnxFaceDetectorIT,OnnxObjectDetectorIT,ShapeOnnxIT,LaboratoryOnnxIT'
$combine = "$selection,VoskSpanishRecognizerIT,LaboratoryVoiceIT"
$ignoreEmpty = '-Dsurefire.failIfNoSpecifiedTests=false'

.\mvnw.cmd @m clean compile
.\mvnw.cmd @m test
.\mvnw.cmd @m -Ponnx-cpu @onnx "-Dtest=$selection" $ignoreEmpty test
.\mvnw.cmd @m -Pvoice-cpu @audio '-Dtest=VoskSpanishRecognizerIT,LaboratoryVoiceIT' $ignoreEmpty test
.\mvnw.cmd @m -Ponnx-cpu,voice-cpu @onnx @audio "-Dtest=$combine" $ignoreEmpty test

$report = [xml](Get-Content 'dl\target\surefire-reports\TEST-pe.monitorcampus.dl.lab.LaboratoryVoiceIT.xml' -Raw)
$cp = ($report.testsuite.properties.property | Where-Object name -eq 'surefire.test.class.path').value
java -cp $cp pe.monitorcampus.dl.lab.VoskLaboratory $out $yunet $yolo $shapes $vosk $wav
```

Al ejecutar con solo ONNX, extraer el classpath del informe de `LaboratoryOnnxIT` y llamar a `pe.monitorcampus.dl.lab.LaboratoryDemo` con la salida y las tres rutas ONNX. Ese lanzador registra el motor de voz como indisponible. Para verificar el aislamiento en la demo completa, designar una ruta inexistente para YOLOX-S y escribir en otro directorio. La demo abre, ejecuta y descarga cada componente en secuencia. Escribe cinco archivos de detalle y `resumen.csv` con IDs estables. La latencia de inferencia viene de cada adaptador y la columna de carga incluye sus verificaciones. Los tiempos dependen del entorno y no son garantías de producción.

La propuesta de puerto, DTO, seguridad y despliegue se detalla en [INTEGRACION-I1.md](INTEGRACION-I1.md).
