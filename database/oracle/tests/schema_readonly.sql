-- Solo lectura. Ejecutar manualmente EN EL ESQUEMA NUEVO una vez aprobado y creado.
SELECT table_name FROM user_tables WHERE table_name IN ('USUARIOS','CURSOS','ASIGNACIONES_DOCENTES','MATRICULAS','EVALUACIONES','NOTAS','PREFERENCIAS','CONSENTIMIENTOS','RECOMENDACIONES','ALERTAS') ORDER BY table_name;
SELECT constraint_name,table_name,status,validated FROM user_constraints WHERE constraint_type='R' AND table_name IN ('USUARIOS','CURSOS','ASIGNACIONES_DOCENTES','MATRICULAS','EVALUACIONES','NOTAS','PREFERENCIAS','CONSENTIMIENTOS','RECOMENDACIONES','ALERTAS') ORDER BY table_name,constraint_name;
SELECT privilege FROM session_privs ORDER BY privilege;
-- Esperado: 10 tablas y 12 FK ENABLED/VALIDATED; las FK no validan roles académicos.
