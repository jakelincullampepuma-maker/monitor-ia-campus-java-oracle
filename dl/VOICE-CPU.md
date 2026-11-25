# Reconocimiento experimental de comandos en español · D6-A

## Alcance y artefactos

El perfil `voice-cpu` incorpora `com.alphacephei:vosk:0.3.45` y registra fuentes nativas opcionales mediante Build Helper 3.6.1. Maven Central declara Apache-2.0 para Vosk. El JAR de 25 861 916 bytes contiene `win32-x86-64/libvosk.dll`, `libstdc++-6.dll`, `libwinpthread-1.dll` y `libgcc_s_seh-1.dll`. La dependencia JNA 5.7.0 de Vosk se excluye para conservar JNA 5.18.1, ya utilizada por el API de DJL. Gson, también presente por DJL, interpreta los segmentos JSON. Se verificó la carga con Oracle Java 21.0.10 y Windows 11 x64. Los binarios de terceros permanecen en la caché Maven y cualquier distribución deberá conservar sus avisos aplicables.

Se usó `vosk-model-small-es-0.42` de Alpha Cephei. El catálogo oficial indica Apache-2.0, modelo pequeño para español y alimentación local. El ZIP oficial mide **39 817 833 bytes** y su SHA-256 calculado es `09b239888f633ef2f0b4e09736e3d9936acfd810bc65d53fad45261762c6511f`. La apertura verifica el inventario y SHA-256 de los 14 archivos extraídos, incluidos el modelo acústico, las redes FST, la configuración y los i-vectors. El modelo queda fuera de Git.

