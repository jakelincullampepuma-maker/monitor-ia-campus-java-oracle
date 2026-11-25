# EmoScan experimental en CPU · D4

## Objetivo y selección

EmoScan clasifica tres convenciones de dibujo: `SMILE` para sonrisa visible, `FROWN` para cejas fruncidas y `NEUTRAL` para la geometría de referencia. El resultado describe el dibujo. La abstención indica que la muestra no satisface las condiciones de inferencia o que el modelo tiene margen insuficiente.

| Alternativa | Decisión |
|---|---|
| A. Modelo ONNX externo | Se revisó FERPlus como candidato. Su ficha enumera categorías como felicidad, ira y tristeza, cuya semántica no coincide con los trazos que se anotan aquí. No se cargó ni se reasignaron sus etiquetas. |
| B. Modelo artificial propio | Se entrenó una red densa en Java 21 con rasgos extraídos de ilustraciones de Java2D. Se comprobó en Windows x64. |
| C. Regla geométrica | Comparador fijo sobre la curvatura de la boca. Los límites son +0,22 para sonrisa y −0,22 para ceño, con neutral en el intervalo restante y los mismos controles de exclusión. |

La estrategia elegida añade código Java e ilustraciones originales generadas en ejecución. No incorpora archivos de pesos, imágenes de terceros ni nuevas dependencias o licencias externas. Se conserva el perfil `onnx-cpu` para las integraciones anteriores con DJL 0.40.0 y ONNX Runtime 1.21.1.

