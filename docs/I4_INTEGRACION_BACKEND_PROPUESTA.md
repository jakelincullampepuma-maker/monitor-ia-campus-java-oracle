# Preparación de integración I1–I4

Esta migración se basa en el estado remoto I4, que todavía contiene el contrato base.
Se leyeron las propuestas locales I1 sin copiarlas ni sincronizar su divergencia Git.
Los puertos del paquete `web.api` son tipos locales de preparación, no nuevos DTO
compartidos ni un acuerdo aprobado. No se efectúan peticiones HTTP académicas.

| Propuesta I1 revisada | Puerto preparado / límite |
| --- | --- |
| POST `/api/v1/auth/login` | `AcademicAuthentication.login(LoginRequest)`; usa el DTO existente de solicitud. La respuesta propuesta contiene access_token, token_type, expires_in y rol; el token se redacta en toString. Sin cliente conectado. |
| GET `/api/v1/me/cursos` | `AcademicBackend.myCourses(PageRequest)`; solo id, codigo, nombre y activo. limit 1–100, afterId no negativo, activo opcional. Sin userId ni rol aportado por cliente. |
| GET `/api/v1/me/cursos/{courseId}/notas` | `AcademicRecordsBackend.ownGrades`; id, evaluacionId, nota nullable. Sin promedio, título de evaluación ni publicación inventados. |
| GET `/api/v1/me/cursos/{courseId}/asistencias` | `ownAttendance`; id, sesionId, estado. Se conservan PRESENTE, TARDANZA, AUSENTE y TARDE como valores distintos. |
| GET `/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas` y `/asistencias` | Lecturas de destino docente; el servidor debe verificar asignación del actor y matrícula del destino. El ID destino nunca prueba autorización. |

Fuentes locales revisadas: `api/proposals/auth-v1.openapi.json`,
`my-courses-v1.openapi.json` y `academic-records-v1.openapi.json` de I1.
Son propuestas pendientes y no existen en esta base remota I4. No se agregan rutas
de escritura, recuperación, perfil, biometría, materiales ni IA para suplirlas.
No se cambia `/api/v1/status` ni el contrato de Android.

## Lo que debe acordarse antes de implementar el cliente real

- Versiones y aprobación de los contratos; discrepancias con el contrato base y
  los DTO UI de Figma (títulos, docentes, periodo, horario, créditos y progreso).
- Base URL HTTPS del backend, certificados, timeouts y política de reintentos.
  No reintentar un login automáticamente ni ampliar timeouts silenciosamente.
- Custodia del token exclusivamente en el servidor Vaadin; no localStorage, URL,
  logs ni estado de rol del navegador. Expiración y 401 cierran contexto verificado.
- Sesión web, cookies Secure/HttpOnly/SameSite, CSRF y Spring Security para vistas
  reales; nunca convertir `PreviewRole` en un `Authentication`.
- Login real de I1 con CAMPUS_AUTH, BCrypt, JWT y limitador persistente aprobado.
  Esta rama no implementa ni certifica esos componentes.
- 400: validación; 401: sesión vencida/no autenticada; 403: acceso denegado;
  429: límite de intentos; 503: indisponible. Mostrar mensajes seguros, no SQL,
  JWT ni cuerpos de error internos. Usar el formato `{detail}` acordado.
- Paginación por ID estable. No inventar total ni convertir errores/vacíos en demo.
- Aprobar visibilidad de notas y significado de estados de asistencia antes de usar
  esos endpoints, que todavía no están publicados por I1.

La vista admin es únicamente presentación del prototipo. La propuesta académica
de login actual no concede un rol administrativo de producción.
