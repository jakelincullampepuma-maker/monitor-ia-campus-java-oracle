-- OPTIONAL owner-side validation of all six restricted course views, without data reads.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
@@045_assert_course_runtime.sql
DECLARE
  PROCEDURE assert_view(p_view VARCHAR2, p_base VARCHAR2, p_columns VARCHAR2) IS
    n NUMBER;
    actual_columns VARCHAR2(4000);
    expected_query VARCHAR2(4000) := 'SELECT' || p_columns || 'FROMMONITOR_IA_V2.' || p_base;
  BEGIN
    SELECT COUNT(*) INTO n FROM user_views v JOIN user_objects o
      ON o.object_name = v.view_name AND o.object_type = 'VIEW'
      WHERE v.view_name = p_view AND v.read_only = 'Y' AND o.status = 'VALID';
    IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20039, 'Expected a valid READ ONLY view: ' || p_view); END IF;
    SELECT LISTAGG(column_name, ',') WITHIN GROUP (ORDER BY column_id) INTO actual_columns
      FROM user_tab_columns WHERE table_name = p_view;
    IF actual_columns IS NULL OR actual_columns <> p_columns THEN
      RAISE_APPLICATION_ERROR(-20041, 'Unexpected view columns/order: ' || p_view);
    END IF;
    -- Column names alone cannot detect a sensitive expression hidden under a permitted alias.
    SELECT COUNT(*) INTO n FROM user_views WHERE view_name = p_view AND text_length <= 4000
      AND REGEXP_REPLACE(UPPER(text_vc), '[[:space:]"]', '') IN (expected_query, expected_query || 'WITHREADONLY');
    IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20045, 'View must be the exact direct projection: ' || p_view); END IF;
    SELECT COUNT(*) INTO n FROM user_dependencies WHERE name = p_view AND type = 'VIEW';
    IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20042, 'Unexpected view dependencies: ' || p_view); END IF;
    SELECT COUNT(*) INTO n FROM user_dependencies WHERE name = p_view AND type = 'VIEW'
      AND referenced_owner = 'MONITOR_IA_V2' AND referenced_name = p_base AND referenced_type = 'TABLE';
    IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20043, 'Unexpected view base: ' || p_view); END IF;
  END;
BEGIN
  assert_view('V_USUARIOS_CURSOS', 'USUARIOS', 'ID,ROL,ESTADO');
  assert_view('V_ESTUDIANTES_CURSOS', 'ESTUDIANTES', 'ID,USUARIO_ID');
  assert_view('V_PROFESORES_CURSOS', 'PROFESORES', 'ID,USUARIO_ID');
  assert_view('V_CURSOS_LECTURA', 'CURSOS', 'ID,CODIGO,NOMBRE,ACTIVO');
  assert_view('V_MATRICULAS_CURSOS', 'MATRICULAS', 'ESTUDIANTE_ID,CURSO_ID');
  assert_view('V_ASIGNACIONES_CURSOS', 'ASIGNACIONES_PROFESOR', 'PROFESOR_ID,CURSO_ID');
END;
/
