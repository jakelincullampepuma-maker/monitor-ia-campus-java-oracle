# Contratos compartidos
`openapi.json` es la referencia inicial y `schemas/` contiene JSON Schema 2020-12.
Solo GET `/api/v1/status` es operativo; el resto tiene `PROPOSED_NOT_IMPLEMENTED`.
No presentar esas rutas como migradas desde FastAPI. El backend deniega su acceso
mientras no exista autenticación Java revisada. Los DTO adicionales se incorporan
junto con su implementación y pruebas; `contracts/` solo contiene los iniciales.
Los nombres y los conceptos de cursos/notas/chat conservan compatibilidad de diseño,
pero los nuevos tokens, errores y respuestas completos todavía requieren paridad.
Cambiar contratos requiere revisión de I1, I4 e I5; ML/DL usan snapshots versionados.
No publicar ejemplos con passwords, JWT o datos individuales reales.
