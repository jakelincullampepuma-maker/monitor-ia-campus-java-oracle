# Guion de exposición de I3

## Recorrido de seis a ocho minutos

1. **Inicio**. Presentar Monitor IA Campus 3.0, el rol de Fabián, las 105 pruebas históricas de D8 y las 1 080 inferencias del ensayo de estabilidad. Mostrar que las sesiones empiezan pendientes de carga.
2. **YuNet**. Cargar y ejecutar el retrato ilustrado. Señalar caja, confianza y latencia. Alternar con el control vacío y el rostro parcial omitido.
3. **EmoScan**. Preparar el modelo explícitamente. Comparar sonrisa, error sutil y abstención. Mostrar matriz y regla geométrica.
4. **YOLOX-S**. Ejecutar la botella y luego una oclusión. Explicar el criterio IoU ≥ 0,50 y que las detecciones se limitan a escenas sintéticas.
5. **Vosk**. Reproducir un WAV registrado si la salida está disponible, reconocer `mostrar mis cursos` y después usar silencio. La intención es un resultado descriptivo.
6. **Figuras**. Ejecutar el círculo y el cuadrado que falla en el comparador. Mostrar curvas históricas y matriz. Explicar qué parte se hizo en Java y qué parte en DJL/ONNX.
7. **Evidencia histórica**. Cambiar de modo y abrir la oclusión de D5. Mostrar fecha/fase por etiqueta y el código de resultado. Presentar una ruta inexistente mediante una copia independiente de la configuración para demostrar aislamiento.
8. **Métricas e integración**. Comparar cada modelo con su propio conjunto y comparador. Cerrar con el puerto propuesto y los pasos pendientes de aprobación de I1.

## Preguntas técnicas

| Pregunta | Respuesta |
|---|---|
| ¿Las pruebas se vuelven a ejecutar al abrir? | La cifra del panel es el respaldo histórico de D7. La ejecución en vivo se activa con una acción explícita por muestra. |
| ¿Qué ocurre si falta un modelo? | El componente muestra un estado controlado. Los restantes pueden ejecutarse de forma independiente. El modo histórico verifica el archivo antes de presentarlo. |
| ¿Qué significan confianza y exactitud? | Confianza es la puntuación del resultado individual del experimento. Exactitud es una razón calculada sobre un conjunto etiquetado. No extrapolarlas a personas ni comparar tareas diferentes. |
| ¿Por qué no se usa DJL para entrenar figuras? | El experimento implementa el entrenamiento en Java y exporta el grafo verificable a ONNX. El motor de esta fase se usa para inferencia en CPU. |
| ¿Se puede activar en Spring Boot? | Requiere aprobación del puerto en application, del adaptador en dl, del perfil de composición del backend y de la autorización de I1. |
| ¿Cómo se evita cargar fotos o grabaciones? | Las imágenes se generan localmente con código y las evidencias y WAV se verifican por SHA-256 contra el catálogo. La ventana carece de una operación de carga libre. |
| ¿Se midieron fugas? | La evaluación registra heap, virtual comprometida y muestreo de memoria residente a lo largo de varias aperturas y cierres. La duración del ensayo solo permite describir lo observado en esa ejecución. |

Antes de una entrega D9, repetir las pruebas en un segundo equipo, acordar versiones y licencias con I1, revisar los límites de recursos y preparar una copia con los artefactos sintéticos autorizados. Estos pasos quedan pendientes de aprobación.
