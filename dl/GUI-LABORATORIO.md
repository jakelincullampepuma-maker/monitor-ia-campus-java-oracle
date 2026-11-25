# Laboratorio visual de Deep Learning

El laboratorio usa Swing y Java2D en Java 21. Se ejecuta desde el reactor Maven de `dl`. La ventana no inicia Spring Boot, Oracle ni clientes del monorepo. `SyntheticLaboratory` conserva su ciclo explícito y `activated=false`.

## Requisitos y archivos locales

- JDK 21 x64 con `java` y `javac`. En Windows, los motores nativos requieren las bibliotecas de ejecución correspondientes. La validación de referencia usa Oracle JDK 21.0.10 y Maven Wrapper 3.9.16.
- Para YuNet, YOLOX-S y figuras se usa `onnx-cpu`. Para Vosk se usa `voice-cpu`. La instalación inicial puede resolver las dependencias Maven publicadas. Las descargas de modelos son manuales.
- En [VISION-CPU.md](VISION-CPU.md), [YOLO-CPU.md](YOLO-CPU.md) y [VOICE-CPU.md](VOICE-CPU.md) están las revisiones fijadas, las licencias y los SHA-256. Figuras usa el ONNX de 9.759 bytes con SHA-256 `875c411a2564319378734c813591d6497a7bb617b9557400930d820f47eac92f`. Para regenerarlo, ejecutar explícitamente la demo de [NEURAL-NETWORK.md](NEURAL-NETWORK.md) y verificar el hash.
- Para consulta histórica y selección de los WAV, extraer el paquete externo de evidencias históricas D3–D7 o reutilizar los directorios originales. El directorio configurado debe contener `fase03-vision`, `fase04-emoscan`, `fase05-yolo`, `fase06-voz` y `fase06-red-neuronal`. Las imágenes y CSV históricos y los WAV se validan contra el inventario publicado. Una regeneración que difiera en las latencias o en la voz TTS se considera una sesión distinta y no reemplaza la evidencia verificada.
- La ausencia de un archivo permite abrir la ventana. Al cargar el componente o consultar la evidencia aparece el estado correspondiente. Los WAV registrados se pueden reproducir mediante Java Sound en un equipo con línea de salida compatible.

Crear fuera de Git un archivo UTF-8. Las rutas relativas parten de la carpeta que contiene el archivo, no del directorio actual. Usar barras `/` en Windows para evitar los escapes de Java Properties. Se pueden omitir rutas y selecciones.

```properties
model.yunet=models/face_detection_yunet_2023mar.onnx
model.yolox=models/object_detection_yolox_2022nov.onnx
model.vosk=models/vosk-model-small-es-0.42
model.figures=models/fase06-figuras.onnx
evidence.dir=evidencias
yolox.threshold=0.50
samples.YUNET=01-rostro,02-sin-rostro,04-parcial
```

`samples.EMOSCAN`, `samples.YOLOX_S`, `samples.VOICE` y `samples.FIGURES` son filtros opcionales sobre IDs ya registrados, con selección y orden propios. Dejarlos sin declarar muestra el catálogo predeterminado. El umbral de YOLOX admite valores entre 0 y 1 exclusivos. La consulta histórica conserva el umbral original de D5, 0,50.

## Lanzador en Windows

Desde la raíz, con un JDK 21 ya configurado:

```powershell
.\dl\scripts\Start-Laboratorio.ps1 -Config 'D:/laboratorio/lab.properties'
```

Si hace falta, agregar `-JavaHome` con el directorio del JDK. Con la caché disponible, agregar `-Offline` y, si se usa una caché propia, `-WrapperHome` y `-MavenRepository`. Los modos del lanzador son `Both`, `Onnx`, `Voice` e `History`. `History` excluye los proveedores nativos del classpath. La ventana permite preparar EmoScan en Java y consultar el material histórico. El lanzador restaura el entorno de la terminal cuando termina.

Alternativa manual con ambos perfiles:

```powershell
.\mvnw.cmd -B -ntp -pl dl -am -Ponnx-cpu,voice-cpu compile dependency:build-classpath "-Dmdep.includeScope=runtime" "-Dmdep.outputFile=target/lab-runtime-classpath.txt"
$runtime = (Get-Content 'dl/target/lab-runtime-classpath.txt' -Raw).Trim()
$cp = "$((Resolve-Path dl/target/classes).Path);$runtime"
java -cp $cp pe.monitorcampus.dl.desktop.SwingVoiceLaboratory 'D:/laboratorio/lab.properties'
```

