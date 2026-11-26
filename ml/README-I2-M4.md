# M4 — Regresión y árbol de decisión

## Alcance

Paquete incremental de I2. Requiere M1–M3. Copiar `ml/` sobre el módulo existente, conservando los archivos anteriores. El único archivo que se reemplaza es `ml/README.md` (actualización acumulativa). No cambia ningún POM, contrato, rama, configuración Oracle ni módulo ajeno. Java 21 puro: mínimos cuadrados y CART implementados directamente para explicar los algoritmos; Tribuo sigue declarado en el proyecto, pero esta implementación no usa sus entrenadores. Si la rúbrica exige específicamente Tribuo, se debe coordinar esa adaptación antes de declarar el requisito de biblioteca cumplido.

## Reproducir desde la raíz (PowerShell)

```powershell
.\mvnw.cmd -B -pl ml -am test
java '-Djava.awt.headless=true' -cp ml\target\classes pe.monitorcampus.ml.experiment.SupervisedDemo
```

Lee el CSV M1 sin modificarlo. Genera archivos en `ml/target/i2/m4/` (no versionar `target`). Se incluyen diez pruebas JUnit nuevas: se esperan 38 pruebas en el reactor. Código de producción compilado y ejecutado con OpenJDK 21; dos ejecuciones produjeron resultados idénticos. Maven/JUnit validado en la PC del integrante el 25/11/2026: 10/10 nuevas, 38/38 en el reactor de esa etapa.

## Método

- Entradas: asistencia y tardanzas en proporciones [0,1], promedio histórico [0,20]. Objetivo de regresión: promedio futuro sintético. Para clasificación, etiqueta positiva si promedio futuro >= 11 (umbral ilustrativo, no norma institucional validada). Nunca se usa el objetivo como característica.
- Regresión lineal múltiple: estandarización ajustada solo con TRAIN, mínimos cuadrados mediante QR de Householder, predicción acotada a [0,20]. Se publican los coeficientes en unidades originales. Baselines: media del objetivo TRAIN y persistencia (nota histórica).
- Árbol binario CART: reducción de impureza Gini ponderada, hojas mínimas de 8 registros, profundidad candidata 1–5. Elegir por F1 de VALIDATION, desempate por menor profundidad. Baselines: clase mayoritaria TRAIN y clase según nota histórica. Frecuencia positiva de hoja no equivale a una probabilidad calibrada.
- División temporal original 360/120/120. Tres folds expansivos únicamente dentro de TRAIN, con fecha de resultado de entrenamiento estrictamente anterior al corte de evaluación: 65/51, 116/52 y 168/12. El último fold es pequeño; se informa por separado. VALIDATION se usa para selección; TEST exclusivamente para evaluación final congelada. No elegir modelos por TEST.
- MAE = promedio de errores absolutos; RMSE = raíz del promedio de errores cuadrados; R² = 1 − SSE/SST, indefinido si SST=0. Accuracy, precision, recall y F1 de la clase positiva; denominadores nulos se representan con 0 en las métricas de clasificación. Matriz de confusión explícita.

## Resultados reproducibles — TEST (120 registros)

| Regresión | MAE | RMSE | R² |
|---|---:|---:|---:|
| Media TRAIN | 3.202800 | 3.795584 | -0.000418 |
| Persistencia | 1.570618 | 1.974658 | 0.729225 |
| Lineal múltiple | 1.468874 | 1.824214 | 0.768913 |

Ecuación sin acotar: 2.274402 + 4.697774 × asistencia − 3.550343 × tardanzas + 0.653462 × nota histórica. Son asociaciones del generador sintético, no evidencia causal.

| Clasificación | Accuracy | Precision | Recall | F1 |
|---|---:|---:|---:|---:|
| Mayoría TRAIN | 0.691667 | 0.691667 | 1.000000 | 0.817734 |
| Persistencia | 0.858333 | 0.912500 | 0.879518 | 0.895706 |
| Árbol | 0.841667 | 0.833333 | 0.963855 | 0.893855 |

Profundidad 1 seleccionada (F1 validación 0.864198); empate con profundidad 2. Árbol: nota histórica <= 9.696850 conduce a hoja de frecuencia positiva 0.1573; otra rama 0.8967. TEST: TP=80, TN=21, FP=16, FN=3. La persistencia supera al árbol en accuracy y F1 de TEST; el árbol tiene mayor recall positivo, pero más falsos positivos. No afirmar superioridad global ni escoger otro modelo por los resultados de TEST. Ningún modelo se activa para decisiones sobre personas.

## Evidencias

`regresion.csv`, `clasificacion.csv`, `cv_temporal.csv`, `candidatos_arbol.csv`, `coeficientes.csv`, `arbol.txt`, `predicciones_test.csv`, `resumen.txt`, `evaluacion_test.png` (diagonal ideal y matriz de confusión, generado por Java2D).

## Limitaciones

Datos inventados a partir de una fórmula que incluye las características: los resultados no demuestran generalización académica real. Validación temporal corta; sin intervalos de incertidumbre, análisis de equidad ni calibración. No introducir datos personales. Integración real y criterios académicos requieren aprobación de I1 y docente.
