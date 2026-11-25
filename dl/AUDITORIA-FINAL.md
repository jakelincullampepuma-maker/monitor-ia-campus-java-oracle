# Auditoría técnica D8 · Deep Learning I3

**Entorno de referencia:** Windows x64, Oracle JDK 21.0.10, Maven Wrapper 3.9.16. La carpeta de evidencias es `outputs/fase08-laboratorio`, fuera del repositorio. El respaldo local de D7 es `fecbf816be45131dac4e7ad07fc2aecbd34e0977`.

## Revisión D1–D7 y cambios D8

| Área | Hallazgo y acción |
|---|---|
| Arquitectura | Se mantiene `dl → application → domain → contracts`. El paquete `desktop` separa configuración, catálogo, presentación, ejecución y ciclo de la ventana. Los tipos de resultados existentes siguen siendo locales y tipados. El modo histórico tiene una rama de ejecución independiente. |
| Entradas y memoria | Los rasteres de visión limitan dimensiones y área antes de copiar. Los tensores de entrada de YuNet y YOLOX tienen dimensiones fijas. Figuras valida tamaños antes de calcular rasgos. La lectura de evidencias consulta ruta real e inventario antes de reservar un buffer acotado. Antes de decodificar PNG se comprueban ancho, alto y área. |
| Duplicación y coste | La GUI reutiliza los generadores, la inferencia y el emparejamiento IoU de D5. La fachada conserva vistas de entrada de catálogo generadas al primer uso. La demo facial usa la imagen procedural en memoria y evita releer su PNG recién exportado. |
| Inmutabilidad y selección | Se conservan copias defensivas de rasteres y resultados. El catálogo admite IDs conocidos y las rutas de configuración pertenecen al operador local. Los bytes de WAV y evidencias se comprueban con SHA-256 antes de usar las mismas copias. |
| Excepciones | Está separado el estado de sesión, el fallo de inferencia y el archivo histórico inválido. Al pasar de modo o muestra se borra el resultado anterior. Un componente indisponible conserva su propio estado. |
| Cierre y concurrencia | El EDT mantiene la navegación. SwingWorker procesa cargas, inferencias, archivo y sonido. Se deshabilitan operaciones duplicadas y se retrasa el cierre hasta liberar el trabajador. Cada sesión conserva el cerrojo de D7. El controlador visual verifica cierre durante una inferencia. |
| Seguridad y privacidad | El catálogo visual no acepta archivos multimedia arbitrarios. Vosk verifica inventario y hashes del modelo. Mantener ese directorio inmutable durante la carga porque la biblioteca reabre sus archivos. La GUI no introduce acceso a dispositivos de captura, red académica o datos de personas. |
| Reproducibilidad | Se versionan fuentes, inventario de hashes y documentación. Los pesos, la configuración personal y las evidencias binarias quedan fuera de Git. Se entrega un ZIP reproducible con las muestras registradas y un ejemplo de propiedades relativo. |
| Pruebas | Se conserva la cobertura de contratos, preprocesamiento, inferencia nativa y liberación. D8 agrega tests sin entorno gráfico y una comprobación explícita con una ventana real. |

La ejecución ordinaria excluye los motores nativos. Los cambios D8 reutilizan las dependencias declaradas y no alteran los POM. DJL 0.40.0 usa Apache-2.0, ONNX Runtime CPU 1.21.1 usa MIT, Vosk 0.3.45 y el modelo español pequeño usan Apache-2.0, y JNA 5.18.1 declara Apache-2.0 o LGPL-2.1-or-later. YuNet está bajo MIT y YOLOX-S bajo Apache-2.0. Figuras y EmoScan usan corpus procedurales. Mantener avisos si se redistribuyen componentes. Véanse [los modelos y sus comprobaciones](GUI-LABORATORIO.md).

## Avisos revisados

