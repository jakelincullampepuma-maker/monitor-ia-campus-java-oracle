# Inferencia ONNX en CPU · D2

## Motor y alcance

El perfil Maven `onnx-cpu` añade una dependencia directa, el adaptador oficial `ai.djl.onnxruntime:onnxruntime-engine:0.40.0`. Su versión procede del BOM de DJL del POM raíz. El adaptador resuelve `com.microsoft.onnxruntime:onnxruntime:1.21.1` en alcance de ejecución y comparte `ai.djl:api:0.40.0` con `dl/`. El árbol resuelto contiene un solo motor y una sola versión del API. El API de DJL mantiene las transitivas que ya usaba el módulo: Gson 2.13.2, JNA 5.18.1, Commons Compress 1.27.1 y SLF4J API 2.0.20. Sus subdependencias se pueden consultar con el comando de árbol.

El JAR CPU de ONNX Runtime, de 136 888 228 bytes, incluye `onnxruntime.dll` y `onnxruntime4j_jni.dll` bajo `ai/onnxruntime/native/win-x64/`. El binding carga esas bibliotecas en el proceso de Java al usar el motor. La máquina ya disponía de Microsoft Visual C++ Redistributable x64 14.50.35719. El adaptador advierte de posibles incompatibilidades de las bibliotecas de Windows con algunas distribuciones de Java. La ejecución nativa validó específicamente Oracle JDK 21.0.10 x64 en esta máquina. El adaptador y el API de DJL usan Apache-2.0. ONNX Runtime usa MIT e incluye avisos de terceros en el JAR. Si se redistribuyen binarios, se deben conservar las licencias y avisos aplicables.

Se consideró llamar directamente a la API Java de ONNX Runtime. El adaptador oficial funcionó con el BOM existente y permitió mantener la gestión de modelo, predictor y tensores dentro del API de DJL.

