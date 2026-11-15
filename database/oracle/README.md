# Oracle 26ai: estructura completa de Supabase

La estructura está en **[supabase-v2/000_install.sql](supabase-v2/000_install.sql)**: 38 tablas, 273 columnas y las 133 restricciones originales. El equipo confirmó el 2026-11-13 que Jesús ya ejecutó el instalador y su verificación en `MONITOR_IA_V2`/`FREEPDB1`, con 30 IDENTITY y cero registros. No repitas la instalación en ese destino. El agente no ha accedido a esa base ni ejecutado SQL remoto.

Para continuar con cuenta de aplicación, permisos y TCPS: [Manual de conexión de Jesús](../../MANUAL_CONEXION_JESUS.md), [Manual de conexión de Jakelin](../../MANUAL_CONEXION_JAKELIN.md) y [estado Java/pruebas](../../docs/PREPARACION_CONEXION_ORACLE.md).

Seguridad de cursos, actualizada el 2026-11-14: CAMPUS_APP aún debe ser creada por el DBA y mantenerse bloqueada durante la preparación. Como propietario ejecuta manualmente `045_assert_course_runtime.sql`, `046_course_actor_view.sql`, `047_assert_course_actor_view.sql`, `050_course_read_grants.sql` y `055_verify_course_read_access.sql` en ese orden, desde `supabase-v2/`, siguiendo el manual. `047` también se incluye automáticamente para validar la vista antes de GRANT. Se añade **una vista READ ONLY con ID/ROL/ESTADO**, sin alterar las 38 tablas. Los seis SELECT autorizan cinco tablas y V_USUARIOS_CURSOS; nunca USUARIOS. Las etapas se detienen si falta la cuenta o hay permisos incompatibles, y no sustituyen objetos ni revocan permisos automáticamente. Ninguna forma parte de `000_install.sql`.

Para TCPS con WALLET_ROOT inicialmente vacío, CA privada de laboratorio/institucional, respaldo y reinicio planificado: [procedimiento TCPS](../../docs/ORACLE_TCPS_LABORATORIO.md). No se ha ejecutado contra Oracle.

Ruta privada acordada: Tailscale entre tailnets diferentes, Oracle en `100.127.27.32:2484` y cliente en `100.64.190.16`. Share aceptado, peer Online y DNS correcto; faltan validación completa de políticas y listener. [Guía para la consola de Jesús](../../docs/TAILSCALE_ORACLE_COMPARTIDO.md) y [fragmento JSON con marcador de identidad](network/tailscale-course-access.template.json). La plantilla no reemplaza una política completa ni acredita acceso efectivo; las reglas amplias deben revisarse incluso después de compartir. Antes de ejecutar DDL/GRANT, completar respaldo e inventario siguiendo el orden del manual de Jesús.

- [Manual para Jesús](MANUAL_JESUS.md): inspección previa, SQL Developer F5, pasos y tratamiento de errores.
- [Informe Java e incompatibilidades](../../docs/ORACLE_26AI_INTEGRACION.md): decisiones pendientes, implementación y pruebas reales.
- [Manifiesto verificable](supabase-v2/manifest.json): cada columna/restricción, hashes de CSV, identidades, índices y dependencias.
- [Fuentes](source/): copias de ambos CSV de metadatos, sin registros de negocio.

`001_initial.sql` y `002_read_grants_template.sql` son referencias históricas del prototipo incompatible de 10 tablas. Se conservan para comparación y se bloquean al ejecutarlos como script. No selecciones ni ejecutes sus sentencias individuales y no combines modelos. El instalador nuevo se detiene ante cualquier objeto existente; no reemplaza tablas.

Para regenerar y comprobar los archivos sin Oracle, desde la raíz:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File database/oracle/tools/Generate-SupabaseMigration.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File database/oracle/tools/Test-SupabaseMigration.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File database/oracle/tools/Test-CourseReadSecurity.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File database/oracle/tools/Test-PrivateAccessPolicy.ps1
```

Son herramientas PowerShell para los CSV concretos recibidos, con tipos y expresiones admitidos explícitamente. No son un traductor SQL general. Los documentos se tratan como datos. Revisa cambios de fuentes y el diff antes de regenerar una migración compartida.

No hay Flyway/Liquibase ni Auto-DDL. El perfil base no crea DataSource; el perfil Oracle conserva TCPS y la separación de propietario y cuenta de aplicación. Crear tablas vacías biométricas o de modelos no activa captura, entrenamiento, inferencia ni tareas proactivas.
