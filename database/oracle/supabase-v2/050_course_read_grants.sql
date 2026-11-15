-- OPTIONAL. CAMPUS_APP must already exist; run as MONITOR_IA_V2 / FREEPDB1.
-- Five academic tables plus one restricted view. No access to the USUARIOS table.
-- Never included by 000_install.sql. Repeating grants is safe only after guards pass.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
@@047_assert_course_actor_view.sql
GRANT SELECT ON "MONITOR_IA_V2"."V_USUARIOS_CURSOS" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."CURSOS" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."ESTUDIANTES" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."PROFESORES" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."MATRICULAS" TO CAMPUS_APP;
GRANT SELECT ON "MONITOR_IA_V2"."ASIGNACIONES_PROFESOR" TO CAMPUS_APP;
-- These object grants do not implement row-level authorization or authentication.
@@055_verify_course_read_access.sql