- [Adaptador ONNX Runtime de DJL](https://djl.ai/engines/onnxruntime/onnxruntime-engine/)
- [Gestión de dependencias de DJL](https://djl.ai/docs/development/dependency_management.html)
- [Java y plataformas de ONNX Runtime](https://onnxruntime.ai/docs/get-started/with-java.html)
- [POM publicado del adaptador 0.40.0](https://repo.maven.apache.org/maven2/ai/djl/onnxruntime/onnxruntime-engine/0.40.0/onnxruntime-engine-0.40.0.pom)
- [ONNX Runtime 1.21.1 y licencia](https://central.sonatype.com/artifact/com.microsoft.onnxruntime/onnxruntime/1.21.1)

## Modelo de ensayo

| Campo | Valor |
|---|---|
| Nombre y origen | `test_add`, caso de conformidad oficial de ONNX |
| Revisión | ONNX `v1.19.1`, commit `b751946c3d59a3c8358abcc0569b59e6ddb08cdd` |
| Licencia de origen | Apache-2.0. Mantener avisos y licencia cuando corresponda si se redistribuye. |
| Tamaño | 129 bytes |
| SHA-256 | `93cf0438706cddabf683adc8b13c8a17c4b8b12d8bccb1b041268e1f4dff0a2d` |
| Grafo | `Add` en el dominio ONNX estándar, opset 14, IR 7. El grafo carece de pesos entrenados. |
| Entradas y salida | `x`, `y` y `sum`, todos `FLOAT32 [3, 4, 5]`, 60 elementos por tensor, aplanados por filas en Java. |
| Oráculo de la demo | Para `i` de 0 a 59, `x[i] = i`, `y[i] = 0.5 × i − 10` y `sum[i] = 1.5 × i − 10`. |

El SHA-256 se calculó sobre el archivo obtenido del tag y se contrastó con los bytes recuperados del commit exacto. La suma tiene un único operador y las entradas de ensayo usan enteros y mitades representables en `FLOAT32`. La demo admite un error absoluto de `1e-6` por elemento y espera una coincidencia exacta para estos datos.

- [Archivo ONNX en el commit fijado](https://raw.githubusercontent.com/onnx/onnx/b751946c3d59a3c8358abcc0569b59e6ddb08cdd/onnx/backend/test/data/node/test_add/model.onnx)
- [Generador oficial del caso de conformidad](https://github.com/onnx/onnx/blob/v1.19.1/onnx/backend/test/case/node/add.py)
- [Licencia de ONNX v1.19.1](https://github.com/onnx/onnx/blob/v1.19.1/LICENSE)
- [Especificación del operador Add](https://onnx.ai/onnx/operators/onnx__Add.html)

## Ciclo de vida

~~~mermaid
flowchart LR
    P["Ruta local y SHA-256"] --> M["OnnxAddModel.open"]
    M --> D["DJL Predictor en CPU"]
    I["x, y sintéticos"] --> D
    D --> A["ONNX Runtime · Add"]
    A --> O["sum y latencia"]
    M --> C["close · predictor y modelo"]
~~~

`open(Path)` comprueba extensión, tamaño y SHA-256 y carga los mismos bytes que verificó, con un hilo intraoperador y uno interoperador. `isEngineRegistered()` permite consultar el registro del proveedor. La inicialización ocurre durante `open()`. `infer(float[], float[])` valida longitud y valores finitos, crea tensores con nombre, ejecuta `Predictor.predict` y comprueba el nombre, tipo, forma y finitud de la salida nativa. La salida se copia a memoria Java. La sesión es secuencial y se cierra con `try-with-resources`. Para reiniciarla se vuelve a llamar a `open()`.

Los errores de archivo son `IOException`. Las entradas inválidas se rechazan antes de predecir y una sesión cerrada devuelve `IllegalStateException`. `OnnxExecutionException.stage()` distingue `ENGINE_UNAVAILABLE`, `MODEL_LOAD` e `INFERENCE`, con la causa original. Los tests unitarios cubren archivos inexistentes o alterados y copias defensivas. La integración valida la salida, errores de entrada, desbordamiento real, recuperación y reinicio.

## Reproducción en PowerShell

Ejecutar desde la raíz. Ajustar el JDK si la instalación local usa otra ruta. Las rutas `../work` sitúan el fixture y la caché fuera del repositorio. El paso de descarga se ejecuta de forma explícita y solo para esta demostración.

~~~powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$work = (New-Item -ItemType Directory -Path '..\work' -Force).FullName
$env:MAVEN_USER_HOME = Join-Path $work 'fase00-maven-wrapper'
$cache = Join-Path $work 'fase00-maven-repository'
$model = Join-Path $work 'fase02-test_add.onnx'
$url = 'https://raw.githubusercontent.com/onnx/onnx/b751946c3d59a3c8358abcc0569b59e6ddb08cdd/onnx/backend/test/data/node/test_add/model.onnx'
curl.exe --fail --silent --show-error --location $url --output $model
if ($LASTEXITCODE -ne 0) { throw 'Falló la descarga explícita del fixture ONNX' }
$hash = (Get-FileHash -LiteralPath $model -Algorithm SHA256).Hash
if ($hash -ne '93cf0438706cddabf683adc8b13c8a17c4b8b12d8bccb1b041268e1f4dff0a2d') {
    throw 'El SHA-256 del fixture ONNX no coincide'
}

$mvn = @('-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
.\mvnw.cmd @mvn clean test
.\mvnw.cmd @mvn compile
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.onnx.model=$model" test
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.onnx.model=$model" -Dtest=OnnxAddDemoIT -Dsurefire.failIfNoSpecifiedTests=false test
.\mvnw.cmd @mvn -Ponnx-cpu "-Ddl.onnx.model=$model" test dependency:tree
~~~

El primer uso de Maven y del perfil resuelve artefactos de Maven Central. Una vez poblada la caché, `-o` permite repetir las pruebas y la demo sin red. El perfil requiere el fixture local para la integración y falla si se omite su ruta. La demo se ejecuta por separado en una JVM de Surefire que invoca `OnnxAddDemo.main(String[])`. El archivo ONNX y los binarios nativos permanecen fuera de los archivos versionados.

## Resultado medido

Muestra del 24 de noviembre de 2026. Windows 11 x64, Intel Core i7-13620H con 16 procesadores lógicos, 23,67 GiB de RAM visibles, Oracle JDK 21.0.10, Maven 3.9.16, DJL 0.40.0 y ONNX Runtime 1.21.1 CPU. Los 60 valores coincidieron exactamente en las 111 llamadas de la demo. Los seis primeros fueron `[-10.0, -8.5, -7.0, -5.5, -4.0, -2.5]` y el último fue `78.5`.

| Medida | Resultado |
|---|---:|
| Apertura, incluida verificación, inicialización y creación del predictor | 251,174 ms |
| Primera inferencia | 12,161 ms |
| Calentamiento adicional | 10 inferencias |
| Inferencias en caliente medidas | 100 |
| Mínima en caliente | 76,500 µs |
| Máxima en caliente | 386,900 µs |
| Media en caliente | 136,835 µs |
| Mediana en caliente | 124,000 µs |
| Percentil 95 en caliente | 257,700 µs |

La latencia usa `System.nanoTime()` alrededor de `Predictor.predict`, que incluye preparación de tensores, ejecución y extracción de salida. Quedan fuera la validación Java previa y la comparación con el oráculo. El p95 usa rango ascendente 95 de 100. El heap usado se consultó con `MemoryMXBean` y la memoria virtual comprometida del proceso con `com.sun.management.OperatingSystemMXBean`. Son muestras en puntos fijos sin forzar recolección, con la JVM de Surefire incluida. La memoria comprometida no representa el conjunto residente ni permite aislar el consumo nativo del motor.

| Punto de muestreo | Heap usado (MiB) | Memoria virtual comprometida (MiB) |
|---|---:|---:|
| Antes de abrir | 16,000 | 515,367 |
| Tras abrir | 20,000 | 522,000 |
| Tras la primera inferencia | 20,000 | 523,348 |
| Tras calentar | 20,000 | 523,410 |
| Tras 100 muestras | 20,000 | 523,867 |
| Tras cerrar | 20,000 | 523,051 |

La línea ordinaria ejecutó 33 pruebas del reactor y el perfil ejecutó 37, incluidas las cuatro pruebas nativas. La demostración separada ejecutó un caso. Todas pasaron. Surefire informó que SLF4J usó su logger sin operaciones por ausencia de proveedor. La JVM y la inferencia completaron las ejecuciones con esa configuración.

## Límites y preparación para D3

D2 valida un único grafo matemático, formas fijas y una sola sesión serial por instancia. La muestra corta permite observar estabilidad funcional y el ciclo de vida. Quedan pendientes pruebas prolongadas de memoria, carga concurrente y rendimiento de modelos de visión. La demo mantiene la sesión local y preserva la disponibilidad académica desactivada.

Para D3, el siguiente paso sujeto a revisión es conservar esta separación y probar un detector con imágenes faciales sintéticas y un modelo previamente autorizado. Se deberán documentar preprocesamiento, mapeo de cajas, tolerancias, fallos y latencia, con el adaptador de visión aislado de los endpoints y sin registros de asistencia. La selección del detector y el uso de dispositivos requieren su propia revisión.
