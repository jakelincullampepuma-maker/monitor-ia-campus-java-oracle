-- OPTIONAL: creates only missing views, preserving existing views with the exact contract.
-- After DBA review/backup, CAMPUS_APP must exist and remain locked.
-- No OR REPLACE/FORCE, table changes, data changes or automatic REVOKE.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
@@045_assert_course_runtime.sql
DECLARE
  CURSOR planned_views IS
    SELECT 'V_USUARIOS_CURSOS' view_name, 'USUARIOS' base_name, 'ID,ROL,ESTADO' column_list,
      'CREATE VIEW "MONITOR_IA_V2"."V_USUARIOS_CURSOS" ("ID", "ROL", "ESTADO") AS SELECT "ID", "ROL", "ESTADO" FROM "MONITOR_IA_V2"."USUARIOS" WITH READ ONLY' ddl
    FROM dual
    UNION ALL
    SELECT 'V_ESTUDIANTES_CURSOS', 'ESTUDIANTES', 'ID,USUARIO_ID',
      'CREATE VIEW "MONITOR_IA_V2"."V_ESTUDIANTES_CURSOS" ("ID", "USUARIO_ID") AS SELECT "ID", "USUARIO_ID" FROM "MONITOR_IA_V2"."ESTUDIANTES" WITH READ ONLY'
    FROM dual
    UNION ALL
    SELECT 'V_PROFESORES_CURSOS', 'PROFESORES', 'ID,USUARIO_ID',
      'CREATE VIEW "MONITOR_IA_V2"."V_PROFESORES_CURSOS" ("ID", "USUARIO_ID") AS SELECT "ID", "USUARIO_ID" FROM "MONITOR_IA_V2"."PROFESORES" WITH READ ONLY'
    FROM dual
    UNION ALL
    SELECT 'V_CURSOS_LECTURA', 'CURSOS', 'ID,CODIGO,NOMBRE,ACTIVO',
      'CREATE VIEW "MONITOR_IA_V2"."V_CURSOS_LECTURA" ("ID", "CODIGO", "NOMBRE", "ACTIVO") AS SELECT "ID", "CODIGO", "NOMBRE", "ACTIVO" FROM "MONITOR_IA_V2"."CURSOS" WITH READ ONLY'
    FROM dual
    UNION ALL
    SELECT 'V_MATRICULAS_CURSOS', 'MATRICULAS', 'ESTUDIANTE_ID,CURSO_ID',
      'CREATE VIEW "MONITOR_IA_V2"."V_MATRICULAS_CURSOS" ("ESTUDIANTE_ID", "CURSO_ID") AS SELECT "ESTUDIANTE_ID", "CURSO_ID" FROM "MONITOR_IA_V2"."MATRICULAS" WITH READ ONLY'
    FROM dual
    UNION ALL
    SELECT 'V_ASIGNACIONES_CURSOS', 'ASIGNACIONES_PROFESOR', 'PROFESOR_ID,CURSO_ID',
      'CREATE VIEW "MONITOR_IA_V2"."V_ASIGNACIONES_CURSOS" ("PROFESOR_ID", "CURSO_ID") AS SELECT "PROFESOR_ID", "CURSO_ID" FROM "MONITOR_IA_V2"."ASIGNACIONES_PROFESOR" WITH READ ONLY'
    FROM dual;
  n NUMBER;
  actual_columns VARCHAR2(4000);
  expected_query VARCHAR2(4000);
BEGIN
  SELECT COUNT(*) INTO n FROM user_sys_privs WHERE privilege = 'CREATE VIEW' AND admin_option = 'NO';
  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20037, 'Owner needs direct CREATE VIEW without ADMIN OPTION; never grant it to CAMPUS_APP'); END IF;
  -- Check ALL existing names before any DDL. Existing objects are never replaced.
  FOR v IN planned_views LOOP
    SELECT COUNT(*) INTO n FROM user_objects WHERE object_name = v.view_name;
    IF n > 0 THEN
      SELECT COUNT(*) INTO n FROM user_views uv JOIN user_objects uo
        ON uo.object_name = uv.view_name AND uo.object_type = 'VIEW'
        WHERE uv.view_name = v.view_name AND uv.read_only = 'Y' AND uo.status = 'VALID';
      IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20038, 'Existing name must be a valid READ ONLY view: ' || v.view_name); END IF;
      SELECT LISTAGG(column_name, ',') WITHIN GROUP (ORDER BY column_id) INTO actual_columns
        FROM user_tab_columns WHERE table_name = v.view_name;
      IF actual_columns IS NULL OR actual_columns <> v.column_list THEN
        RAISE_APPLICATION_ERROR(-20040, 'Existing view has unexpected columns: ' || v.view_name);
      END IF;
      expected_query := 'SELECT' || v.column_list || 'FROMMONITOR_IA_V2.' || v.base_name;
      SELECT COUNT(*) INTO n FROM user_views WHERE view_name = v.view_name AND text_length <= 4000
        AND REGEXP_REPLACE(UPPER(text_vc), '[[:space:]"]', '') IN (expected_query, expected_query || 'WITHREADONLY');
      IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20045, 'Existing view is not the exact direct projection: ' || v.view_name); END IF;
      SELECT COUNT(*) INTO n FROM user_dependencies WHERE name = v.view_name AND type = 'VIEW';
      IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20042, 'Unexpected view dependencies: ' || v.view_name); END IF;
      SELECT COUNT(*) INTO n FROM user_dependencies WHERE name = v.view_name AND type = 'VIEW'
        AND referenced_owner = 'MONITOR_IA_V2' AND referenced_name = v.base_name AND referenced_type = 'TABLE';
      IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20043, 'Unexpected view base: ' || v.view_name); END IF;
    END IF;
  END LOOP;
  -- DDL is limited to the six literal statements above; no input/substitution SQL.
  FOR v IN planned_views LOOP
    SELECT COUNT(*) INTO n FROM user_objects WHERE object_name = v.view_name;
    IF n = 0 THEN EXECUTE IMMEDIATE v.ddl; END IF;
  END LOOP;
END;
/
@@047_assert_course_actor_view.sql
