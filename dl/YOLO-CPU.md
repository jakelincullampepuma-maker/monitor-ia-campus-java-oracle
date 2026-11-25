# Detección experimental de objetos en CPU · D5

## Modelo y licencia

Se seleccionó `object_detection_yolox_2022nov.onnx`, el **YOLOX-S** de OpenCV Zoo. Es un modelo de una etapa, sin anclas y con cabeza desacoplada. La versión FP32 reduce la incertidumbre de compatibilidad de cuantización y permite reproducir el decodificador publicado. Se ejecutó en Windows 11 x64 con Oracle JDK 21.0.10, DJL 0.40.0, ONNX Runtime CPU 1.21.1 y el perfil `onnx-cpu` existente. La carga nativa usa los binarios CPU y los requisitos de Windows ya comprobados en D2.

| Candidato | Tamaño y CPU | Código y pesos | Decisión |
|---|---|---|---|
| OpenCV Zoo YOLOX-S FP32 | 35 858 002 bytes. La latencia local se mide abajo. | El README de la revisión aplica Apache-2.0 a todos los archivos del directorio, incluido el ONNX y el código de demostración. | Artefacto oficial fijado, decodificador publicado y compatibilidad práctica comprobada. |
| OpenCV Zoo YOLOX-S INT8 | 9 079 452 bytes en su puntero Git LFS. Menor almacenamiento. La velocidad depende de los operadores cuantizados disponibles y del backend. | Mismo alcance Apache-2.0 del directorio. | No se descargó ni se ejecutó. Requeriría verificar operadores cuantizados y comparar en el mismo equipo. |
| Ultralytics YOLOv8n | Variante de 3,2 M parámetros. Ultralytics publica 80,4 ms en ONNX CPU con entrada 640, en su propio entorno. | Ultralytics indica AGPL-3.0 por defecto para su código y modelos entrenados, con alternativa comercial. | No se adoptó por las condiciones de distribución. No se descargó ni se calificó aquí una exportación ONNX concreta. |

La licencia Apache-2.0 permite uso, modificación y redistribución conforme a sus condiciones. En una redistribución corresponde incluir la licencia, conservar avisos aplicables e identificar cambios. D5 no distribuye los pesos. Las mediciones publicadas de otros modelos usan configuraciones distintas a este ensayo.

