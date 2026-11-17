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
    WHERE (table_name = 'USUARIOS' AND column_name IN ('ID', 'ROL', 'ESTADO'))
       OR (table_name IN ('ESTUDIANTES', 'PROFESORES') AND column_name IN ('ID', 'USUARIO_ID'))
       OR (table_name = 'CURSOS' AND column_name IN ('ID', 'CODIGO', 'NOMBRE', 'ACTIVO'))
       OR (table_name = 'MATRICULAS' AND column_name IN ('ESTUDIANTE_ID', 'CURSO_ID'))
       OR (table_name = 'ASIGNACIONES_PROFESOR' AND column_name IN ('PROFESOR_ID', 'CURSO_ID'));
  IF n <> 15 THEN RAISE_APPLICATION_ERROR(-20034, 'Missing required columns for the six restricted views'); END IF;
  -- The local USER_TAB_PRIVS_MADE dictionary reports MONITOR_IA_V2 as grantor
  -- for PUBLIC INHERIT PRIVILEGES ON USER MONITOR_IA_V2.
  -- Ignore only this exact user-level grant; all other PUBLIC grants still fail.
  SELECT COUNT(*) INTO n FROM user_tab_privs_made
    WHERE (grantee = 'PUBLIC'
       OR (grantee = 'CAMPUS_APP' AND
         (privilege <> 'SELECT' OR grantable <> 'NO' OR table_name NOT IN
           ('V_CURSOS_LECTURA', 'V_MATRICULAS_CURSOS', 'V_ASIGNACIONES_CURSOS',
            'V_USUARIOS_CURSOS', 'V_ESTUDIANTES_CURSOS', 'V_PROFESORES_CURSOS'))))
      AND CASE
        WHEN grantee = 'PUBLIC' AND grantor = 'MONITOR_IA_V2'
          AND privilege = 'INHERIT PRIVILEGES' AND type = 'USER'
          AND table_name = 'MONITOR_IA_V2' AND grantable = 'NO'
        THEN 0 ELSE 1
      END = 1;
  IF n <> 0 THEN
    RAISE_APPLICATION_ERROR(-20035, 'Unexpected grants, including any base table or PUBLIC; DBA review required. No automatic REVOKE');
  END IF;
  SELECT COUNT(*) INTO n FROM user_col_privs_made WHERE grantee IN ('CAMPUS_APP', 'PUBLIC');
  IF n <> 0 THEN RAISE_APPLICATION_ERROR(-20036, 'Unexpected column grants; stop for DBA review'); END IF;
END;
/
