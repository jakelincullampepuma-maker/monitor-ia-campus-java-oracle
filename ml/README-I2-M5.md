# M5 — Detección de anomalías (I2)

## Objetivo y alcance

Detectar combinaciones inusuales de asistencia, tardanzas y notas para una posible revisión docente. No se diagnostica, sanciona ni asigna una nota a una persona. No hay Oracle, datos personales ni alertas enviadas. Este experimento utiliza únicamente el CSV sintético de M1. No cambia el CSV original.

## Método reproducible

- Ajuste exclusivo en las 360 filas TRAIN: bandas de Tukey (Q1 − 1.5 IQR, Q3 + 1.5 IQR) por variable como baseline.
- Candidato multivariado: estandarización TRAIN y distancia euclidiana al centroide más cercano de K-Means (K=2, semilla 17, referencia Java de M3). Umbral fijo: percentil 95 de las distancias TRAIN por rango más próximo. Es una elección experimental previa a la evaluación, no una garantía de 5% de falsos positivos en datos nuevos. No requiere dependencias adicionales; se conservan los entrenadores Tribuo del módulo.
- VALIDATION y TEST: 120 filas por partición. Cada quinta fila se reemplaza en memoria con una combinación discordante pero dentro de rangos permitidos; tres patrones rotativos. 24 casos inyectados y 96 no inyectados por conjunto. Los patrones son iguales por diseño en ambos conjuntos, lo que limita la generalización. Las etiquetas indican únicamente inyección; las filas no inyectadas no son casos normales certificados.
- No se usa `promedio_futuro` como predictor, ni se reajusta el umbral usando TEST. Las entradas faltantes, no finitas o fuera de rango son rechazadas con explicación para revisar el origen.

## Ejecución

Desde la raíz, con Java 21 y el dataset existente:

```powershell
.\mvnw.cmd -B -pl ml -am test
java -cp ml\target\classes pe.monitorcampus.ml.experiment.AnomalyDemo
```

Salidas en `ml/target/i2/m5/`: `bandas_train.csv`, `metricas_anomalias.csv`, `revision_sintetica.csv`, `resumen.txt`. El CLI acepta rutas de entrada y salida opcionales. No versionar `target`.

## Resultados de ejecución con JDK 21 (datos sintéticos)

Umbral P95: 1.79767774.

| Partición | Modelo | TP | TN | FP | FN | Precisión | Recall | FPR | F1 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| VALIDATION | Tukey | 16 | 96 | 0 | 8 | 1.0000 | 0.6667 | 0.0000 | 0.8000 |
| VALIDATION | Centroide | 24 | 93 | 3 | 0 | 0.8889 | 1.0000 | 0.0313 | 0.9412 |
| TEST | Tukey | 16 | 95 | 1 | 8 | 0.9412 | 0.6667 | 0.0104 | 0.7805 |
| TEST | Centroide | 24 | 90 | 6 | 0 | 0.8000 | 1.0000 | 0.0625 | 0.8889 |

El candidato detecta más inyecciones, con más falsos positivos. La tasa FP de TEST (6/96) es 6.25%. No implica sensibilidad perfecta en datos reales. El archivo de revisión identifica el motivo de cada regla y la distancia, y marca `REVISION_HUMANA` cuando al menos uno de los dos métodos señala el caso. La tabla evalúa cada método por separado, no la unión. Un futuro docente autorizado deberá verificar el dato original, contexto y posibles errores de captura antes de decidir cualquier acción. No exponer casos a terceros sin autorización. M7 deberá coordinar contrato, permisos, almacenamiento y auditoría con I1.

## Pruebas

Ocho pruebas nuevas: aislamiento TRAIN, reproducibilidad, calibración, entradas inválidas, inyección controlada, patrón discordante, métricas y exportación. El código principal se compiló y ejecutó con Java 21 en el entorno de preparación; JUnit/Maven validado en la PC del integrante el 25/11/2026: 8/8 nuevas, 50/50 en el reactor de esa etapa.
