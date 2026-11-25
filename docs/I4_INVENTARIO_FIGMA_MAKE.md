# Inventario previo a la migración I4

Referencia local: `Diseñar Plataforma Educativa IA (1).zip`, analizada el 23/11/2026.
El ZIP y su extracción quedan fuera de Git. No se ejecutaron sus scripts Figma.

## Base conservada

`origin/i4/web-vaadin` actualizado: `477137b`. Contiene `WebApplication`,
`PreparationView`, configuración local y el módulo web con Vaadin 25.3.5/Java 21.
No contiene una aplicación académica Vaadin adicional. Se conserva la pantalla de
preparación, desplazándola a `/preparacion`; no se copian cambios pendientes de I1.

## Análisis del ZIP

49 entradas, incluidas carpetas. React 19, TypeScript, Vite 8 y Tailwind 4.
`App.tsx` contiene acceso, shell, dashboards, detalle de curso, calendario, notas,
asistencia, notificaciones, perfil y chat. `AcademicModules.tsx` separa Kanban,
personas, recursos, auditoría, catálogo y ayuda; `Intelligence.tsx` contiene
indicadores y EmoScan. No hay React Router: la navegación cambia estado en memoria.
`contracts.ts` declara propuestas UI que NO equivalen a contratos backend aprobados.
`academic.tsx` usa fixtures y un adaptador API que siempre informa pendiente.
No hay llamadas a Oracle ni API académica real. Los cambios se pierden al recargar.

| Área del original | Interacción local existente | Simulado / pendiente real |
| --- | --- | --- |
| Login / recuperación / portal admin | Formularios, errores, mostrar contraseña, selección de rol | Contraseña demo fija, recuperación ficticia; ninguna identidad verificada |
| Dashboard alumno / docente / admin | Métricas, tarjetas y accesos contextuales | Todas las cifras son fixtures |
| Cursos y detalle | Búsqueda, periodo, estado, pestañas, contenidos | Docente, periodo, descripción, créditos y progreso son solo UI demo |
| Kanban / actividades | Filtros, cambio personal de estado, borradores y publicación local | Sin entregas ni escrituras backend |
| Calendario / sesiones | Mes, semana, agenda, detalle y alta local | Horarios y sesiones sintéticos |
| Notas | Expediente personal, libro docente, confirmaciones | Sin publicación real ni API aprobada |
| Asistencia | Filtros, detalle y registro local | Facial/horario/validación backend pendientes |
| Usuarios / evaluaciones / anuncios | Tablas, filtros, formularios y CRUD local | Sin endpoints de escritura acordados |
| Notificaciones / auditoría | Marcar leídas, filtros, CSV y eventos locales | No son notificaciones servidor ni auditoría inmutable |
| Perfil / configuración | Formularios, validación de contraseña, preferencias | Sin actualización de identidad real |
| Chat / recomendaciones | Conversación preprogramada y fixtures | Sin LLM ni recomendador conectado |
| Indicadores | Seis módulos, gráficas y fórmulas ilustrativas | No son modelos entrenados I2/I3 |
| EmoScan / facial | Consentimiento y cámara opcional del navegador | No analiza imágenes, no autentica ni diagnostica |
| Ayuda | FAQ y soporte local | Sin canal de soporte conectado |

## Identidad visual y recursos

Grafito `#20242c`, marfil `#f7f6f2`, violeta `#6556a8`, verde `#3e9c91`,
ámbar `#d99a4a`; DM Sans y Manrope. Sidebar de 244px, tarjetas y tablas, login
fotográfico con gradientes. Cortes responsive 1180/850/560px y reducción de movimiento.
Los SVG están definidos como paths en `Icon.tsx`; se conservan sin redibujar.
Solo hay un bitmap local: favicon. Cinco fotos Unsplash y fuentes Google son remotas.
Su descarga/disponibilidad se registra aparte; no se reemplazan silenciosamente.

## Alcance de la migración

Se migra a componentes Java Flow; el prototipo React no se incrusta en un iframe.
Las vistas demo nunca representan una sesión autenticada, no reciben contraseñas
reales y no crean JWT. La vista previa exige habilitación local explícita y todas
sus rutas usan `/preview/`. La futura API solo podrá alimentar campos acordados.
Los controles sin contrato se presentan como pendientes, sin fingir persistencia.