- **JDK.** El entorno reproducido es 21.0.10. Oracle publicó actualizaciones de seguridad posteriores y el aviso de noviembre incluye CVE-2026-114938 para revisiones soportadas del compilador. La tabla del aviso no certifica 21.0.10. Para entrega oficial, acordar y repetir la batería en una revisión Java 21 con los parches de seguridad vigentes. [Aviso de Oracle](https://www.oracle.com/security-alerts/cspunov2026.html) · [Notas de JDK 21](https://www.oracle.com/java/technologies/javase/21all-relnotes.html).
- **ONNX Runtime.** Microsoft documenta correcciones posteriores para validación y aritmética de kernels, y para otras rutas que dependen del proveedor de ejecución. Mantener el uso local de los tres grafos fijados por bytes. Validar con I1 una versión compatible actualizada y su inventario nativo antes de admitir cualquier despliegue. Un aviso del proyecto ONNX no determina por sí solo el alcance en este JAR CPU. [Publicaciones de Microsoft](https://github.com/microsoft/onnxruntime/releases).
- **Dependencias Java transitivas.** Gson 2.13.2 está fuera del intervalo de GHSA-4jrv-ppp4-jm57. Commons IO 2.16.1 está fuera del intervalo de CVE-2024-47554. Commons Compress 1.27.1 es posterior a las correcciones de CVE-2024-25710 y CVE-2024-26308. Se compararon las versiones del árbol Maven con los avisos; la revisión no sustituye un SBOM nativo y un escaneo institucional antes de distribuir. [Cambio de Gson](https://github.com/google/gson/pull/1991) · [Apache Commons IO](https://commons.apache.org/proper/commons-io/security.html) · [Apache Commons Compress](https://commons.apache.org/proper/commons-compress/security.html).
- **Vosk y JNA.** Se comprobó el arranque y el reconocimiento CPU en Windows con la versión única de JNA resuelta por el reactor. Conservar la comprobación por plataforma de DLL, licencias y huellas en el procedimiento de entrega. [Historial del proveedor JNA](https://github.com/java-native-access/jna/blob/master/CHANGES.md).

## Validación final

Los resultados de Surefire se exportan por módulo en `pruebas-por-modulo.csv`. La ejecución ordinaria D8 usa modo headless. La demostración anterior de cada fase se ejecuta contra copias o directorios nuevos. La comprobación de Swing realiza acciones sobre la ventana visible y registra sus tablas. Los tiempos de estabilidad corresponden al método del motor. Los intervalos incluyen valores de primeras llamadas de las reaperturas. Las métricas JVM separan heap usado y memoria virtual comprometida. Windows aporta el *working set* como aproximación a la memoria residente del proceso y los bytes privados comprometidos en un muestreo separado. No se fuerza GC.

| Selección | contracts | domain | application | dl | Total |
|---|---:|---:|---:|---:|---:|
| Ordinarias | 2 | 6 | 0 | 78 | 86 |
| ONNX | 2 | 6 | 0 | 92 | 100 |
| Voz aislada | 0 | 0 | 0 | 5 | 5 |
| ONNX + voz | 2 | 6 | 0 | 97 | 105 |
| Demostraciones de fases anteriores | 0 | 0 | 0 | 6 | 6 |

Hubo cero fallos, errores y omisiones en las selecciones. Frente al respaldo D7 de 78 ordinarias, 92 con ONNX y 96 combinadas, D8 incorpora ocho casos ordinarios y una integración de voz multimuesta. Los totales de sucesivas selecciones se solapan. El controlador de Swing y la evaluación de estabilidad se ejecutan por separado y no se agregan a los conteos de JUnit.

La ventana visible en Windows abrió y ejecutó los cinco experimentos. Se verificaron también el falso negativo parcial, un error de EmoScan, la abstención esperada, la reproducción local del WAV, la consulta histórica de una oclusión y una ubicación de modelo ausente. Al solicitar el cierre con YOLOX-S en ejecución, la ventana esperó y liberó todas las sesiones. A 1024 × 768, la comprobación mantuvo la navegación y el contenido sin barra horizontal. Las imágenes de la carpeta de evidencias son capturas del contenido visible de esa ventana.

| Inferencia desde Swing | Resultado | Latencia |
|---|---|---:|
| YuNet, retrato ilustrado | Una caja, confianza 0,910 | 81,295 ms |
| EmoScan, sonrisa dibujada | Sonrisa | 0,506 ms |
| YOLOX-S, botella | Un VP, cero FP y FN, confianza 0,883 | 376,989 ms |
| Vosk, TTS de cursos | `mostrar mis cursos`, intención de consultar cursos | 93,101 ms |
| Figuras, círculo | Círculo, puntuación 0,995349 | 1,638 ms |

Se probó el lanzador en modo combinado con la configuración local. También se probó `History` desde otra carpeta con propiedades relativas y el ZIP descomprimido. El classpath histórico excluyó ONNX Runtime y Vosk. Ambos modos abrieron y cerraron la ventana. El ZIP se comprobó con los 250 SHA-256 de su inventario.

## Estabilidad y memoria observadas

Las 1.080 inferencias completaron tres aperturas y cierres por motor. Se verificó igualdad de la salida tipada para cada muestra fija, recuperación inicial después de configuración inválida y respuesta controlada después de descargar cada sesión. Se redujo YOLOX-S a 120 inferencias por su coste en CPU. El resto ejecutó 240 por componente.

| Componente | Inferencias | Mediana | p95 |
|---|---:|---:|---:|
| YuNet | 240 | 24,2428 ms | 30,0448 ms |
| EmoScan | 240 | 0,0593 ms | 0,0784 ms |
| YOLOX-S | 120 | 363,0653 ms | 383,7337 ms |
| Vosk | 240 | 70,2250 ms | 80,8632 ms |
| Figuras | 240 | 0,0479 ms | 0,2521 ms |

Máximos observados en el proceso combinado. Heap usado 271,9 MiB, memoria virtual comprometida 1.219,4 MiB y *working set* de Windows 543,2 MiB. El último muestreo residente fue 541,5 MiB. Hubo 143 muestras del proceso a aproximadamente 500 ms. El heap al cerrar cada ciclo de YOLOX-S se mantuvo entre 167,8 y 167,9 MiB. En voz, el heap sin forzar GC aumentó de 203,9 a 263,9 MiB entre cierres, mientras la memoria virtual tras cierre quedó entre 1.114,0 y 1.117,6 MiB. Las muestras describen una sesión mixta que conserva la JVM y los motores. También queda pendiente evaluar retención nativa y cargas más largas en otro equipo.

En un diagnóstico aislado de Vosk, con 80 inferencias por ciclo y una solicitud de GC tras cada cierre, el heap posterior quedó en 2,00–2,01 MiB durante tres ciclos. El resultado apoya que el aumento del heap de la ejecución principal correspondía a asignaciones recuperables en este ensayo. El diagnóstico no mide fugas nativas ni garantiza la estabilidad de un despliegue prolongado.

Las series y el procedimiento están en `estabilidad.csv`, `memoria-jvm.csv`, `memoria-windows.csv`, `memoria-voz-diagnostico.csv` y [la guía de ejecución](GUI-LABORATORIO.md).

## Estado de entrega

`i3/deep-learning-vision-java` quedó seis commits por delante de su referencia remota. `fecbf81` es el único commit de esta fase. Los 10 archivos modificados y 24 nuevos de D8 quedan en el árbol de trabajo dentro de `dl/`, con índice vacío. Se verificaron espacios, contenido de texto, ausencia de credenciales comunes y los 263 hashes de evidencias anteriores. El inventario `archivos-d8.csv` enumera todos los cambios. `capturas.csv` enumera las once capturas con sus dimensiones y hashes. La propuesta de I1 y el resumen para Jakelin se entregan como archivos para revisión.

## Matriz de cumplimiento

| Fase | Implementación y validación |
|---|---|
| D1 | Contratos locales de visión y dobles JUnit. Identificación facial y prueba de vida permanecen como contratos experimentales sin implementación operativa. |
| D2 | Suma ONNX contrastada en CPU con entradas conocidas. |
| D3 | YuNet evalúa dibujos de rostros. Tres coincidencias y un falso negativo parcial. |
| D4 | EmoScan clasifica características de ilustraciones sintéticas. La red obtuvo 69/81 y la regla geométrica 60/81. |
| D5 | YOLOX-S evalúa objetos procedurales. Siete VP, cero FP y tres FN. Carece de aplicación de vigilancia. |
| D6 | Voz interpreta comandos y no ejecuta operaciones académicas. Figuras se entrenó en Java e infiere mediante DJL/ONNX. El entrenamiento directo con DJL no está implementado. |
| D7 | Fachada local y propuesta de contrato. La integración efectiva con Spring Boot y application requiere aprobación y coordinación con I1. |
| D8 | Laboratorio visual con modos separados, reproducibilidad, auditoría y pruebas de estabilidad. |

Para D9, queda pendiente acordar con I1 las versiones y licencias de distribución, repetir en un segundo equipo y validar el paquete de entrega. Una eventual integración con Spring Boot requiere autorización, controles negativos y pruebas propias del backend. El puerto y los DTO son [propuestas para I1](INTEGRACION-I1.md).

## Apéndice de la Fase 08.1

Se retomó el árbol de trabajo a partir del respaldo de 34 archivos y el registro de 298 evidencias. Cinco archivos del paquete `desktop` contenían el refinamiento parcial. La compilación inicial detectó dos constantes pendientes de métricas y una llamada al estado *rollover* en el botón en lugar de su modelo Swing. Se completaron las constantes y los gráficos, y se corrigió la llamada.

Inicio conserva como históricas las cifras de D8. Las tarjetas de cada experimento reutilizan los valores disponibles de su resultado y el modo identifica la procedencia. Las imágenes preceden a la tabla de detalle y mantienen su relación de aspecto. Los decimales se presentan con coma en pantalla, mientras se conservan los CSV antiguos. Al navegar, la barra inferior y la posición de desplazamiento se reinician. Un cambio de modo o muestra limpia los datos anteriores. Un modelo indisponible muestra cómo comprobar su ruta, reintentar o elegir manualmente la consulta histórica.

| Selección 08.1 | contracts | domain | application | dl | Total |
|---|---:|---:|---:|---:|---:|
| Ordinarias | 2 | 6 | 0 | 80 | 88 |
| ONNX | 2 | 6 | 0 | 94 | 102 |
| ONNX + voz | 2 | 6 | 0 | 99 | 107 |
| Presentación, ejecutada por separado | 0 | 0 | 0 | 10 | 10 |

La última fila repite casos incluidos en las otras selecciones. Se agregaron dos pruebas sobre indicadores y formato de presentación. Los ocho casos de F00 se verificaron en una copia aislada y se usan solo en el gráfico histórico. El ensayo previo de 1 080 inferencias se conserva como evidencia de D8.

Las nuevas capturas y los resultados de Surefire se guardan en `outputs/fase08.1-refinamiento`. Las pruebas visuales abren una ventana de Windows, ejercitan los cinco componentes y comprueban navegación, consulta histórica, modelo ausente y cierre durante una inferencia. Las dos imágenes de la prueba histórica de YOLOX-S se vieron completas a 1024 × 768, 1366 × 768 y 1440 × 900 de tamaño de ventana, con desplazamiento horizontal ausente. La consulta con configuración portátil relativa verificó una muestra por componente en un classpath sin ONNX Runtime ni Vosk. El índice `capturas.csv` registra los hashes y `tamanos-ventana.csv` conserva la comprobación de las dimensiones. Las 298 evidencias previas coincidieron con sus hashes.

La validación de esta revisión usa Oracle JDK 21.0.10. La comprobación en un segundo equipo y la repetición de la batería con JDK 21.0.13.1 quedan pendientes. La guía del laboratorio registra la descarga oficial, las condiciones de licencia y el procedimiento con configuración temporal. [Guía del laboratorio](GUI-LABORATORIO.md)
