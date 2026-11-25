# Detección de rostros sintéticos en CPU · D3

## Modelo y procedencia

Se eligió **YuNet 2023mar de OpenCV Zoo** por su tamaño, su formato ONNX de dimensiones fijas y su licencia explícita. El README de la carpeta en la revisión fijada aplica MIT a **todos** sus archivos, incluidos pesos y demostraciones de esa carpeta. La implementación de referencia `FaceDetectorYN` de OpenCV 4.12.0 se publica por separado con Apache-2.0. D3 implementa el pipeline en Java y usa el motor DJL 0.40.0 con ONNX Runtime CPU 1.21.1. No requiere instalar OpenCV.

Se consideró YuNet 2026may, de entrada dinámica, y SCRFD. La forma fija de YuNet 2023mar facilita probar y reproducir el mismo preprocesamiento. Las distribuciones de pesos de SCRFD de InsightFace tienen condiciones de investigación no comercial y se descartaron para esta fase.

| Campo | Valor |
|---|---|
| Revisión de OpenCV Zoo | `48b10fa505aeb51fbd127fc60a5c660040e823b7` |
| Archivo | `face_detection_yunet_2023mar.onnx`, 232 589 bytes |
| SHA-256 | `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4` |
| Formato | ONNX IR 6, opset 11 |
| Entrada | `input`, `FLOAT32 [1,3,640,640]`, BGR en NCHW |
| Salidas | Para strides 8, 16 y 32, respectivamente `N=6400,1600,400`. `cls_*` y `obj_*` tienen forma `[1,N,1]`, `bbox_*` `[1,N,4]` y `kps_*` `[1,N,10]`. Todos son `FLOAT32`. |
| Operadores del archivo | Add, Conv, MaxPool, Relu, Reshape, Resize, Sigmoid y Transpose |

El tamaño y el SHA-256 se contrastaron con el puntero oficial de Git LFS. Las formas y operadores se comprobaron en los metadatos del archivo. La prueba nativa confirmó la ejecución con Oracle Java 21.0.10 y Windows 11 x64. Si se redistribuye el modelo, conservar el aviso MIT aplicable. Los pesos permanecen fuera de Git.

