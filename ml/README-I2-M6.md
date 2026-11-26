# M6 — Recomendaciones personalizadas (I2)

Implementación Java 21 independiente, conforme al plan de equipo §7.2 M6 y §10 R0/R1. No requiere nuevas dependencias, Oracle, conexión externa ni datos personales.

## Diseño

- `ContentRecommender`: catálogo, perfil, ranking Top-N, similitud coseno y evaluación.
- `RecommendationDemo`: 60 recursos de tres cursos ficticios y 90 perfiles sintéticos, semilla 20261125. 81 perfiles con preferencias/historial y 9 nuevos sin señales.
- R0: filtra por matrícula y materiales aún no consultados; ordena por prioridad predefinida del catálogo. No depende del resultado futuro.
- R1: representa preferencias (peso 2) e historial previo de materiales vistos (peso 1 por etiqueta) en un vector de temas; calcula coseno con etiquetas binarias del recurso. Desempate por prioridad y luego ID. Sin señales, retorna R0. No se presentan coincidencias de valor cero como personalización.
- La matrícula y el historial deben ser previamente autorizados por el backend; el filtro local es una defensa adicional, no autenticación.
- El registro `Recommendation` usa los nombres del contrato `api/schemas/Recommendation.schema.json`, incluyendo `origen` REGLA o EXPERIMENTAL. IDs de la demo son IDs sintéticos de recurso, no IDs persistidos de recomendaciones; su asignación definitiva y la serialización HTTP requieren coordinación M7/I1. `recurso_uri` es null (materiales ficticios). No se cambia el contrato compartido.

## Evaluación offline

Preferencias y materiales vistos representan información anterior al corte; las etiquetas de relevancia representan futuras interacciones simuladas, se mantienen separadas del perfil y solo se emplean para evaluar. Cada perfil tiene tres relevantes no vistos, dos del tema latente y uno de otro tema. Es un escenario construido deliberadamente favorable a las recomendaciones por contenido, no una validación de impacto real ni un registro temporal real. La prioridad del catálogo y los perfiles se generan con semilla fija; no se optimizan hiperparámetros con los resultados. Se evalúa el mismo conjunto para ambos métodos, K=3 fijo.

Precision@K = aciertos/K. Recall@K = aciertos/total de relevantes. Se promedian por perfil; aquí coinciden porque cada perfil tiene exactamente tres relevantes. Las listas cortas conservan K como denominador. No se evalúan casos sin relevantes.

| Método | Perfiles | Precision@3 | Recall@3 |
|---|---:|---:|---:|
| R0 todos | 90 | 0.114815 | 0.114815 |
| R1 todos | 90 | 0.500000 | 0.500000 |
| R0 con señales | 81 | 0.123457 | 0.123457 |
| R1 con señales | 81 | 0.551440 | 0.551440 |
| R0/R1 sin señales | 9 | 0.037037 | 0.037037 |

Resultados de ejecución Java 21 del paquete M6. La similitud mejora en este escenario; el caso sin señales evidencia una limitación. No extrapolar cifras a alumnos reales. Las ocho pruebas JUnit nuevas se aprobaron con Maven en la PC del integrante el 25/11/2026 (58/58 en el reactor de esa etapa).

## Ejecución

Desde la raíz del repositorio, con Java 21:

```powershell
.\mvnw.cmd -B -pl ml -am test
java -cp ml\target\classes pe.monitorcampus.ml.experiment.RecommendationDemo
```

Resultados CSV en `ml/target/i2/recommendations/`: `recommendation_metrics.csv` y `recommendation_rankings.csv`. No versionar `target/`. Pruebas de similitud, matrícula, historial, cold-start, métricas, entradas y reproducibilidad.

## Límites y evolución

No se necesitan modelos colaborativos R2 ni híbridos R3 para el MVP. Solo considerarlos si el equipo aprueba datos suficientes y consentimiento. Evaluar diversidad, exposición, relevancia real, sesgos y mecanismos de rechazo; no usar recomendaciones para sanciones o decisiones automáticas. La integración M7 y las pruebas de Oracle quedan sujetas a los contratos y permisos del equipo.
