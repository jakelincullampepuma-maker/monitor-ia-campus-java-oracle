-- OPTIONAL read-only verification before granting access, including partial retries.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
@@045_assert_course_runtime.sql
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM user_views v JOIN user_objects o
    ON o.object_name = v.view_name AND o.object_type = 'VIEW'
    WHERE v.view_name = 'V_USUARIOS_CURSOS' AND v.read_only = 'Y' AND o.status = 'VALID';
  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20039, 'Expected a valid READ ONLY V_USUARIOS_CURSOS'); END IF;
  SELECT COUNT(*) INTO n FROM user_tab_columns WHERE table_name = 'V_USUARIOS_CURSOS';
  IF n <> 3 THEN RAISE_APPLICATION_ERROR(-20040, 'Actor view must expose exactly three columns'); END IF;
  SELECT COUNT(*) INTO n FROM user_tab_columns WHERE table_name = 'V_USUARIOS_CURSOS'
    AND ((column_id = 1 AND column_name = 'ID') OR (column_id = 2 AND column_name = 'ROL')
      OR (column_id = 3 AND column_name = 'ESTADO'));
  IF n <> 3 THEN RAISE_APPLICATION_ERROR(-20041, 'Actor view column contract must be ID, ROL, ESTADO'); END IF;
  -- Names alone are insufficient: an existing view could alias a sensitive expression.
  -- Accept only the direct projection created by 046 (with or without the dictionary's READ ONLY suffix).
  SELECT COUNT(*) INTO n FROM user_views WHERE view_name = 'V_USUARIOS_CURSOS' AND text_length <= 4000
    AND REGEXP_REPLACE(UPPER(text_vc), '[[:space:]"]', '') IN
      ('SELECTID,ROL,ESTADOFROMMONITOR_IA_V2.USUARIOS',
       'SELECTID,ROL,ESTADOFROMMONITOR_IA_V2.USUARIOSWITHREADONLY');
  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20045, 'Actor view must be the exact direct projection, not aliases of other columns'); END IF;
  SELECT COUNT(*) INTO n FROM user_dependencies WHERE name = 'V_USUARIOS_CURSOS' AND type = 'VIEW';
  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20042, 'Unexpected actor view dependencies'); END IF;
  SELECT COUNT(*) INTO n FROM user_dependencies WHERE name = 'V_USUARIOS_CURSOS' AND type = 'VIEW'
    AND referenced_owner = 'MONITOR_IA_V2' AND referenced_name = 'USUARIOS' AND referenced_type = 'TABLE';
  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20043, 'Actor view must depend only on MONITOR_IA_V2.USUARIOS'); END IF;
END;
/
