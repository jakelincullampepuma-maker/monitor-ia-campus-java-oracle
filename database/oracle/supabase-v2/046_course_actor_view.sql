-- OPTIONAL, first run only, after the DBA confirms CAMPUS_APP exists and is locked.
-- Creates one view. No CREATE OR REPLACE, FORCE, table changes, or data changes.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
@@045_assert_course_runtime.sql
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM session_privs WHERE privilege = 'CREATE VIEW';
  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20037, 'The owner needs CREATE VIEW; never grant it to CAMPUS_APP'); END IF;
  SELECT COUNT(*) INTO n FROM user_objects WHERE object_name = 'V_USUARIOS_CURSOS';
  IF n <> 0 THEN
    RAISE_APPLICATION_ERROR(-20038, 'View name already exists. Verify with 047; do not replace it automatically');
  END IF;
END;
/
CREATE VIEW "MONITOR_IA_V2"."V_USUARIOS_CURSOS" ("ID", "ROL", "ESTADO") AS
SELECT "ID", "ROL", "ESTADO"
FROM "MONITOR_IA_V2"."USUARIOS"
WITH READ ONLY;
@@047_assert_course_actor_view.sql
