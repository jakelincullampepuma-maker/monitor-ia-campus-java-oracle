# Monitor IA Campus 3.0 — I2 | Machine Learning

**Responsable:** Jhoshef Morillo · **Rama:** `i2/machine-learning-java`

**Estado:** implementación experimental local, pruebas aprobadas el 25/11/2026 (hora Perú). Integración compartida pendiente de revisión.

**Tecnologías:** Java 21 · Maven Wrapper · Tribuo 4.3.2 · JUnit Jupiter · XChart 3.8.8 · Swing (laboratorio local).

## 1. Objetivo y alcance

Entregar los experimentos académicos reproducibles y el recomendador previstos en la sección 7.2 (p. 9) del Plan Operativo Java + Oracle del equipo (17/11/2026, anexo 23/11/2026). Solo se editan `ml/` y datos propios en `datasets/synthetic/`. No se modifica el POM raíz, backend, application, contratos, base de datos, Vaadin ni Android. Los modelos se mantienen experimentales; no hay endpoints nuevos, JDBC propio ni activación en producción.

## 2. Cumplimiento del plan

| Actividad | Implementación | Evidencia / guía | Estado |
|---|---|---|---|
| M1 Dataset | `AcademicDataset`, `DatasetDemo`: CSV, semilla fija, diccionario y cortes temporales | [Datos](../datasets/synthetic/i2-academic-v1.csv), [diccionario](../datasets/synthetic/I2-DICCIONARIO.md) | Validado |
| M2 Estadística | `DescriptiveStatistics`: media, mediana, cuartiles, varianza muestral, CV, histogramas y Tukey; rechaza nulos/NaN, sin eliminación automática | [M1–M2](README-I2-M1-M2.md), [resultados](evidence/m1-m2/) | Validado |
| M3 Clustering | `KMeans`, `ClusteringDemo`, `TribuoModels`: K=2–6, escalado TRAIN, silhouette, centroides, estabilidad | [M3](README-I2-M3.md), [resultados](evidence/m3/) | Validado |
| M4 Supervisado | `SupervisedModels`, `SupervisedDemo`, `TribuoModels`: regresión, CART, baselines, CV temporal de referencia | [M4](README-I2-M4.md), [resultados](evidence/m4/), [Tribuo](README-I2-TRIBUO.md) | Validado |
| M5 Anomalías | `AnomalyDetector`, `AnomalyDemo`: Tukey y distancia a centroides, P95 TRAIN, falsos positivos | [M5](README-I2-M5.md), [resultados](evidence/m5/) | Validado |
| M6 Recomendación | `ContentRecommender`, `RecommendationDemo`: R0/R1, Top-N, coseno, matrícula, motivos y cold-start | [M6](README-I2-M6.md), [resultados](evidence/m6/) | Validado |
| M7 Integración | `AcademicMlService`, `TribuoAcademicMlService`: train/evaluate/predict/recommend y resultados serializables | [M7](README-I2-M7.md), [resultados Tribuo](evidence/m7/), [pruebas](evidence/pruebas-maven.txt) | Validado localmente; contrato con application/API por acordar |
| Extra: laboratorio | `LabReport`, `LabWindow`, `run-i2-lab.ps1`: gráficos, simulador y recomendaciones | [Manual](README-I2-LAB.md), [captura](evidence/lab/resumen-windows.png) | 3 pruebas aprobadas; recorrido manual reportado por I2; capturas de seis vistas adicionales |

## 3. Datos y metodología

- 600 filas totalmente ficticias; semilla `20261125`. TRAIN 360 (marzo), VALIDATION 120 (junio), TEST 120 (agosto); los resultados futuros ocurren 14 días después del corte. IDs no repetidos. No hay datos personales.
- Entradas: `asistencia_ratio`, `tardanzas_ratio` (0–1, tardanzas no superiores a asistencia), `promedio_notas` (0–20). Objetivo futuro simulado `promedio_futuro`, nunca usado como predictor. ID y fechas tampoco son predictores.
- Ajustar transformaciones y entrenadores únicamente en TRAIN. Elegir parámetros de referencia con VALIDATION y congelarlos antes de TEST; CV temporal de tres folds en M4 de referencia. En Tribuo se reutilizan K=2/profundidad=1 y parámetros SGD fijos; no se efectuó una nueva búsqueda exhaustiva de hiperparámetros. No ajustar con TEST.
- M2 compara con ejemplos manuales en JUnit (1,2,3,4,5: media/mediana=3, varianza muestral=2.5). Las filas inválidas se rechazan explícitamente, no se imputan ni se borran silenciosamente.
- M5 inyecta 24 anomalías por partición evaluada. M6 usa una fixture diferente de 90 perfiles, 60 recursos, tres cursos y relevancia simulada separada del perfil.

## 4. Resultados reproducibles

### Modelos de referencia (TEST, 120 filas)

| Regresión | MAE | RMSE | R² |
|---|---:|---:|---:|
| Media TRAIN | 3.202800 | 3.795584 | -0.000418 |
| Persistencia | 1.570618 | 1.974658 | 0.729225 |
| Lineal múltiple | 1.468874 | 1.824214 | 0.768913 |

| Clasificación | Accuracy | F1 (clase GE_11) |
|---|---:|---:|
| Mayoría TRAIN | 69.17% | 81.77% |
| Persistencia | 85.83% | 89.57% |
| CART | 84.17% | 89.39% |