- [Licencia que cubre los artefactos de OpenCV Zoo](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/object_detection_yolox/README.md#license) · [Texto Apache-2.0 de la carpeta](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/object_detection_yolox/LICENSE)
- [YOLOX y su arquitectura](https://github.com/Megvii-BaseDetection/YOLOX)
- [Modelo y benchmark de Ultralytics](https://docs.ultralytics.com/models/yolov8/) · [Licencia de los modelos de Ultralytics](https://www.ultralytics.com/license)

| Campo del ONNX seleccionado | Valor comprobado |
|---|---|
| Revisión OpenCV Zoo | `48b10fa505aeb51fbd127fc60a5c660040e823b7` |
| Nombre y tamaño | `object_detection_yolox_2022nov.onnx`, 35 858 002 bytes |
| SHA-256 | `c5c2d13e59ae883e6af3b45daea64af4833a4951c92d116ec270d9ddbe998063` |
| Formato | ONNX IR 6, opset 11 |
| Entrada | `images`, `FLOAT32 [1,3,640,640]`, RGB, NCHW |
| Salida | `output`, `FLOAT32 [1,8400,85]`, 4 regresiones, 1 puntuación de objeto y 80 puntuaciones COCO |
| Operadores | Add, Concat, Conv, MaxPool, Mul, Reshape, Resize, Sigmoid, Slice y Transpose |
| Categorías que se entregan | `SPORTS_BALL` (32), `BOTTLE` (39) y `CUP` (41). Los índices COCO de la salida usan base cero. |

El tamaño y el hash se contrastaron contra el puntero oficial de Git LFS. Las formas y operadores se extrajeron del archivo. Las 80 etiquetas y el flujo de procesamiento están en la demostración oficial.

- [Puntero del ONNX fijado](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/object_detection_yolox/object_detection_yolox_2022nov.onnx)
- [Etiquetas, letterbox y ajuste de coordenadas](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/object_detection_yolox/demo.py)
- [Decodificación YOLOX publicada](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/object_detection_yolox/yolox.py)

## Arquitectura y procesamiento

~~~mermaid
flowchart LR
    A["Escena sin personas · RgbImage"] --> B["RGB NCHW · letterbox"]
    M["ONNX local · SHA-256"] --> C["DJL y ONNX Runtime CPU"]
    B --> C
    C --> D["Rejillas y confianza YOLOX"]
    D --> E["Categorías autorizadas · NMS por clase"]
    E --> F["Cajas válidas · latencia · CSV y PNG"]
~~~

1. `LocalOnnxFile` comprueba extensión, tamaño y SHA-256. `OnnxObjectDetector.open(Path,double)` carga esos bytes desde una ruta local y crea una sesión con un hilo intraoperador y uno interoperador.
2. `RgbImage` recibe bytes RGB intercalados, valida dimensiones y crea copias defensivas. `YoloXPipeline` conserva la proporción con interpolación bilineal, coloca la imagen arriba a la izquierda de un lienzo 640×640 y rellena derecha y abajo con 114. Convierte a RGB planar y `FLOAT32`. Mantiene intensidades 0–255, sin división ni sustracción de media, conforme a las operaciones que ejecuta la demo fijada.
3. Se verifica nombre, forma y tipo de la salida. Las rejillas de strides 8, 16 y 32 convierten desplazamientos a centros. Ancho y alto son la exponencial de cada regresión por el stride. La confianza es objectness multiplicada por la puntuación de la clase ganadora entre las 80. Si la ganadora no pertenece a las tres clases autorizadas, se descarta esa fila.
4. Se filtra estrictamente por encima del umbral de confianza. La NMS por categoría elimina cajas con IoU mayor de 0,50 respecto de otra de mayor confianza. Las cajas continuas se limitan al contenido, se proyectan con el factor de letterbox y se redondean hacia afuera en los bordes. Las cajas no finitas, degeneradas o totalmente en el padding se descartan.
5. `ObjectDetector.detect(RgbImage)` devuelve `InferenceResult<Detections>`. La lista es inmutable y puede estar vacía. Una sesión cerrada devuelve `UNAVAILABLE`, y un fallo de procesamiento devuelve `INFERENCE_ERROR`. Un archivo ausente o alterado produce `IOException`. La apertura del motor y la carga se distinguen con `OnnxExecutionException`.

El predictor y el modelo se cierran con `try-with-resources`. Cada reapertura requiere una llamada explícita. YOLOX, YuNet y EmoScan se mantienen separados. Los módulos compartidos, `activated=false` y los indicadores académicos se preservan.

## Evaluación y evidencias

Las escenas se generan con Java2D, con figuras y cajas declaradas antes de inferir. El conjunto de desarrollo tiene cuatro imágenes y cuatro referencias. Los cinco umbrales de la rejilla fija, 0,50, 0,35, 0,25, 0,15 y 0,10, dieron 2 TP, 0 FP, 2 FN y F1 de 0,6667. Se conservó el mayor en el empate. La prueba final contiene ocho escenas distintas, diez referencias, un control vacío, un objeto ocluido, objetos pequeños y luz baja. Las entradas inválidas se cubren en JUnit.

Para evaluar, se ordenan predicciones por confianza y cada una toma la referencia libre de mayor IoU de su misma clase, con mínimo 0,50. Los IoU de la tabla son la media entre verdaderos positivos. La precisión es TP/(TP+FP), el recall es TP/(TP+FN) y F1 es 2TP/(2TP+FP+FN). Los denominadores vacíos se marcan como indefinidos. Se omite AP/mAP por el tamaño y diseño del conjunto.

| Categoría | TP | FP | FN | Precisión | Recall | F1 | IoU medio |
|---|---:|---:|---:|---:|---:|---:|---:|
| SPORTS_BALL | 1 | 0 | 2 | 100,00 % | 33,33 % | 50,00 % | 0,856506 |
| BOTTLE | 3 | 0 | 1 | 100,00 % | 75,00 % | 85,71 % | 0,945639 |
| CUP | 3 | 0 | 0 | 100,00 % | 100,00 % | 100,00 % | 0,896567 |
| **Total** | **7** | **0** | **3** | **100,00 %** | **70,00 %** | **82,35 %** | **0,911875** |

Se omitieron una pelota grande, una pelota con luz baja y una botella ocluida. El control vacío dio un resultado vacío. `../outputs/fase05-yolo` contiene ocho PNG de entrada, ocho anotados y `resultados.csv`. El CSV conserva filas `TP`, `FP` o `FN` y una fila `EMPTY` para el control, con cajas, categoría, confianza e IoU cuando corresponden. En los PNG el naranja discontinuo marca referencias y el verde marca predicciones.

## Rendimiento

Windows 11 x64, Intel Core i7-13620H con 16 procesadores lógicos, 23,67 GiB de RAM visibles, Oracle Java 21.0.10, DJL 0.40.0, ONNX Runtime CPU 1.21.1. Se midió una carga inicial para desarrollo y otra sesión para evaluación en la misma JVM de Surefire. La primera inferencia de la segunda sesión precedió a 10 calentamientos y a 100 muestras sobre la primera botella. La latencia incluye preprocesamiento, inferencia y posprocesamiento mediante `System.nanoTime()`. El p95 es la muestra 95 ordenada. La exportación ocurre fuera de la medición.

| Medida | Resultado |
|---|---:|
| Carga inicial con verificación | 405,256 ms |
| Carga de la sesión de evaluación con el motor inicializado | 134,350 ms |
| Primera inferencia de la sesión de evaluación | 278,743 ms |
| Mínima y máxima en caliente | 249,903 y 285,853 ms |
| Media y mediana en caliente | 261,338 y 261,048 ms |
| p95 en caliente | 270,819 ms |

Las 110 repeticiones conservaron las mismas cajas, categorías y puntuaciones. Se observó heap usado con `MemoryMXBean` y memoria virtual comprometida del proceso con `OperatingSystemMXBean.getCommittedVirtualMemorySize()`. Las muestras incluyen la JVM de Surefire, sin forzar la recolección. La memoria comprometida no mide el conjunto residente ni la memoria nativa exclusiva de ONNX Runtime.

| Punto | Heap usado (MiB) | Memoria virtual comprometida (MiB) |
|---|---:|---:|
| Antes de desarrollo | 16,015 | 509,633 |
| Antes de abrir la sesión de evaluación | 77,950 | 589,340 |
| Tras abrir | 154,992 | 633,191 |
| Tras la primera inferencia | 170,992 | 705,414 |
| Tras calentar | 173,873 | 736,043 |
| Tras 100 inferencias medidas | 177,355 | 734,152 |
| Tras cerrar | 162,755 | 592,898 |

## Reproducción

En PowerShell, desde la raíz. Para la integración previa se requieren además los archivos locales de [D2](ONNX-CPU.md) y [D3](VISION-CPU.md). La descarga de YOLOX es manual y puede omitirse si la copia ya se verificó.

~~~powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$work = (New-Item -ItemType Directory -Path '..\work' -Force).FullName
$env:MAVEN_USER_HOME = Join-Path $work 'fase00-maven-wrapper'
$cache = Join-Path $work 'fase00-maven-repository'
$add = Join-Path $work 'fase02-test_add.onnx'
$yu = Join-Path $work 'face_detection_yunet_2023mar.onnx'
$model = Join-Path $work 'object_detection_yolox_2022nov.onnx'
$outputs = (New-Item -ItemType Directory -Path '..\outputs' -Force).FullName
$output = Join-Path $outputs 'fase05-yolo'
$url = 'https://media.githubusercontent.com/media/opencv/opencv_zoo/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/object_detection_yolox/object_detection_yolox_2022nov.onnx'
curl.exe --fail --silent --show-error --location $url --output $model
if ($LASTEXITCODE -ne 0) { throw 'Falló la descarga manual de YOLOX-S' }
if ((Get-FileHash -LiteralPath $model -Algorithm SHA256).Hash -ne 'c5c2d13e59ae883e6af3b45daea64af4833a4951c92d116ec270d9ddbe998063') {
    throw 'El SHA-256 de YOLOX-S no coincide'
}
$mvn = @('-o','-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
.\mvnw.cmd @mvn clean test
.\mvnw.cmd @mvn compile
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.onnx.model=$add" "-Ddl.yunet.model=$yu" "-Ddl.yolox.model=$model" '-Dtest=*Test,OnnxAddModelIT,OnnxFaceDetectorIT,OnnxObjectDetectorIT' -Dsurefire.failIfNoSpecifiedTests=false test
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.yolox.model=$model" "-Ddl.yolox.output=$output" -Dtest=YoloXDemoIT -Dsurefire.failIfNoSpecifiedTests=false test
~~~

En una caché nueva se puede retirar `-o` para resolver las dependencias Maven. Las pruebas ordinarias no descargan ni abren el modelo. D5 añadió diez pruebas unitarias y tres nativas. Se aprobaron 60 ordinarias y 70 con perfil nativo, sin fallos, errores ni omisiones. La demo se verificó por separado.

## Límites y D6

Las ocho escenas comparten un generador y el único control vacío no basta para estimar la tasa de falsas alarmas. La demostración usa objetos cotidianos y escenas sin personas. El prototipo no genera alertas ni consecuencias académicas y carece de captura y seguimiento. Las métricas describen este conjunto sintético.

Si se autoriza D6, evaluar voz y redes neuronales como experimentos separados. Para voz, comenzar con audio de archivo artificial o con permiso verificable, vocabulario cerrado y procesamiento local. Para la red, usar datos sintéticos, particiones disjuntas y métricas de error reproducibles. Mantener la activación explícita y la evaluación fuera del sistema académico.
