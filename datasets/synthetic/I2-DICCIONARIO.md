# Dataset académico sintético I2 — v1

**No contiene estudiantes reales.** Generado por `AcademicDataset.java` con Java 21 y semilla `20261125`. Los resultados obtenidos con estos datos no demuestran capacidad predictiva sobre estudiantes reales.

| Campo | Tipo / dominio | Significado |
|---|---|---|
| estudiante_id | texto SYN-0001 … SYN-0600 | Identificador artificial único; no es variable predictora |
| fecha_corte | fecha ISO | Último día de información disponible al predecir |
| fecha_resultado | fecha ISO | Fecha del resultado futuro, 14 días después del corte |
| particion | TRAIN / VALIDATION / TEST | División temporal fijada antes de entrenar |
| asistencia_ratio | decimal 0–1 | Clases asistidas / clases programadas hasta el corte (incluye tardanzas) |
| tardanzas_ratio | decimal 0–1 | Llegadas tarde / clases programadas hasta el corte; no supera asistencia_ratio |
| promedio_notas | decimal 0–20 | Promedio histórico de notas hasta el corte |
| promedio_futuro | decimal 0–20 | Objetivo simulado para regresión; nunca debe utilizarse como entrada |

El generador simula tres señales correlacionadas mediante un factor aleatorio de participación y ruido gaussiano. La nota futura es una función simulada de las tres señales más ruido y truncamiento a la escala 0–20. Los datos no representan mediciones ni distribución de SENATI. Las proporciones simulan razones continuas, no conteos de sesiones reales.

## Particiones

- TRAIN: 360 filas (60 %), cortes de marzo de 2026.
- VALIDATION: 120 filas (20 %), cortes de junio de 2026.
- TEST: 120 filas (20 %), cortes de agosto de 2026.

Los resultados de cada partición ocurren antes del primer corte de la siguiente. Los identificadores no se repiten. Ajustar escaladores y modelos solo con TRAIN; elegir hiperparámetros con VALIDATION; reservar TEST para evaluación final. No usar fecha de resultado, identificador o promedio futuro como predictor.

## Calidad de datos

En esta primera versión no se fabrican nulos. Las filas incompletas, valores no finitos, duplicados y rangos imposibles se rechazan explícitamente al leer. Se señalan valores atípicos usando las cercas de Tukey (1,5 × IQR); no se eliminan automáticamente. Si más adelante se decide imputar datos reales, los parámetros de imputación deben obtenerse exclusivamente de TRAIN.
