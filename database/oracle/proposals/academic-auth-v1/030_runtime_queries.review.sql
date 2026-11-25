-- REVIEW_ONLY. Parameterized SQL design for future adapters, NOT executed.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
PROMPT REVIEW_ONLY - JDBC implementations and tests require later approval.
EXIT FAILURE ROLLBACK

SET DEFINE OFF
-- Future CAMPUS_AUTH login lookup. Compare exact binary USERNAME, never email,
-- a wildcard or a client user ID. Read at most two rows and fail if ambiguous.
-- The hash may reach only PasswordEncoder in trusted backend memory, never logs.
SELECT c.USUARIO_ID, c.PASSWORD_BCRYPT, c.HABILITADA,
       c.VERSION_CREDENCIAL, c.BLOQUEADA_HASTA, u.ROL, u.ESTADO
FROM MONITOR_AUTH_OWNER.V_CREDENCIALES_LOGIN c
JOIN MONITOR_IA_V2.V_USUARIOS_AUTH u ON u.ID = c.USUARIO_ID
WHERE NLSSORT(u.USERNAME, 'NLS_SORT=BINARY') = NLSSORT(:identificador, 'NLS_SORT=BINARY')
FETCH FIRST 2 ROWS ONLY;

-- Future post-BCrypt and per-request recheck, using only a subject/version from
-- successful credential verification or from a fully verified JWT.
-- Empty means deny. SQL/connection errors mean unavailable, never allow.
SELECT c.USUARIO_ID, c.VERSION_CREDENCIAL, u.ROL, u.ESTADO
FROM MONITOR_AUTH_OWNER.V_CREDENCIALES_ESTADO c
JOIN MONITOR_IA_V2.V_USUARIOS_AUTH u ON u.ID = c.USUARIO_ID
WHERE c.USUARIO_ID = :verifiedUserId
  AND c.VERSION_CREDENCIAL = :verifiedCredentialVersion
  AND c.HABILITADA = 1
  AND (c.BLOQUEADA_HASTA IS NULL OR c.BLOQUEADA_HASTA <= SYSTIMESTAMP)
  AND u.ESTADO = 'activo'
  AND u.ROL IN ('estudiante', 'profesor');
-- Academic repositories must still apply live enrollment/assignment filtering.
-- No INSERT, UPDATE, DELETE, MERGE, session storage or old PASSWORD_HASH fallback.
