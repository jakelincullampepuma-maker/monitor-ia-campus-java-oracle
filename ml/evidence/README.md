# Evidencias I2 — cierre local

Todos los datos de experimentación son sintéticos. Estos archivos son una selección de resultados reproducibles, no binarios del proyecto ni información de Oracle.

| Directorio | Procedencia |
|---|---|
| `m1-m2/` | Ejecución Java 21 de DatasetDemo durante la auditoría; CSV regenerado idéntico al canónico del paquete original. |
| `m3/`, `m4/`, `m5/`, `m6/` | Exportaciones de las ejecuciones Java 21 realizadas al preparar cada paquete, conservadas sin editar. Los resultados principales fueron corroborados en las pruebas Maven aportadas por I2. |
| `m7/metricas-tribuo.csv` | Transcripción estructurada del registro Maven Windows de la última ejecución, no nueva ejecución. |
| `lab/resumen-windows.png` | Captura de la apertura del laboratorio en la PC de I2. |
| `lab/*-windows.png` (otras seis capturas) | Regresión, MAE, K-Means, recomendaciones, simulador y Top 3, aportadas por I2. Clasificación y exportación reportadas en la lista manual, sin captura individual. |
| `pruebas-maven.txt` | Extracto saneado del registro final `clean test` del 25/11/2026 23:28:05 (UTC−05), sin rutas personales; 69 pruebas aprobadas en reactor acotado. |

Para reproducir, seguir [README principal](../README.md). Los resultados de nuevas ejecuciones se guardan en `target/`, que no debe subirse. La evaluación con alumnos reales, la validación Oracle/HTTP, la aprobación de dependencias y los contratos de integración siguen fuera de esta evidencia. La exportación XChart se comprobó mediante JUnit, y puede reproducirse con `-ExportOnly` según el manual.
