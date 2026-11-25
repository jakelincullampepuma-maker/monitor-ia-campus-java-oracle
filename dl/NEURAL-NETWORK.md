# Clasificador neuronal de figuras sintéticas · D6-B

## Estrategia y arquitectura

La red se entrena en **Java 21** y la inferencia de evaluación se ejecuta en **DJL 0.40.0 y ONNX Runtime CPU 1.21.1**. DJL documenta ONNX Runtime como motor de inferencia básica. Se evitó sumar un segundo motor de entrenamiento. El entrenamiento mediante DJL queda pendiente. La exportación se genera en Java y conserva una referencia de cálculo en Java para verificar paridad. No se incorporaron licencias de modelos o datos externos para esta red.

- [Capacidades de los motores de DJL](https://djl.ai/docs/engine.html) · [IR ONNX](https://onnx.ai/onnx/repo-docs/IR.html)

| Campo | Diseño |
|---|---|
| Entrada | Luminancia y ocupación en una cuadrícula 12×12, tras recortar el primer plano oscuro y promediar 9 submuestras por celda |
| Red | Densa `144→16→3`, `tanh` y `softmax`, **2 371 parámetros** |
| Entrenamiento | Entropía cruzada, descenso estocástico, tasa 0,018, 70 épocas y semilla 664 |
| Selección | Menor pérdida de validación. La prueba se genera después de entrenar. |
| Baseline | Prototipo medio de las 144 ocupaciones por clase, ajustado con entrenamiento, con distancia euclidiana al cuadrado |
| Artefacto | ONNX propio, IR 7, opset 13, `Gemm → Tanh → Gemm → Softmax`, entrada `raster FLOAT32 [1,144]` y salida `scores FLOAT32 [1,3]` |

`ShapeNetwork.train()` devuelve la red y el historial. `features(BufferedImage)` valida el raster, `predict(float[])` calcula la referencia Java y `toOnnx()` serializa los pesos. `ShapeOnnxSession.open(ShapeNetwork)` abre el grafo verificado por paridad. `predict(float[])` devuelve `InferenceResult<Scores>`, y `close()` libera predictor y modelo. Los cierres y reaperturas se comprueban por separado.

La primera ejecución detectó un problema de conversión de imágenes grises antes de entrenar. Para `TYPE_BYTE_GRAY` se leen muestras directas del raster. En otras imágenes se usa luminancia RGB. No hubo reajuste con las etiquetas de prueba.

## Datos, protocolo y resultados

Las imágenes Java2D varían tamaño, posición, rotación, relación de aspecto, intensidad y fondo, y tienen ruido sintético. Las familias se mantienen en una sola partición. La prueba incluye tres familias con figuras más pequeñas y mayor ruido. Se conservan seis rectángulos redondeados ambiguos sin clase de referencia.

| Partición | Semilla | Familias etiquetadas | Figuras etiquetadas | Ambiguas |
|---|---:|---:|---:|---:|
| Entrenamiento | 661 | 24 | 144 | 0 |
| Validación | 662 | 8 | 48 | 0 |
| Prueba | 663 | 12 | 72 | 6 |

Se eligió la época **70** por pérdida de validación. La pérdida de entrenamiento fue **0,001671** y la de validación **0,002632**. La pérdida de prueba fue **0,013733**. DJL/ONNX obtuvo **72/72** aciertos y los prototipos **62/72 (86,11 %)**. Los seis casos ambiguos se exportaron y se excluyeron de la exactitud y de las matrices. Los 78 casos conservaron la misma clase en Java y ONNX, con error máximo absoluto **0,000000119** y tolerancia 0,00001.

| Referencia | Red · Círculo | Red · Triángulo | Red · Cuadrado | Baseline · Círculo | Baseline · Triángulo | Baseline · Cuadrado |
|---|---:|---:|---:|---:|---:|---:|
| Círculo | 24 | 0 | 0 | 24 | 0 | 0 |
| Triángulo | 0 | 24 | 0 | 0 | 21 | 3 |
| Cuadrado | 0 | 0 | 24 | 7 | 0 | 17 |

Para la red, precisión, recall y F1 fueron 100 % en las tres clases etiquetadas. En el baseline, los F1 fueron 87,27 % para círculo, 93,33 % para triángulo y 77,27 % para cuadrado. No se observaron errores de la red en este conjunto. Las diez equivocaciones del baseline y los controles sin etiqueta quedan en las tarjetas y el CSV. La separación por familias no elimina la dependencia del generador único y sus reglas de contraste.

## Rendimiento y artefacto

El ONNX reproducible mide **9 759 bytes**. Su SHA-256 observado fue `875c411a2564319378734c813591d6497a7bb617b9557400930d820f47eac92f`. Se verificaron bytes idénticos al entrenar dos veces en el entorno de prueba.

| Medida | Resultado |
|---|---:|
| Entrenamiento y selección | 255,722 ms |
| Apertura de DJL/ONNX | 308,594 ms |
| Primera inferencia ONNX | 22,8834 ms |
| Mínima / máxima en caliente | 0,1069 / 3,0454 ms |
| Media / mediana en caliente | 0,2446 / 0,1774 ms |
| p95 en caliente | 0,3799 ms |

El benchmark usó 10 calentamientos y 100 inferencias del mismo vector de la primera figura, con un hilo intraoperador y uno interoperador. La latencia mide la inferencia sobre el vector ya preparado, sin renderizar imágenes. Equipo Windows 11 x64, Intel Core i7-13620H y Oracle Java 21.0.10.

| Punto | Heap usado (MiB) | Memoria virtual comprometida (MiB) |
|---|---:|---:|
| Antes de entrenar | 16,056 | 512,305 |
| Red seleccionada | 24,056 | 516,098 |
| Después de 100 muestras | 6,591 | 530,344 |
| Tras evaluar, generar tarjetas y cerrar | 138,591 | 536,016 |

Las muestras del heap vienen de `MemoryMXBean` y las del proceso de `OperatingSystemMXBean.getCommittedVirtualMemorySize()`. Incluyen la JVM de Surefire y dependen del momento de recolección. La memoria comprometida no equivale a memoria residente o consumo nativo aislado.

## Reproducción y evidencias

La demostración entrena, exporta, comprueba paridad y mide inferencia mediante una JVM de Surefire. Desde la raíz, configurar JDK 21, `MAVEN_USER_HOME` y `$cache` como en [ONNX-CPU.md](ONNX-CPU.md). Usar `$shapeOutput` para la ruta absoluta de `../outputs/fase06-red-neuronal` y `$shapeOnnx` para `../work/fase06-figuras.onnx`.

~~~powershell
$mvn = @('-o','-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
.\mvnw.cmd @mvn -Ponnx-cpu -Dtest=ShapeOnnxIT -Dsurefire.failIfNoSpecifiedTests=false test
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.shapes.output=$shapeOutput" "-Ddl.shapes.onnx=$shapeOnnx" -Dtest=ShapeDemoIT -Dsurefire.failIfNoSpecifiedTests=false test
~~~

`../outputs/fase06-red-neuronal` contiene `perdida.png`, `exactitud.png`, `comparacion.png`, 78 tarjetas y cuatro CSV: `epocas.csv`, `metricas.csv`, `confusion.csv` y `predicciones.csv`. El archivo ONNX queda en `work`. La red usa solo figuras artificiales, sin datos ni consecuencias académicas. En D7 se puede evaluar un adaptador de laboratorio con activación explícita, concurrencia y aislamiento de los flujos académicos.
