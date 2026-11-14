-- OPTIONAL. Not invoked by the installer. Review the report and provision CAMPUS_APP privately.
-- Grants only for the existing internal CourseQueries port. No authentication endpoint enabled.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
@@001_assert_target.sql
GRANT SELECT ON "MONITOR_IA_V2"."USUARIOS" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."CURSOS" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."ESTUDIANTES" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."PROFESORES" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."MATRICULAS" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."ASIGNACIONES_PROFESOR" TO CAMPUS_APP;
-- USUARIOS contains password_hash and security fields. Review narrower views/column access
-- before production; SQL object grants do not implement row-level authorization.