K-Means referencia: K=2, silhouette VALIDATION 0.465211, TEST 0.448738; ARI promedio de estabilidad VALIDATION 1.0. Grupos TEST: 63 y 57. K-Means no asigna categorías de riesgo, clínicas ni disciplinarias.

### Tribuo 4.3.2 (modelo experimental de integración)

| Métrica | VALIDATION | TEST |
|---|---:|---:|
| MAE | 1.404304 | 1.481595 |
| RMSE | 1.798072 | 1.839320 |
| R² | 0.790076 | 0.765070 |
| Accuracy CART | 81.67% | 84.17% |
| F1 CART | 86.42% | 89.39% |
| Silhouette | 0.465211 | 0.444346 |

Regresión Tribuo mejora el MAE de persistencia (1.570618 en TEST), pero CART no mejora la accuracy de persistencia (85.83%). La clase positiva GE_11 significa nota futura simulada >=11, no riesgo. Matriz TEST CART: TP 80, TN 21, FP 16, FN 3. Se informa el resultado aunque una referencia simple sea mejor.

### Anomalías y recomendaciones

| Anomalías TEST | TP | FP | FN | Recall | FPR |
|---|---:|---:|---:|---:|---:|
| Tukey | 16 | 1 | 8 | 66.67% | 1.04% |
| Centroides P95 | 24 | 6 | 0 | 100% | 6.25% |

| Recomendaciones K=3 | Precision@3 | Recall@3 |
|---|---:|---:|
| R0 reglas (90 perfiles) | 11.48% | 11.48% |
| R1 coseno (90 perfiles) | 50.00% | 50.00% |
| R1 con señales (81) | 55.14% | 55.14% |
| R0/R1 sin señales (9) | 3.70% | 3.70% |

El diseño sintético favorece deliberadamente la similitud por contenido. No extrapolar el rendimiento a alumnos reales. Las alertas requieren revisión docente; nunca sanción automática.

## 5. Ejecutar y reproducir

Desde la raíz del repositorio, con JDK 21 en `JAVA_HOME` y `PATH`. El primer uso de Maven puede descargar dependencias. En Windows PowerShell:

```powershell
java -version
git status -sb
.\mvnw.cmd -B -pl ml -am test
```

Experimentos de referencia (el primer comando regenera el CSV canónico; debe conservar el mismo contenido):

```powershell
java -cp ml\target\classes pe.monitorcampus.ml.experiment.DatasetDemo
java '-Djava.awt.headless=true' -cp ml\target\classes pe.monitorcampus.ml.experiment.ClusteringDemo
java '-Djava.awt.headless=true' -cp ml\target\classes pe.monitorcampus.ml.experiment.SupervisedDemo
java -cp ml\target\classes pe.monitorcampus.ml.experiment.AnomalyDemo
java -cp ml\target\classes pe.monitorcampus.ml.experiment.RecommendationDemo
```

Laboratorio (ver [manual](README-I2-LAB.md)):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\ml\run-i2-lab.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\ml\run-i2-lab.ps1 -ExportOnly
```

Los experimentos generan resultados en `ml/target/i2/`. No subir `target/`, binarios, cachés o credenciales. Las evidencias seleccionadas y revisadas se conservan en `ml/evidence/` con procedencia explícita. La interfaz local no requiere Oracle, backend ni servicios de red al ejecutar Java.

## 6. Pruebas

Ejecución final limpia (`clean test`) registrada el 25/11/2026 a las 23:28:05 (UTC−05), `BUILD SUCCESS`, 16.706 s. Reactor acotado a ML y dependencias: **69 pruebas**, 61 del módulo ML (58 nuevas + 3 originales), 2 contracts y 6 domain; 0 fallos, errores u omisiones. No equivale a ejecutar el reactor completo del equipo. [Extracto saneado de consola](evidence/pruebas-maven.txt). La prueba LabReport exporta y lee cinco imágenes PNG. La apertura y las vistas de regresión, MAE, K-Means, recomendaciones, simulador y Top 3 se corroboraron mediante capturas de Windows. I2 reportó haber completado la lista manual de nueve comprobaciones, incluida clasificación y exportación; estas dos últimas no tienen captura individual. No se verificó la integración Oracle/HTTP.

## 7. Integración y límites

I1 consume el puerto local de [M7](README-I2-M7.md) y proporciona datos autorizados tras acordar contratos públicos, IDs, serialización, ciclo de vida y seguridad. Se conserva `TribuoCandidate` original y no se habilita ningún modelo. La aplicación de ML usa datos sintéticos; la adopción de datos reales exige validación independiente y consentimiento/permiso aplicable. Las dependencias de Tribuo y XChart están en `ml/pom.xml` y requieren revisión del equipo antes del merge. R2/R3 (colaborativo/híbrido) y predicción de tardanzas del anexo de mapas son ampliaciones condicionadas u opcionales, no implementadas. No se afirma que el laboratorio local sustituya al registro compartido de experimentos en Oracle. No se afirma aprobación de PR, CI ni integración de las otras ramas.

## 8. Entrega y revisión

Publicar exclusivamente `i2/machine-learning-java`; revisar diff, secretos y pruebas antes del commit. No hacer merge a main sin aprobación. El plan de equipo pide PR revisado; esta entrega de rama es un paso previo a la integración. Consultar [evidencias](evidence/README.md) y guías individuales para explicar parámetros, resultados y límites.