Para ONNX sin voz, usar `-Ponnx-cpu` y `pe.monitorcampus.dl.desktop.SwingLaboratory`. Mantener rutas y modelos fuera del repositorio. La caché local puede añadirse a Maven con `-o -Dmaven.repo.local=<caché>` y `MAVEN_USER_HOME`.

## Diseño y comprobación

`StudioWindow` mantiene el estado visual en el EDT. `DesktopService` realiza la carga, procesamiento, consulta de archivos y salida de audio en `SwingWorker`. `Presentation.Result` marca la procedencia. `EvidenceStore` verifica inventario, tamaño, ruta real y SHA-256 antes de decodificar. Las entradas nativas son fixtures procedurales o WAV registrados, con modelos locales fijados. Las curvas Java2D usan la tabla de épocas verificada de D6. El tamaño de imagen se comprueba antes de asignar el raster decodificado.

Para repetir la comprobación visual en una sesión Windows desbloqueada, ejecutar el mismo Maven con `test-compile` en vez de `compile` y anteponer `dl/target/test-classes` al classpath. Invocar `pe.monitorcampus.dl.desktop.VisualProbe CONFIG CONFIG_CONTROL OUTPUT`. La configuración de control debe incluir `model.yunet` con un archivo inexistente. Este controlador usa una ventana real, verifica navegación, carga, inferencia, indisponibilidad y cierre durante una tarea. Escribe capturas con Robot y un CSV de las tablas vistas. Para estabilidad, invocar `pe.monitorcampus.dl.desktop.StabilityRun CONFIG OUTPUT` con el classpath combinado.

Para repetir Surefire preparar `$m`, `$onnx`, `$audio`, `$selection` y `$ignoreEmpty` según [LABORATORIO-CPU.md](LABORATORIO-CPU.md). Definir `dl.voice.output` como el directorio `fase06-voz` del paquete verificado.

```powershell
.\mvnw.cmd @m clean compile
.\mvnw.cmd @m '-Djava.awt.headless=true' test
.\mvnw.cmd @m -Ponnx-cpu @onnx "-Dtest=$selection" $ignoreEmpty test
.\mvnw.cmd @m -Pvoice-cpu @audio '-Dtest=VoskSpanishRecognizerIT,LaboratoryVoiceIT,DesktopVoiceIT' $ignoreEmpty test
.\mvnw.cmd @m -Ponnx-cpu,voice-cpu @onnx @audio "-Dtest=$selection,VoskSpanishRecognizerIT,LaboratoryVoiceIT,DesktopVoiceIT" $ignoreEmpty test
```

Ver el [manual de uso](MANUAL-DE-USUARIO.md), el [guion de exposición](GUIA-DE-EXPOSICION.md) y el [informe de auditoría](AUDITORIA-FINAL.md).

## Validación pendiente en el JDK actualizado

La Fase 08.1 se ejecutó con Oracle JDK 21.0.10 y conserva la caché Maven existente. La actualización es una actividad separada. Oracle publicó JDK 21.0.13.1 el 17 de noviembre de 2026 como actualización crítica. Para la entrega, acordar con I1 la distribución y licencia apropiadas. Oracle JDK 21.0.13 y posteriores se distribuyen bajo Oracle Technology Network License Agreement. Oracle distingue el uso personal y de desarrollo sin coste de otros usos sujetos a las condiciones aplicables. [Notas oficiales](https://www.oracle.com/java/technologies/javase/21-0-13-1-relnotes.html) · [Descargas y condiciones](https://www.oracle.com/java/technologies/downloads/)

1. Tras la aprobación, descargar el archivo comprimido oficial de Windows x64 y comparar su SHA-256 con el publicado por Oracle usando `Get-FileHash -Algorithm SHA256`. Extraerlo en una carpeta separada.
2. En una sesión de PowerShell, fijar `JAVA_HOME` al directorio extraído y anteponer su carpeta `bin` a `PATH`. Confirmar el compilador con `javac -version` y el runtime con `java -version`. Para el lanzador se puede usar `-JavaHome` con el mismo directorio.
3. Repetir `clean compile`, las selecciones Surefire de esta guía y la comprobación visual con ambos perfiles. Validar la compatibilidad de los motores nativos y conservar los XML por módulo. Repetir el procedimiento en un segundo equipo con el archivo de configuración relativo y los artefactos verificados.
