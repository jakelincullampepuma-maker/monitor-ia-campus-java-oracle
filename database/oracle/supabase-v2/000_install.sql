-- Run with F5 (Run Script), connected as MONITOR_IA_V2 in FREEPDB1.
-- Review README.md first. This creates empty objects; DDL commits implicitly.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET SERVEROUTPUT ON
@@001_assert_target.sql
@@002_require_empty.sql
@@010_tables.sql
@@020_keys_checks.sql
@@021_type_checks.sql
@@030_foreign_keys.sql
@@040_fk_indexes.sql
@@090_verify.sql
PROMPT Installation and metadata verification completed. No source data imported.