[Ficha de FERPlus en ONNX Model Zoo](https://github.com/onnx/models/blob/main/validated/vision/body_analysis/emotion_ferplus/README.md) · [Etiquetas publicadas por el proyecto FERPlus](https://github.com/microsoft/FERPlus)

## Arquitectura y ciclo de vida

~~~mermaid
flowchart LR
    I["Ilustración sintética"] --> G["Recorte y rasgos"]
    G --> M["Red 2 → 8 → 3"]
    G --> B["Regla geométrica"]
    M --> A["Etiqueta o abstención"]
    A --> E["Matriz, CSV y PNG"]
    B --> E
~~~

- `EmoScanClassifier.train()` genera entrenamiento y validación y aprende los pesos en memoria tras una llamada explícita. `evaluate(SyntheticImage)` conserva la firma `InferenceResult<Optional<Prediction>>`. La red queda de solo lectura tras el entrenamiento. No mantiene sesiones nativas ni archivos abiertos.
- `ExpressionGeometry` busca un óvalo claro sobre fondo oscuro mediante un umbral de 128 y comprueba dimensiones, proporción, relleno y que el recorte no toque el borde. Redimensiona al raster 48×48 y normaliza la intensidad a [0,1]. Comprueba dos regiones de ojos, extrae centroides de tinta y calcula dos rasgos, la curvatura vertical de la boca y el descenso relativo de la zona interior de las cejas.
- `ExpressionNetwork` aprende 51 parámetros. Usa 8 unidades ocultas `tanh`, 3 puntuaciones `softmax`, entropía cruzada y descenso estocástico durante 180 épocas con tasa 0,035 y semilla 404. Las puntuaciones ordenan las clases experimentales y no tienen calibración probabilística.
- Una entrada nula o un lienzo menor de 32×32 se rechaza explícitamente. Un recorte ausente, incompleto, ambiguo o de confianza insuficiente devuelve `Success(Optional.empty())`. Un fallo de cálculo se representa con `INFERENCE_ERROR`. `EmoScanDemo.main(String[])` recibe la carpeta de salida, ejecuta la evaluación y cierra los recursos gráficos tras cada PNG.

No se conecta `OnnxFaceDetector` al clasificador. El detector de D3 continúa independiente. `DjlCandidate` conserva `activated=false` y los indicadores académicos quedan intactos.

## Particiones y protocolo

| Partición | Semilla | Familias etiquetadas | Etiquetadas | Controles | Total |
|---|---:|---:|---:|---:|---:|
| Entrenamiento | 401 | 18, IDs 0–17 | 162 | 0 | 162 |
| Validación | 402 | 6, IDs 100–105 | 54 | 12 | 66 |
| Prueba | 413 | 9, IDs 200–208 | 81 | 12 | 93 |

Las familias determinan proporción, grosor, geometría, contraste e iluminación. Dentro de una familia se varían posición y tamaño. Todas las variantes de una familia quedan juntas. Los controles de validación y prueba incluyen, en cada partición, cuatro dibujos ambiguos, cuatro recortados y cuatro escenas sin rostro. Los lienzos inválidos se verifican en JUnit.

La referencia se genera junto con el dibujo. Las tres últimas familias de prueba incluyen trazos etiquetados deliberadamente sutiles. Durante el desarrollo se diagnosticó pérdida de trazos finos por el muestreo en entrenamiento. Se ajustaron el grosor y la masa mínima de tinta y se fijó la semilla de prueba 413 antes de ejecutar predicciones sobre ese conjunto definitivo.

La validación eligió por aciertos un punto de una rejilla fija de confianza y margen. En caso de empate se conservó el criterio más estricto de los recorridos primero. La política resultante exige puntuación ≥ 0,90 y diferencia respecto del segundo ≥ 0,30. La entrada también se excluye cuando sonrisa y fruncimiento superan simultáneamente 0,32 en sus respectivos rasgos. No se reajustó esta política con las predicciones de prueba.

## Resultados del conjunto cerrado

Filas de referencia y columnas de predicción en orden `SMILE`, `FROWN`, `NEUTRAL`, abstención. La fila final agrupa los 12 controles.

| Referencia | Red · SMILE | Red · FROWN | Red · NEUTRAL | Red · abst. | Regla · SMILE | Regla · FROWN | Regla · NEUTRAL | Regla · abst. |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| SMILE | 21 | 0 | 6 | 0 | 21 | 0 | 6 | 0 |
| FROWN | 0 | 21 | 4 | 2 | 0 | 12 | 15 | 0 |
| NEUTRAL | 0 | 0 | 27 | 0 | 0 | 0 | 27 | 0 |
| Control | 0 | 0 | 0 | 12 | 0 | 0 | 0 | 12 |

| Clase | Precisión red | Recall red | F1 red | Precisión regla | Recall regla | F1 regla |
|---|---:|---:|---:|---:|---:|---:|
| SMILE | 100,00 % | 77,78 % | 87,50 % | 100,00 % | 77,78 % | 87,50 % |
| FROWN | 100,00 % | 77,78 % | 87,50 % | 100,00 % | 44,44 % | 61,54 % |
| NEUTRAL | 72,97 % | 100,00 % | 84,38 % | 56,25 % | 100,00 % | 72,00 % |

Exactitud sobre los 81 etiquetados, contando abstenciones como no aciertos: red 69/81 (85,19 %) y regla 60/81 (74,07 %). Cobertura sobre los 93 casos: red 79/93 (84,95 %) y regla 81/93 (87,10 %). Hubo 14 y 12 abstenciones respectivamente. Una abstención etiquetada reduce el recall. Si un denominador es cero, la métrica correspondiente se registra como indefinida.

## Rendimiento medido

Windows 11 x64, Intel Core i7-13620H, Oracle Java 21.0.10 y JVM de Surefire. Preparación significa generar entrenamiento y validación, entrenar y seleccionar la política. Se hizo una primera inferencia seguida de 10 calentamientos y 100 ejecuciones cronometradas sobre la misma ilustración, antes de exportar los PNG.

| Medida | Resultado |
|---|---:|
| Preparación | 251,216 ms |
| Primera inferencia | 1,438 ms |
| Latencia caliente mínima / máxima | 0,036400 / 0,214600 ms |
| Media / mediana | 0,045309 / 0,042950 ms |
| p95 | 0,063200 ms |

Las 110 repeticiones produjeron la misma predicción y puntuación. `System.nanoTime()` mide el recorte, la extracción de rasgos y la decisión. El p95 es la muestra 95 entre las 100 ordenadas. Se observó heap usado con `MemoryMXBean` y memoria virtual comprometida de todo el proceso con `OperatingSystemMXBean`. No se forzó la recolección.

| Punto | Heap usado (MiB) | Memoria virtual comprometida (MiB) |
|---|---:|---:|
| Antes de preparar | 16,034 | 509,336 |
| Después de preparar | 9,782 | 520,172 |
| Primera inferencia | 13,782 | 522,309 |
| Después de calentar | 13,782 | 520,730 |
| Después de 100 muestras | 13,782 | 520,484 |

## Reproducción y evidencias

Ejecutar desde la raíz. Para la integración anterior se usan los archivos locales verificados de [D2](ONNX-CPU.md) y [D3](VISION-CPU.md). Al resolver Maven por primera vez se puede retirar `-o`.

~~~powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$work = (Resolve-Path '..\work').Path
$env:MAVEN_USER_HOME = Join-Path $work 'fase00-maven-wrapper'
$cache = Join-Path $work 'fase00-maven-repository'
$add = Join-Path $work 'fase02-test_add.onnx'
$yu = Join-Path $work 'face_detection_yunet_2023mar.onnx'
$outputs = (New-Item -ItemType Directory -Path '..\outputs' -Force).FullName
$output = Join-Path $outputs 'fase04-emoscan'
$mvn = @('-o','-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
.\mvnw.cmd @mvn clean test
.\mvnw.cmd @mvn compile
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.onnx.model=$add" "-Ddl.yunet.model=$yu" '-Dtest=*Test,OnnxAddModelIT,OnnxFaceDetectorIT' -Dsurefire.failIfNoSpecifiedTests=false test
.\mvnw.cmd @mvn "-Ddl.emoscan.output=$output" -Dtest=EmoScanDemoIT -Dsurefire.failIfNoSpecifiedTests=false test
~~~

La demo y la evaluación escriben en `../outputs/fase04-emoscan`. Se exportan los 93 PNG y `resultados.csv`. Ejemplos: `200-smile-0.png`, `200-frown-0.png` y `200-neutral-0.png` muestran las tres clases; `206-smile-1.png` muestra un error; `209-ambiguous.png` muestra abstención. El dibujo original se presenta con el recorte cuando existe.

Maven aprobó 50 pruebas ordinarias y 57 con el perfil nativo, todas sin fallos, errores u omisiones. D4 agrega nueve pruebas ordinarias. Las siete nativas siguen siendo las de D2 y D3. La demo se verificó aparte.

## Límites y propuesta para D5

Las ilustraciones comparten un generador y tienen geometría frontal y contrastada. Las familias disjuntas evalúan variación dentro de ese generador. El modelo depende de dos rasgos, confunde trazos débiles y puede asignar puntuación alta a un error. Los resultados no caracterizan rostros reales ni permiten atribuir estados emocionales, atención, desempeño o disciplina. El usuario del contrato debe garantizar la procedencia sintética. El flujo carece de acceso a cámaras, identidades, Oracle o decisiones académicas.

Si se autoriza D5, evaluar un detector YOLO para objetos con pesos y código de licencia verificada, apartar un conjunto de objetos sintéticos anotado y conservar la inicialización explícita y la evaluación aislada del sistema académico. El adaptador de objetos tendría contratos y métricas propios.
