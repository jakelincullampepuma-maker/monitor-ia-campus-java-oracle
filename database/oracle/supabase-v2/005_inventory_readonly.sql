-- Safe inspection before deciding whether the install can run. Execute with F5.
SET DEFINE OFF
SELECT SYS_CONTEXT('USERENV','SESSION_USER') AS session_user,
       SYS_CONTEXT('USERENV','CURRENT_SCHEMA') AS current_schema,
       SYS_CONTEXT('USERENV','CON_NAME') AS pdb
FROM dual;
SELECT product, version_full FROM product_component_version;
SELECT parameter, value FROM nls_database_parameters
WHERE parameter IN ('NLS_CHARACTERSET', 'NLS_NCHAR_CHARACTERSET');
SELECT object_type, object_name, status FROM user_objects ORDER BY object_type, object_name;
SELECT table_name, column_name, data_type, nullable FROM user_tab_columns ORDER BY table_name, column_id;
SELECT privilege FROM session_privs ORDER BY privilege;
SELECT tablespace_name, bytes, max_bytes FROM user_ts_quotas;
SELECT DBTIMEZONE, SESSIONTIMEZONE FROM dual;
