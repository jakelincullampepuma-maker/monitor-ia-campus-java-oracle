# Esquema Oracle propuesto — no desplegado
10 tablas, 12 FK y restricciones de nota/estado. Oracle 19c+; no BOOLEAN SQL,
ENUM PostgreSQL, JSONB ni sintaxis Alembic. IDs identity permiten importar IDs
explícitos en una futura migración aprobada. En esta entrega no se importa nada.

Este esquema inicial no reemplaza las 38 tablas anteriores. Carreras, ciclos,
secciones, aulas, horarios, sesiones y otras familias aún requieren modelado.
Aquí estudiante_id/profesor_id referencian usuarios.id; en el sistema anterior
Estudiante.id/Profesor.id eran entidades distintas. No copiar esos IDs sin
un mapeo explícito aprobado; decidir si conviene conservar perfiles separados
antes de cualquier migración real. El DDL actual es una propuesta revisable.

Ejecutar solo manualmente, en un esquema nuevo y autorizado, tras respaldo y
comprobación de la versión real de Oracle. No hay Flyway/Liquibase automático.
Oracle DDL hace COMMIT implícito: ROLLBACK NO revierte CREATE TABLE. Preparar
exportación/restauración y ensayo en una PDB desechable antes de aplicar nada.
No se incluye un DROP automatizado. `tests/schema_readonly.sql` no valida por sí
solo la sintaxis ni la ejecución del DDL; ambas pruebas Oracle siguen pendientes.

La cuenta dueña del esquema no será la cuenta de ejecución. El template de
grants es solo lectura; el login futuro necesitará permisos mínimos revisados
para auditoría/bloqueo de cuenta antes de habilitarlo. No crear usuarios Oracle
con contraseñas dentro de scripts. Sin grants a PUBLIC ni privilegios ANY/DBA.
Las políticas RLS de Supabase NO existen aquí: autorización por fila en Spring
y posible VPD Oracle requieren diseño, pruebas y aprobación específicos.

Pendientes de lógica transaccional: roles de matriculados/asignados, suma de
pesos, solapamiento de periodos y concurrencia optimista de notas. `version`
prepara esa revisión; no significa que el control ya esté implementado.
No se guardan fotografías, audio ni embeddings biométricos. Una alerta exige
revisión humana y jamás representa una sanción automática o diagnóstico.
