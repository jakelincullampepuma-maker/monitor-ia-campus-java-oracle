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
      ('CURSOS', 'ESTUDIANTES', 'PROFESORES', 'MATRICULAS', 'ASIGNACIONES_PROFESOR', 'V_USUARIOS_CURSOS');
  IF n <> 6 THEN RAISE_APPLICATION_ERROR(-20044, 'Expected exactly five table SELECT grants and one view SELECT grant'); END IF;
  DBMS_OUTPUT.PUT_LINE('Owner grants verified: five tables / one restricted read-only view. DBA and application checks still required.');
END;
/
SELECT table_name, privilege, grantable FROM user_tab_privs_made
WHERE grantee = 'CAMPUS_APP' ORDER BY table_name, privilege;
