# M7 — Contrato Java de integración (propuesta I2)

Solo módulo `ml/`, rama `i2/machine-learning-java`. No se modifica `main`, `application`, API, Oracle ni interfaces de otros integrantes. No hay conexión real ni registro automático de beans/modelos. Los resultados son experimentales y no autorizan calificaciones, sanciones ni acceso a datos.

## API local

`AcademicMlService` define `train`, `recommend` y, en `Trained`, `evaluate`, `predict`.
`TribuoAcademicMlService` es la implementación explícita. Entrenamiento sobre filas TRAIN sintéticas; K=2, árbol profundidad 1 (selección previa de referencia), SGD con semilla fija. Cada scaler se ajusta en TRAIN. Los parámetros se congelan antes de TEST; no se hizo nueva búsqueda de hiperparámetros de Tribuo. M5 reutiliza el candidato por centroides en Java de referencia.

```java
AcademicMlService ml = new TribuoAcademicMlService();
var rows = AcademicDataset.generate(AcademicDataset.SEED);
var trained = ml.train(rows.stream().filter(r -> r.split() == AcademicDataset.Split.TRAIN).toList());
var prediction = trained.predict(new AcademicMlService.Features(0.9, 0.05, 15));
var metrics = trained.evaluate(rows.stream().filter(r -> r.split() == AcademicDataset.Split.TEST).toList());
```

`predict` recibe únicamente tres variables históricas, sin etiqueta futura ni ID. Devuelve nota estimada, clase GE_11/LT_11 (umbral de demostración 11), cluster arbitrario, señal de revisión y versión experimental. `evaluate` requiere una partición posterior al último resultado TRAIN, sin IDs duplicados ni repetidos de TRAIN. Calcula MAE/RMSE/R2, matriz de confusión, accuracy/precision/recall/F1, silhouette, comparación con media y persistencia. R2 o silhouette indefinidos se devuelven como null. Precision/recall con denominador cero se definen como 0. No llamar `evaluate(TEST)` para ajustar parámetros.

`recommend(catalog, profile, topN, mode)` consume catálogo, matrículas e historial ya autorizados. Devuelve records serializables con nombres del schema `api/schemas/Recommendation.schema.json`. Los IDs son los de materiales de la demo; I1 debe acordar si la API requiere ID persistido de recomendación distinto del material. `recurso_uri` es null en la demo. R0/R1 preservan filtros de matrícula y exclusión de materiales vistos. Los records pueden mapearse con el serializador JSON del backend; no se requiere Java serialization en HTTP.

## Coordinación pendiente con I1/I4/I5

1. I1 autentica, autoriza actor y curso, recupera datos desde Oracle y construye variables con la misma semántica (ratios 0–1, tardanzas <= asistencia, notas 0–20). Nunca confiar en IDs o matrícula aportados por el cliente. El entrenamiento actual acepta exclusivamente filas sintéticas; una fuente autorizada real exige contrato y adaptación revisados.
2. I1 invoca el módulo como dependencia Java, fuera del arranque y de peticiones de usuario para entrenamiento. Acordar almacenamiento/versionado, ciclo de vida del modelo y límites de carga; evaluar concurrencia antes del despliegue. No exponer endpoints automáticamente.
3. Rose/Jesús consumen únicamente API autorizada. No acceder a Oracle desde clientes ni presentar predicción como nota real. M7 es una propuesta de puerto local, no un endpoint publicado.

## Pruebas y evidencia

Desde raíz: ` .\mvnw.cmd -B -pl ml -am test `.
`AcademicMlServiceTest` contiene ocho pruebas: predicción sin etiquetas, datos inválidos, métricas de VALIDATION/TEST, rechazos de fuga, recomendaciones filtradas y serialización. Validación reportada en PC del integrante el 25/11/2026: 8 pruebas de AcademicMlServiceTest aprobadas; 58 pruebas ML y 8 de sus dependencias, total 66/66, cero fallos, errores u omisiones. TEST Tribuo: MAE 1.481595; RMSE 1.839320; R² 0.765070; accuracy 0.841667; F1 0.893855; silhouette 0.444346. Las métricas de Tribuo se imprimen en el test de evaluación; las de las implementaciones de referencia se conservan por separado. No se ejecutaron pruebas Oracle ni de integración web/móvil.
