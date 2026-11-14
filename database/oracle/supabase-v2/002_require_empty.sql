-- Fail closed. Never skip objects, replace tables, or mix with the 10-table model.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
@@001_assert_target.sql
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM user_objects;
  IF n <> 0 THEN
    RAISE_APPLICATION_ERROR(-20003, 'MONITOR_IA_V2 is not empty. Stop and request a reviewed coexistence/migration plan');
  END IF;
  SELECT COUNT(*) INTO n FROM nls_database_parameters
    WHERE parameter = 'NLS_CHARACTERSET' AND value = 'AL32UTF8';
  IF n <> 1 THEN
    RAISE_APPLICATION_ERROR(-20004, 'AL32UTF8 is required to preserve source Unicode text');
  END IF;
  SELECT COUNT(*) INTO n FROM session_privs WHERE privilege IN ('CREATE TABLE', 'CREATE SEQUENCE');
  IF n <> 2 THEN
    RAISE_APPLICATION_ERROR(-20005, 'DBA must grant CREATE TABLE / CREATE SEQUENCE to the schema owner');
  END IF;
END;
/