- [Vosk offline](https://alphacephei.com/vosk/) · [Instalación](https://alphacephei.com/vosk/install) · [Código de Vosk](https://github.com/alphacep/vosk-api)
- [Catálogo y licencia del modelo español](https://alphacephei.com/vosk/models) · [ZIP oficial](https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip)
- [POM oficial de Vosk 0.3.45](https://central.sonatype.com/artifact/com.alphacephei/vosk/0.3.45) · [Síntesis local de Windows](https://learn.microsoft.com/en-us/uwp/api/windows.media.speechsynthesis.speechsynthesizer)

## Flujo e interpretación

`VoiceRecognizer.recognize(Path)` devuelve `InferenceResult<Recognition>`. La apertura de `VoskSpanishRecognizer.open(Path)` es explícita. `WavAudio` admite WAV PCM16 mono little-endian de 16–48 kHz, archivos de hasta 1 100 000 bytes y audio de hasta 10 segundos. Rechaza datos incompletos y convierte a 16 kHz. Se crea y cierra un reconocedor por archivo. El modelo se cierra por sesión y se puede volver a abrir.

La gramática incluye las frases completas autorizadas y `[unk]`. La normalización elimina diacríticos, unifica mayúsculas y separadores, y exige coincidencia completa. Se admiten variantes de cursos, notas, horario, asistencia, recomendaciones y ayuda. Frases incompletas, mixtas o desconocidas devuelven `UNKNOWN`. Un archivo inválido devuelve `INFERENCE_ERROR` y una sesión cerrada `UNAVAILABLE`. La salida es una intención experimental sin conexión académica.

## Corpus y resultados reales

`scripts/New-SyntheticSpeech.ps1` genera los WAV mediante las voces locales WinRT de Windows **Microsoft Sabina y Microsoft Raul (es-MX)**, usando distintas velocidades SSML. No se incluyen paquetes de voz de Microsoft ni grabaciones humanas. El uso verificado es la generación local de WAV de ensayo con las voces instaladas. Los seis WAV de desarrollo ejercitan las frases canónicas y no entran en el cómputo. La prueba incluye doce comandos, dos de cada intención, y cinco controles: desconocido, incompleto, ambiguo, silencio y ruido sintético con semilla 466.

| Referencia / predicción | Cursos | Notas | Horario | Asistencia | Recomendaciones | Ayuda | UNKNOWN |
|---|---:|---:|---:|---:|---:|---:|---:|
| Cursos | 2 | 0 | 0 | 0 | 0 | 0 | 0 |
| Notas | 0 | 2 | 0 | 0 | 0 | 0 | 0 |
| Horario | 0 | 0 | 2 | 0 | 0 | 0 | 0 |
| Asistencia | 0 | 0 | 0 | 2 | 0 | 0 | 0 |
| Recomendaciones | 0 | 0 | 0 | 0 | 2 | 0 | 0 |
| Ayuda | 0 | 0 | 0 | 0 | 0 | 2 | 0 |
| UNKNOWN | 0 | 0 | 0 | 0 | 0 | 0 | 5 |

Pasaron 12/12 intenciones válidas y 5/5 controles con abstención. Hubo 0 intenciones incorrectas y 0 falsas activaciones observadas. La transcripción de «encender la luz» quedó vacía y la frase mixta perdió «y». Ambas correspondieron a una abstención correcta. El WER normalizado fue **4/43 (9,30 %)** sobre los 15 archivos con habla y referencia. Silencio y ruido se excluyen de ese denominador. Los 17 archivos sumaron 32,34531 segundos. Dos voces es-MX y un conjunto pequeño de frases con gramática cerrada limitan la generalización.

## Rendimiento en CPU

| Medida | Resultado |
|---|---:|
| Apertura con verificación de 14 archivos | 1 155,273 ms |
| Primera inferencia, audio de 2,3815 s | 90,633 ms |
| Mínima / máxima en caliente | 63,515 / 77,601 ms |
| Media / mediana en caliente | 69,164 / 68,919 ms |
| p95 en caliente | 74,440 ms |
| Factor de tiempo real agregado sobre la prueba | 0,031595 |

Las latencias incluyen lectura, preparación del audio, reconocimiento y decisión de intención. Se usaron 10 calentamientos y 100 repeticiones del primer comando en la misma JVM, con salida constante. El RTF divide la suma de latencias de las 17 evaluaciones por la duración total de sus archivos. Mediciones con Windows 11 x64, Intel Core i7-13620H, Oracle Java 21.0.10 y Vosk 0.3.45.

| Punto | Heap usado (MiB) | Memoria virtual comprometida (MiB) |
|---|---:|---:|
| Antes de abrir | 16,000 | 512,590 |
| Modelo abierto | 20,000 | 1 003,105 |
| Tras el benchmark | 25,708 | 990,945 |
| Tras evaluar y cerrar | 73,708 | 898,277 |

Se usaron `MemoryMXBean` y `OperatingSystemMXBean.getCommittedVirtualMemorySize()`. La última muestra incluye el trabajo de generar las tarjetas. La métrica del proceso incluye la JVM de Surefire y no identifica memoria residente ni memoria exclusiva de Vosk.

## Ejecución y evidencias

Desde la raíz, configurar el JDK 21 en la sesión y reutilizar la caché Maven y `MAVEN_USER_HOME` indicados en [ONNX-CPU.md](ONNX-CPU.md). Obtener manualmente el ZIP oficial en `../work`, comprobar el SHA indicado y extraer la carpeta `vosk-model-small-es-0.42`. Configurar `$voiceModel` con esa ruta y `$voiceOutput` con la ruta absoluta de `../outputs/fase06-voz`.

~~~powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\dl\scripts\New-SyntheticSpeech.ps1 -Output $voiceOutput
$mvn = @('-o','-B','-ntp',"-Dmaven.repo.local=$cache",'-pl','dl','-am')
.\mvnw.cmd @mvn -Pvoice-cpu "-Ddl.voice.model=$voiceModel" "-Ddl.voice.output=$voiceOutput" -Dtest=VoskSpanishRecognizerIT -Dsurefire.failIfNoSpecifiedTests=false test
.\mvnw.cmd @mvn -Pvoice-cpu "-Ddl.voice.model=$voiceModel" "-Ddl.voice.output=$voiceOutput" -Dtest=VoiceDemoIT -Dsurefire.failIfNoSpecifiedTests=false test
~~~

La primera resolución de Maven puede requerir retirar `-o`. Las evidencias están en `../outputs/fase06-voz`, con `wav/`, `tarjetas/`, `referencias.csv`, `resultados.csv` y `confusion.csv`. Los casos de archivo ausente, inválido, estéreo, largo y truncado se comprueban por separado en JUnit. El paquete activo usa únicamente archivos locales, sin cámara, micrófono ni identificación de hablantes. Una posible integración D7 debe conservar la separación entre reconocer texto y autorizar acciones.
