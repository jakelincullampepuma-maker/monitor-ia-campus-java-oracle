# M3 — Segmentación K-Means

## Instalación incremental

Requiere el paquete M1–M2 ya incorporado. Descomprimir fuera del repositorio y copiar únicamente la carpeta `ml` sobre la carpeta del mismo nombre en la raíz. No borrar ni sustituir archivos originales. Los cinco archivos de este ZIP son nuevos respecto al estado M1–M2 verificado. Si se solicita reemplazar un archivo, revisar antes. No modifica POM, Oracle, `main` ni contratos compartidos.

## Método

1. Leer los 600 registros sintéticos del CSV M1 y validar fechas y particiones (360/120/120).
2. Estandarizar las tres características con media y desviación poblacional ajustadas exclusivamente sobre entrenamiento: z = (x − media)/desviación. Si la columna es constante, usar escala 1. Aplicar la misma transformación a validación y test. No usar `promedio_futuro` en clustering.
3. Entrenar K-Means con distancia euclídea, inicialización K-Means++, actualización iterativa de centroides, recuperación de grupos vacíos y máximo de 300 iteraciones. Comparar K=2,3,4,5,6. Cinco semillas por K: 17,29,43,59,71. Para cada K elegir la menor inercia de entrenamiento.
4. Seleccionar K por mayor silhouette de validación; desempatar por mayor estabilidad ARI media entre inicializaciones y después menor K. ARI compara asignaciones sobre la misma partición de validación y no depende del número arbitrario de cada grupo. No se emplea test para elegir K ni reinicios.
5. Evaluar modelo congelado en test; exportar asignaciones, centroides, tamaños, escalado y gráfico PNG creado con Java2D. No hay dependencias nuevas. El gráfico muestra una proyección de asistencia y notas, aunque el agrupamiento incluye tardanzas.

## Ejecución desde la raíz

```powershell
.\mvnw.cmd -B -pl ml -am test
java '-Djava.awt.headless=true' -cp ml\target\classes pe.monitorcampus.ml.experiment.ClusteringDemo
```

Nueve pruebas JUnit nuevas, total esperado de 28 en el reactor (19 previas + 9 nuevas). Compilación con OpenJDK 21 y ejecución completa verificadas fuera del repositorio mediante javac/java; comprobaciones independientes de inercia, agrupación, escalado, silhouette manual, ARI, entradas inválidas y repetibilidad aprobadas. Dos ejecuciones consecutivas generaron archivos idénticos en el entorno de comprobación. Maven/JUnit se verificó después en la PC del integrante: 9/9 nuevas, 28/28 en el reactor de esa etapa, el 25/11/2026.

## Resultados reproducibles con el CSV M1

| K | Inercia TRAIN | Silhouette VALIDATION | ARI medio VALIDATION |
|---:|---:|---:|---:|
| 2 | 484.4210 | 0.465211 | 1.000000 |
| 3 | 348.7656 | 0.344374 | 1.000000 |
| 4 | 304.9198 | 0.277542 | 0.596839 |
| 5 | 269.1287 | 0.269295 | 0.611580 |
| 6 | 237.1078 | 0.245308 | 0.566940 |

K elegido: 2. Silhouette de test: 0.448738. Sugiere separación moderada, no grupos perfectamente separados. Inercia disminuye naturalmente con K; no se utiliza sola para decidir. Estabilidad 1 para K=2 solo corresponde a las cinco semillas y este dataset, no garantiza estabilidad con otros datos.

| Grupo | Asistencia centroide | Tardanzas centroide | Nota histórica centroide | TRAIN | VALIDATION | TEST |
|---|---:|---:|---:|---:|---:|---:|
| 0 | 59.18% | 23.26% | 9.80 | 182 | 58 | 63 |
| 1 | 83.80% | 8.65% | 15.42 | 178 | 62 | 57 |

Los centroides se estiman con TRAIN y se expresan en unidades originales. Los IDs de grupo son arbitrarios; no son categorías clínicas, de inteligencia ni disciplina. No son etiquetas supervisadas: no corresponde medir accuracy de clasificación.

## Evidencias generadas en `ml/target/i2/m3/`

- `candidatos.csv`: comparación de K, semilla elegida, métricas e iteraciones.
- `escalado.csv`: parámetros calculados solo en TRAIN.
- `clusters.csv`: 600 asignaciones sintéticas.
- `tamanos.csv`, `centroides.csv`: tamaños y centros por grupo.
- `resumen.txt`: resultados principales.
- `clusters_test.png`: gráfico de dispersión de test con centroides TRAIN.

## Limitaciones

Datos simulados por una fórmula, no población real; silhouette no mide causalidad ni eficacia académica. La distancia euclídea presupone grupos aproximadamente compactos, sensibles a atípicos. No se autoriza el uso de datos reales ni decisiones automatizadas. ARI entre semillas no equivale a estabilidad entre cohortes. La integración M7 se documentará separadamente, sin JDBC directo.
