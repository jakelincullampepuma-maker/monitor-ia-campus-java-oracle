-- OPTIONAL read-only preflight for course access. Run as MONITOR_IA_V2 / FREEPDB1.
-- Not included by 000_install.sql. Never provisions or modifies an account.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
@@001_assert_target.sql
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM all_users WHERE username = 'CAMPUS_APP';
  IF n <> 1 THEN
    RAISE_APPLICATION_ERROR(-20030, 'CAMPUS_APP must exist in FREEPDB1 before preparing course access');
  END IF;
  SELECT COUNT(*) INTO n FROM user_tables;
  IF n <> 38 THEN RAISE_APPLICATION_ERROR(-20031, 'Expected the existing 38 tables; do not rerun the installer'); END IF;
  SELECT COUNT(*) INTO n FROM user_tab_columns c JOIN user_tables t ON t.table_name = c.table_name;
  IF n <> 273 THEN RAISE_APPLICATION_ERROR(-20032, 'Expected 273 table columns, excluding view columns'); END IF;
  SELECT COUNT(*) INTO n FROM user_tab_identity_cols;
  IF n <> 30 THEN RAISE_APPLICATION_ERROR(-20033, 'Expected the existing 30 IDENTITY columns'); END IF;
  SELECT COUNT(*) INTO n FROM user_tab_columns
    WHERE table_name = 'USUARIOS' AND column_name IN ('ID', 'ROL', 'ESTADO');
  IF n <> 3 THEN RAISE_APPLICATION_ERROR(-20034, 'Missing required actor columns'); END IF;
  SELECT COUNT(*) INTO n FROM user_tab_privs_made
    WHERE grantee = 'PUBLIC'
       OR (grantee = 'CAMPUS_APP' AND
         (privilege <> 'SELECT' OR grantable <> 'NO' OR table_name NOT IN
           ('CURSOS', 'ESTUDIANTES', 'PROFESORES', 'MATRICULAS', 'ASIGNACIONES_PROFESOR', 'V_USUARIOS_CURSOS')));
  IF n <> 0 THEN
    RAISE_APPLICATION_ERROR(-20035, 'Unexpected owner grants, including USUARIOS/PUBLIC; stop for DBA review. No automatic REVOKE');
  END IF;
  SELECT COUNT(*) INTO n FROM user_col_privs_made WHERE grantee IN ('CAMPUS_APP', 'PUBLIC');
  IF n <> 0 THEN RAISE_APPLICATION_ERROR(-20036, 'Unexpected column grants; stop for DBA review'); END IF;
END;
/
