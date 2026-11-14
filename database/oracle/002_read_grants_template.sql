-- RETIRED: these permissions belong to the incompatible 10-table prototype.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
BEGIN
  RAISE_APPLICATION_ERROR(-20091, 'Retired grants. Use reviewed supabase-v2/050_course_read_grants.sql');
END;
/
-- REVISIÓN MANUAL: CAMPUS_APP debe ser provisionado por el DBA sin compartir credenciales.
-- Ejecutar como dueño del nuevo esquema, jamás como rutina de arranque.
-- Acceso inicial solo lectura; cada permiso DML posterior requiere revisión por caso de uso.
GRANT SELECT ON usuarios TO CAMPUS_APP;
GRANT SELECT ON cursos TO CAMPUS_APP;
GRANT SELECT ON asignaciones_docentes TO CAMPUS_APP;
GRANT SELECT ON matriculas TO CAMPUS_APP;
GRANT SELECT ON evaluaciones TO CAMPUS_APP;
GRANT SELECT ON notas TO CAMPUS_APP;
GRANT SELECT ON preferencias TO CAMPUS_APP;
GRANT SELECT ON consentimientos TO CAMPUS_APP;
GRANT SELECT ON recomendaciones TO CAMPUS_APP;
GRANT SELECT ON alertas TO CAMPUS_APP;
-- Sin PUBLIC, DBA, ANY TABLE, DDL, ni permisos para la cuenta de Android o del navegador.