- [Modelo y puntero oficial](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/face_detection_yunet/face_detection_yunet_2023mar.onnx)
- [Alcance de la licencia MIT](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/face_detection_yunet/README.md#license)
- [Texto de licencia de la carpeta](https://github.com/opencv/opencv_zoo/blob/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/face_detection_yunet/LICENSE)
- [Procesamiento de referencia en OpenCV 4.12.0](https://github.com/opencv/opencv/blob/4.12.0/modules/objdetect/src/face_detect.cpp) · [Licencia de OpenCV](https://github.com/opencv/opencv/blob/4.12.0/LICENSE)
- [Parámetros publicados de FaceDetectorYN](https://docs.opencv.org/4.12.0/df/d20/classcv_1_1FaceDetectorYN.html) · [Condiciones de los pesos de SCRFD](https://github.com/deepinsight/insightface/blob/master/python-package/docs/model_zoo.md#model-licenses)

## Pipeline y errores

~~~mermaid
flowchart LR
    M["YuNet local y SHA-256"] --> P["Sesión DJL ONNX CPU"]
    I["SyntheticImage gris"] --> T["BGR NCHW 640 × 640"]
    T --> P
    P --> D["Decodificar, filtrar, suprimir duplicados"]
    D --> C["Cajas originales, confianza, latencia"]
    C --> E["PNG anotado"]
~~~

1. `LocalOnnxFile` verifica extensión, tamaño y SHA-256. `OnnxFaceDetector.open(Path)` alimenta los bytes verificados al motor, usando un hilo intraoperador y uno interoperador. El mismo verificador se usa en D2.
2. El raster de 8 bits se lee sin signo. Se conserva su proporción al ajustar el lado mayor a 640 con interpolación bilineal. Se rellena con cero a la derecha y abajo. Los tres planos BGR repiten el nivel de gris y conservan el rango 0–255. El preprocesamiento usa media cero y factor 1, de acuerdo con el blob de referencia.
3. YuNet predice las tres escalas. Se verifica el nombre, tipo y forma de las salidas de clase, objeto y caja. Los puntos faciales del modelo no se consumen ni se exportan.
4. Se calcula la raíz del producto de las puntuaciones de clase y objeto limitadas a [0,1], con umbral 0,90. Los centros se decodifican con el desplazamiento de la celda y el stride. Ancho y alto usan la exponencial de la regresión por el stride. Se descartan cajas inválidas o que no intersectan la zona de imagen. La supresión por IoU > 0,30 conserva primero la mayor confianza y considera como máximo 5000 candidatos. D3 aplica la supresión con cajas continuas y redondea al proyectar los bordes al raster original. OpenCV 4.12.0 convierte a enteros antes de la supresión.
5. Se recortan las cajas al área útil, se invierte la escala y se comprueban las dimensiones finales. `InferenceResult.Success` puede contener una lista vacía. La sesión cerrada devuelve `UNAVAILABLE` y un fallo de procesamiento devuelve `INFERENCE_ERROR`. Los archivos ausentes o corruptos producen `IOException`. Los errores durante la apertura del motor o la carga usan las etapas de `OnnxExecutionException`.

La sesión serial libera el predictor y el modelo mediante `try-with-resources`. `DjlCandidate` mantiene `activated=false`. El perfil nativo y la ruta deben seleccionarse explícitamente y las pruebas ordinarias conservan el flujo sin pesos ni motor nativo.

## Reproducción en PowerShell

Ejecutar desde la raíz. El modelo de D2 debe estar en `../work/fase02-test_add.onnx` para el comando que ejecuta ambas integraciones. Su procedimiento está en [ONNX-CPU.md](ONNX-CPU.md).

~~~powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$work = (New-Item -ItemType Directory -Path '..\work' -Force).FullName
$env:MAVEN_USER_HOME = Join-Path $work 'fase00-maven-wrapper'
$cache = Join-Path $work 'fase00-maven-repository'
$add = Join-Path $work 'fase02-test_add.onnx'
$model = Join-Path $work 'face_detection_yunet_2023mar.onnx'
$output = Join-Path $work 'fase03-vision'
$url = 'https://media.githubusercontent.com/media/opencv/opencv_zoo/48b10fa505aeb51fbd127fc60a5c660040e823b7/models/face_detection_yunet/face_detection_yunet_2023mar.onnx'
curl.exe --fail --silent --show-error --location $url --output $model
if ($LASTEXITCODE -ne 0) { throw 'Falló la obtención manual de YuNet' }
$hash = (Get-FileHash -LiteralPath $model -Algorithm SHA256).Hash
if ($hash -ne '8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4') {
    throw 'El SHA-256 de YuNet no coincide'
}

$mvn = @('-o','-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
.\mvnw.cmd @mvn clean test
.\mvnw.cmd @mvn compile
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.onnx.model=$add" "-Ddl.yunet.model=$model" '-Dtest=*Test,OnnxAddModelIT,OnnxFaceDetectorIT' -Dsurefire.failIfNoSpecifiedTests=false test
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.yunet.model=$model" "-Ddl.yunet.output=$output" -Dtest=FaceDetectionDemoIT -Dsurefire.failIfNoSpecifiedTests=false test
~~~

El paso manual de descarga se puede omitir cuando la copia local ya pasó la verificación. En una máquina sin caché Maven, retirar `-o` al resolver por primera vez las dependencias publicadas. El selector de Surefire ejecuta ambas integraciones sin cambiar el POM ni el comando nativo de D2. La demo se ejecuta en una JVM de Surefire y escribe cuatro pares `*-entrada.png` y `*-detecciones.png` en `../work/fase03-vision`. Verde continuo indica detección y confianza. Naranja discontinuo indica referencia.

## Evaluación

Las ilustraciones se generan con Java2D de forma procedural y las cajas de referencia proceden de su geometría. El conjunto no usa fotos ni activos externos. Incluye retrato, control sin rostro, par en formato ancho y rostro recortado. Los casos inválidos se cubren por separado en JUnit.

| Escena | Tamaño | Referencias | Detecciones | Resultado |
|---|---|---:|---:|---|
| 01-rostro | 320×380 | 1 | 1 | `(110,113,101,142)`, confianza 0,909591, IoU 0,7950 |
| 02-sin-rostro | 360×220 | 0 | 0 | Éxito vacío |
| 03-dos-rostros | 560×285 | 2 | 2 | `(101,93,100,139)`, 0,913776 e IoU 0,8095. `(377,94,90,127)`, 0,906959 e IoU 0,7804. |
| 04-parcial | 280×340 | 1 | 0 | Un falso negativo |

El emparejamiento fue uno a uno por confianza descendente con IoU mínimo 0,50. Hubo tres verdaderos positivos, cero falsos positivos observados y un falso negativo. Las fracciones descriptivas del conjunto son precisión 3/3 y recall 3/4. Cuatro escenas relacionadas entre sí y un solo negativo son insuficientes para estimar la precisión general ni la calibración de las puntuaciones.

| Medida CPU | Resultado de la ejecución final |
|---|---:|
| Carga con verificación de modelo y apertura de sesión | 301,187 ms |
| Primera inferencia | 50,328 ms |
| Mínima y máxima en caliente | 16,359 y 22,662 ms |
| Media y mediana en caliente | 17,721 y 17,429 ms |
| Percentil 95 en caliente | 19,977 ms |

Se evaluaron las cuatro escenas. Sobre la primera se ejecutaron además 10 calentamientos y 100 iteraciones cronometradas. Las 110 repeticiones conservaron cajas y puntuaciones idénticas en esta ejecución. La latencia usa `System.nanoTime()` e incluye preparación, inferencia y posprocesamiento. El PNG se escribe fuera de la medición. El p95 es el elemento 95 de las 100 muestras ordenadas. Equipo Windows 11 x64, Intel Core i7-13620H con 16 procesadores lógicos, 23,67 GiB de RAM visibles y Oracle JDK 21.0.10.

| Punto | Heap usado (MiB) | Memoria virtual comprometida del proceso (MiB) |
|---|---:|---:|
| Antes de la sesión | 20,011 | 516,578 |
| Tras abrir | 24,011 | 529,734 |
| Tras la primera inferencia | 32,011 | 552,523 |
| Tras calentar | 120,173 | 649,027 |
| Tras las 100 muestras | 118,999 | 638,336 |
| Tras cerrar | 118,999 | 605,387 |

El heap se consultó con `MemoryMXBean` y el proceso con `OperatingSystemMXBean.getCommittedVirtualMemorySize()`. Las cifras son muestras de la JVM de Surefire sin forzar recolección. La memoria virtual comprometida no identifica el conjunto residente ni aísla la asignación nativa del motor. Esta sesión corta tampoco demuestra estabilidad prolongada de memoria.

## Pruebas, privacidad y D4

La prueba ordinaria del reactor aprobó 41 casos, 33 en `dl`. La ejecución con ambas integraciones aprobó 48, 40 en `dl`. D3 añadió ocho casos unitarios y tres nativos. La demo pasó por separado. Todos tuvieron cero fallos, errores y omisiones.

El detector devuelve ubicación y confianza para una representación sintética. Los contratos de identidad y prueba de vida siguen siendo experimentales. El flujo carece de almacenamiento de identidades, cámaras, micrófonos y conexión académica. Quien proporcione un `SyntheticImage` debe verificar que su procedencia sea sintética. Quedan pendientes la evaluación con escenas sintéticas más diversas, diferentes estilos y oclusiones, y la estabilidad prolongada.

Si se autoriza D4, usar un adaptador separado para expresiones visibles en imágenes sintéticas, con su propio conjunto anotado, abstención y revisión de licencias. Las etiquetas no se usarán para atribuir estados psicológicos, predecir rendimiento ni aplicar disciplina.
