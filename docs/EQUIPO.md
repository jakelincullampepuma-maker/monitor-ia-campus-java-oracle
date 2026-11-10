# Coordinación de los cinco integrantes

Las cinco ramas de trabajo parten del mismo commit inicial de `main`.
`main` es la base revisada; la protección remota está pendiente de configuración
explícita. Cada integrante trabaja en su rama y propone cambios mediante PR.

| Integrante | Rama | Directorios propios | Puede comenzar | Gate para integrar |
|---|---|---|---|---|
| I1 Jakelin | i1/backend-oracle-integracion | backend, domain, application, oracle-adapter, database | esquema, auth, seguridad, contratos | permisos negativos, Oracle aislado, respaldo y compatibilidad |
| I2 Jhoshef | i2/machine-learning-java | ml, datasets/synthetic propios | baselines, features y evaluación temporal offline | procedencia, separación temporal, métricas vs baseline, sin activación |
| I3 Fabián | i3/deep-learning-vision-java | dl, artifacts experimentales | interfaces e investigación de motores CPU/GPU | licencias, consumo memoria, nativos, prueba de dispositivos y consentimiento |
| I4 Rose | i4/web-vaadin | web | navegación/vistas con datos sintéticos rotulados | compilación frontend, autorización real I1, sin acceso JDBC desde UI |
| I5 Jesús | i5/android-java | android | pantallas Java/Views y cliente por contrato | assemble/test/lint, emulador, scopes y errores reales |

Compartidos: POM raíz y versiones a cargo de I1 con revisión del módulo
afectado. API/DTO requieren acuerdo I1-I4-I5. Los fixtures de UI deben estar
claramente separados del transporte real. I2/I3 no esperan una base Oracle
productiva: trabajan con datos sintéticos propios y snapshots versionados.
Migraciones, roles Oracle y permisos permanecen reservados a I1 y revisión
explícita; ningún integrante necesita credenciales de Jakelin.

Dependencias: todos pueden crear esqueletos ya. Login real bloquea integración
autorizada, no el diseño de pantallas. El contrato del calendario/QR anterior
es referencia a portar; no se habilita en esta base. Tras auth, I1 entrega
cursos/notas y luego materiales/chat a los clientes. PR pequeños por tarea;
no editar simultáneamente DTO/POM/esquema sin coordinar.

Solo está confirmado el usuario GitHub @jakelincullampepuma-maker. Los otros
cuatro @usuarios quedan pendientes. CODEOWNERS no inventa cuentas. No hay
invitaciones, protecciones remotas ni asignaciones aplicadas en esta entrega.
