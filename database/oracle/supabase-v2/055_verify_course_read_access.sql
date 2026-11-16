-- OPTIONAL owner-side metadata audit only. No rows are read from academic tables.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET SERVEROUTPUT ON
@@047_assert_course_actor_view.sql
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM user_tab_privs_made WHERE grantee = 'CAMPUS_APP'
    AND privilege = 'SELECT' AND grantable = 'NO' AND table_name IN
      ('V_CURSOS_LECTURA', 'V_MATRICULAS_CURSOS', 'V_ASIGNACIONES_CURSOS',
       'V_USUARIOS_CURSOS', 'V_ESTUDIANTES_CURSOS', 'V_PROFESORES_CURSOS');
  IF n <> 6 THEN RAISE_APPLICATION_ERROR(-20044, 'Expected exactly six view SELECT grants and no base-table grants'); END IF;
  DBMS_OUTPUT.PUT_LINE('Owner grants verified: six restricted read-only views, no base tables. DBA and application checks still required.');
END;
/
SELECT table_name, privilege, grantable FROM user_tab_privs_made
WHERE grantee = 'CAMPUS_APP' ORDER BY table_name, privilege;
