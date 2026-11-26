# Laboratorio I2 — XChart y Java Swing

Demostración independiente del módulo `ml/`. XChart 3.8.8 (`org.knowm.xchart:xchart`, Apache 2.0), versión fijada solo en `ml/pom.xml`; coordinar su aprobación con I1 antes del PR. Swing forma parte del JDK. No se añade un servidor web ni se modifica el POM raíz, Android, Oracle o Vaadin.

## Verificación y ejecución (Windows)

Desde la raíz del repositorio, con JDK 21 en JAVA_HOME y PATH:

```powershell
.\mvnw.cmd -B -pl ml -am test
powershell -NoProfile -ExecutionPolicy Bypass -File .\ml\run-i2-lab.ps1 -ExportOnly
powershell -NoProfile -ExecutionPolicy Bypass -File .\ml\run-i2-lab.ps1
```

El script local instala los artefactos del reactor ML en el repositorio Maven local (sin publicar a GitHub), construye el classpath y ejecuta el programa. La política Bypass solo afecta al nuevo proceso. Revise el script antes de ejecutarlo. La primera compilación requiere acceso a Maven Central. No introduce credenciales. Los gráficos se exportan a `ml/target/i2/lab`.

## Funcionalidades

- Resumen de las métricas TEST de Tribuo; entrenamiento explícito en 360 registros sintéticos y evaluación en 120 de validación y 120 de prueba, con parámetros fijados en M7.
- Regresión: dispersión nota real simulada/predicha, diagonal ideal y comparación MAE frente a media y persistencia.
- Clasificación: comparación de accuracy CART y persistencia; matriz de confusión en el resumen. No confundir GE_11 con riesgo.
- K-Means: dispersión por grupos en dos dimensiones (asistencia, promedio); la tercera variable usada para entrenar es tardanzas. Los grupos no tienen etiquetas de riesgo ni orden.
- Recomendaciones: comparación R0/R1, Precision@3 y Recall@3 sobre 90 perfiles ficticios; consulta interactiva de Top 3 para cualquier perfil de la fixture, con explicación y filtro de cursos.
- Simulador: entradas históricas ficticias y predicción/cluster/señal orientativa de revisión. No hay escritura académica ni decisiones automatizadas.
- Exportar cinco PNG y métricas CSV, recalculados a partir de modelos y datos generados en Java (sin cifras pregrabadas). El dataset canónico se conserva en `datasets/synthetic` y el laboratorio usa el mismo generador/semilla.

## Validación y límites

Las tres pruebas JUnit de `LabReportTest` (tamaños de partición/métricas, recomendador y exportación de cinco PNG legibles) pasaron en Windows el 25/11/2026. Reactor: 69/69 (61 ML + 8 de dependencias). La apertura del laboratorio está confirmada por [captura](evidence/lab/resumen-windows.png). El 25/11/2026 I2 reportó completar las nueve comprobaciones manuales. Las capturas de [regresión](evidence/lab/regresion-windows.png), [MAE](evidence/lab/mae-windows.png), [K-Means](evidence/lab/kmeans-windows.png), [recomendaciones](evidence/lab/recomendaciones-windows.png), [simulador](evidence/lab/simulador-windows.png) y [Top 3](evidence/lab/top3-windows.png) documentan las vistas adicionales; clasificación y exportación no tienen captura individual. La prueba limpia posterior confirmó 69/69. No se probaron Oracle, integración HTTP ni UI web/móvil. No publicar archivos generados de `target`.

Referencias: https://github.com/knowm/XChart ; https://central.sonatype.com/artifact/org.knowm.xchart/xchart/3.8.8 ; https://tribuo.org/learn/4.3/docs/ .
