# Monitor IA Campus 3.0 — I2 / M1–M2

Entrega incremental de Machine Learning para `i2/machine-learning-java`. Java 21, sin cambios en POM, dependencias, Oracle, otros módulos, API o rama principal. Conserva las clases originales `TemporalEvaluation` y `TribuoCandidate` y sus pruebas.

## Instalación segura

Descomprimir el ZIP fuera del repositorio. Copiar las dos carpetas `ml` y `datasets` a la raíz del repositorio existente. Windows combinará carpetas, no las eliminará. Todos los archivos de este paquete son nuevos respecto a la rama I2 revisada (commit 477137b7). Si Windows pide reemplazar un archivo existente, cancelar y revisar antes de continuar.

Desde la raíz del repositorio, en PowerShell (si ya se configuró Java 21 en esta terminal, repetir la configuración no es necesario):

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
git status -sb
java -version
.\mvnw.cmd -B -pl ml -am test
```

Ocho pruebas JUnit nuevas; junto con las once originales deberían ejecutarse 19 pruebas si la base no cambió. El resultado de Maven debe verificarse localmente. Para el cierre, seguir la revisión y publicación indicada en el README principal.

## Ejecutar la demostración (después de compilar)

```powershell
java -cp ml\target\classes pe.monitorcampus.ml.experiment.DatasetDemo
```

La demostración genera nuevamente el CSV fijo en `datasets/synthetic/i2-academic-v1.csv` y dos reportes en `ml/target/i2/`: `estadistica_train.csv` y `histogramas_train.csv`. Usar las rutas predeterminadas solo en la raíz del repositorio. Se pueden proporcionar rutas alternativas como dos argumentos. La carpeta `target` contiene resultados de ejecución, no fuentes.

## Qué se implementó

- M1: 600 filas sintéticas, semilla fija, escritura y lectura CSV UTF-8, validación de campos y particiones temporales independientes, diccionario de datos.
- M2: media, mediana, mínimo, máximo, cuartiles (interpolación lineal), varianza muestral (n−1), desviación estándar, coeficiente de variación porcentual (indefinido si media cero), atípicos de Tukey e histogramas de diez intervalos. Estadísticas calculadas exclusivamente sobre TRAIN. Sin eliminación automática de observaciones.
- Pruebas JUnit para reproducción, particiones, duplicados, ida y vuelta CSV, cálculo manual, datos inválidos, bordes de histogramas y atípicos.

## Alcance y límites

Este paquete no contiene K-Means, regresión, árboles, detección de anomalías multivariada, recomendaciones, interfaz gráfica ni integración Oracle. No usa Tribuo para estas tareas descriptivas; conserva su dependencia existente para las etapas de modelos. No habilita predicciones en producción. No se cambia ningún contrato compartido. La compilación y ejecución de las tres clases nuevas se verificaron con OpenJDK 21; las ocho pruebas Maven/JUnit se aprobaron en la PC del integrante el 25/11/2026 (19/19 en el reactor de esa etapa).

## Resultado esperado (datos de entrenamiento)

360 observaciones. Media asistencia: 0,713519; media tardanzas: 0,160358; promedio histórico: 12,574656. Particiones: 360/120/120. Las cifras son sintéticas, no indicadores reales.
