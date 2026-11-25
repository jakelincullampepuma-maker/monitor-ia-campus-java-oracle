# Entrega mediante Pull Request en borrador

Origen: `integracion/i4-figma-vaadin`
Destino: `i4/web-vaadin`
Base revisada: `477137b`

Título: `feat(web): migrar navegación y vistas académicas de Figma Make a Vaadin`

## Descripción propuesta

El módulo web solo mostraba la pantalla de preparación. Añade una aplicación Java
Flow navegable basada en el ZIP de Rose: portada visual, layout responsive,
dashboards, cursos/detalle, notas, asistencia y módulos de demostración separados
en componentes reutilizables. Conserva colores, fotos, iconos y fuentes locales.
La vista anterior permanece en `/preparacion`.

El preview requiere activación local explícita. No autentica usuarios, no solicita
credenciales reales y no conecta Oracle. Los puertos de API solo preparan la
integración con propuestas I1; los contratos compartidos y el backend no cambian.
La matriz de migración identifica las interacciones y pantallas todavía pendientes.

Validación: Java 21, construcción Maven de producción, pruebas unitarias de alcance,
aislamiento y seguridad; revisión en navegador de escritorio y móvil. Ver
`I4_VALIDACION_VAADIN.md` para resultados efectivos y límites.

## Revisión solicitada a Rose

- Fidelidad visual y prioridad de los módulos pendientes.
- Separación entre demo y futura sesión autenticada.
- Compatibilidad de los cuatro campos reales de curso con las tarjetas de Figma.
- Organización de vistas, componentes y recursos antes de incorporar el cambio.

La publicación autorizada se limita a un commit en la rama de integración,
su push a esa misma rama y un PR en borrador. No se hace push directo a I4,
merge, rebase ni cambios en I1 o main. Rose revisará y decidirá la incorporación.
