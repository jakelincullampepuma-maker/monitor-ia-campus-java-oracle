# I2 — Adaptación a Tribuo 4.3.2

Alineación con el plan de equipo, sección 7.2. Se mantienen los algoritmos Java anteriores como referencia y se añaden entrenadores reales de Tribuo. Solo cambia `ml/pom.xml` y se agregan tres archivos dentro de `ml/`. No modificar POM raíz ni otros módulos. Coordinar con I1 la aprobación de nuevas dependencias antes de publicar el PR.

## Dependencias

Se usa `${tribuo.version}` del POM raíz (4.3.2): `tribuo-clustering-kmeans`, `tribuo-regression-sgd`, `tribuo-classification-tree`. No se agrega otra versión de Java, motor externo, ni Python.

## Primera verificación

Con Java 21, desde raíz: ` .\mvnw.cmd -B -pl ml -am test ` (sin espacios dentro del comando). La primera verificación obtuvo 42/42 pruebas del reactor (4/4 nuevas) el 25/11/2026. La primera ejecución descarga dependencias. Las nuevas pruebas entrenan modelos sobre las 360 filas TRAIN de la generación determinista, imprimen métricas sobre las 120 de VALIDATION y rechazan entrenamiento con VALIDATION. No se usan datos personales ni Oracle. TEST permanece fuera de esta comprobación. K=2 y profundidad=1 son parámetros iniciales provenientes del experimento Java anterior, no una selección ya validada para Tribuo. La evaluación VALIDATION/TEST se añadió en M7 y los gráficos en el laboratorio. No se hizo búsqueda exhaustiva de hiperparámetros Tribuo.

Los resultados previos de M4 (38/38) se verificaron en el equipo del integrante. Este parche usa firmas de API documentadas para 4.3.2; se compiló y ejecutó posteriormente con las dependencias reales en la PC del integrante; véase [evidencia Maven](evidence/pruebas-maven.txt) y [M7](README-I2-M7.md).

Fuentes: https://tribuo.org/learn/4.3/docs/packageoverview.html ; https://tribuo.org/learn/4.3/tutorials/clustering-tribuo-v4.html ; https://tribuo.org/learn/4.3/tutorials/regression-tribuo-v4.html ; https://tribuo.org/learn/4.3/javadoc/org/tribuo/classification/dtree/CARTClassificationTrainer.html .
