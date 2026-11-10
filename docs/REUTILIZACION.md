# Portado de las 12 partes — no migración ejecutada

| Parte anterior | Reutilizable por diseño | Trabajo Java / Oracle y aceptación |
|---|---|---|
| Estadística | fórmulas y casos de prueba | consultas Oracle autorizadas, paridad numérica y vacíos |
| Regresión | features/criterios de baseline | Tribuo, partición temporal, comparar métricas sin fuga |
| K-Means | segmentación y métricas | candidatos Java, silhouette/estabilidad sin convertir grupos en etiquetas ciertas |
| Rostro/asistencia y EmoScan | consentimiento y separación de identidad/expresión | contratos separados, prueba de vida por sesión, consentimiento/revocación; hardware pendiente |
| Indicadores | agregaciones y criterios visuales | endpoints por curso y dashboards Vaadin |
| Red neuronal | protocolo de evaluación | DJL/motor Java nativo elegido, memoria y baseline; sin pesos activos |
| Chatbot | permisos, contexto e historial | herramientas Java autorizadas, referencias y pruebas de datos ajenos |
| Anomalías | revisión humana y casos negativos | modelo Java a seleccionar, datos sin etiquetas forzadas |
| Recomendaciones | materiales, fragmentos y procedencia | índice/embeddings Java por validar, explicación de recursos y control por matrícula |
| YOLO | formato de cajas y flujo experimental de examen | ONNX/DJL Java sujeto a licencias, dispositivos y validación; nunca sanción automática |
| Voz | UX micrófono dentro del chatbot | motor con API Java por evaluar; sin biometría de voz, no servicio Python oculto |
| Laboratorio IA | modelos versionados y evidencias | orquestación Java offline, snapshots, comparación y auditoría |

Orden: F0 preparar esta base; F1 auth/permisos Oracle aislado; F2 cursos,
matrículas, evaluaciones/notas y preferencias; F3 materiales/chat/recomendación;
F4 ML/DL comparados contra baselines; F5 web/Android integrados; F6 dispositivos
y revisión institucional. Calendario y QR se portan después de sesiones,
presencia supervisada y contratos revisados, nunca como activación automática.

Reusar documentación, contratos semánticos y pruebas requiere comprobar
licencia/créditos. El código Python, Kotlin, React y las migraciones PostgreSQL
no se ejecutan ni copian como si fueran Java/Oracle. Oracle no acepta JSONB,
políticas Supabase ni Alembic. Diseñar mapeo ID/tipos/zonas horarias/NULL de
cadenas vacías, constraints y CLOB antes de exportar/importar cualquier dato.

Si se autoriza portar datos más adelante: respaldo consistente, exportación
solo lectura revisada y sanitizada, manifiesto de IDs/FK/conteos, carga a esquema
nuevo, pruebas de integridad y recuperación. No conectar esta base a las 59
cuentas previas. No copiar contraseñas/hash por defecto; evaluar compatibilidad
BCrypt y posible restablecimiento con autorización específica. Ninguna métrica
o prueba del stack anterior acredita automáticamente esta implementación.
