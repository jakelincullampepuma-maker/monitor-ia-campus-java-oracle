param([string]$MigrationDirectory = (Join-Path $PSScriptRoot '../supabase-v2'))
$ErrorActionPreference = 'Stop'
$checks = 0
function Require([bool]$condition, [string]$message) {
    if (-not $condition) { throw $message }
    $script:checks++
}
function SqlCode([string]$name) {
    $sql = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $MigrationDirectory $name)
    return [regex]::Replace($sql, '(?m)^\s*--[^\r\n]*', '')
}
$preflight = SqlCode '045_assert_course_runtime.sql'
$view = SqlCode '046_course_actor_view.sql'
$assertView = SqlCode '047_assert_course_actor_view.sql'
$grants = SqlCode '050_course_read_grants.sql'
$verify = SqlCode '055_verify_course_read_access.sql'
$install = SqlCode '000_install.sql'
$expected = @('ASIGNACIONES_PROFESOR','CURSOS','ESTUDIANTES','MATRICULAS','PROFESORES','V_USUARIOS_CURSOS')
$actual = @([regex]::Matches($grants, '(?m)^GRANT SELECT ON "MONITOR_IA_V2"\."([A-Z_]+)" TO CAMPUS_APP;$') |
    ForEach-Object { $_.Groups[1].Value } | Sort-Object)
Require ($actual.Count -eq 6 -and ($actual -join ',') -ceq ($expected -join ',')) 'Exactly five table grants and one view grant'
Require ([regex]::Matches($grants, '(?im)^\s*GRANT\b').Count -eq 6) 'No additional grants or grant options'
Require ($grants.Contains('@@047_assert_course_actor_view.sql')) 'Validate restricted view before grants'
Require ($grants.Contains('@@055_verify_course_read_access.sql')) 'Verify owner grants after provisioning'
Require ($preflight.Contains('@@001_assert_target.sql')) 'Owner/PDB guard before access changes'
Require ($preflight.Contains("FROM all_users WHERE username = 'CAMPUS_APP'")) 'Existing account is required'
Require ($preflight.Contains('n <> 38') -and $preflight.Contains('n <> 273') -and $preflight.Contains('n <> 30')) 'Existing table inventory protected'
Require ($preflight.Contains('JOIN user_tables t ON t.table_name = c.table_name')) 'Table column count excludes added view columns'
Require ($preflight.Contains("grantee = 'PUBLIC'") -and $preflight.Contains("privilege <> 'SELECT'")) 'Reject broad or public grants'
Require ($preflight.Contains("grantable <> 'NO'") -and $preflight.Contains('user_col_privs_made')) 'Reject delegation and column grants'
$projection = '(?s)CREATE VIEW "MONITOR_IA_V2"\."V_USUARIOS_CURSOS" \("ID", "ROL", "ESTADO"\) AS\s+SELECT "ID", "ROL", "ESTADO"\s+FROM "MONITOR_IA_V2"\."USUARIOS"\s+WITH READ ONLY;'
Require ($view -match $projection) 'View exposes only ID/ROL/ESTADO and is READ ONLY'
Require ([regex]::Matches($view, '(?im)^CREATE VIEW\b').Count -eq 1) 'Exactly one view creation'
Require ($view.Contains('@@045_assert_course_runtime.sql')) 'Account preflight before view creation'
Require ($view.IndexOf('@@045_assert_course_runtime.sql') -lt $view.IndexOf('CREATE VIEW "')) 'Preflight precedes view DDL'
Require ($view.Contains("privilege = 'CREATE VIEW'") -and $view.Contains("object_name = 'V_USUARIOS_CURSOS'")) 'Owner privilege and name collision checked'
Require ($assertView.Contains("v.read_only = 'Y'") -and $assertView.Contains("o.status = 'VALID'")) 'Validate deployed view read-only status'
Require ($assertView.Contains("column_id = 1 AND column_name = 'ID'") -and $assertView.Contains('n <> 3')) 'Verify exact column contract'
Require ($assertView.Contains("referenced_name = 'USUARIOS'") -and $assertView.Contains('n <> 1')) 'Verify view dependency'
Require ($assertView.Contains('REGEXP_REPLACE(UPPER(text_vc)') -and $assertView.Contains('SELECTID,ROL,ESTADOFROMMONITOR_IA_V2.USUARIOS')) 'Reject sensitive expressions aliased as allowed view columns'
Require ($verify.Contains('n <> 6') -and $verify.Contains('@@047_assert_course_actor_view.sql')) 'Verify final six grants without data access'
foreach ($name in @('045_assert_course_runtime.sql','046_course_actor_view.sql','047_assert_course_actor_view.sql','050_course_read_grants.sql','055_verify_course_read_access.sql')) {
    $code = SqlCode $name
    Require (-not $install.Contains('@@' + $name)) "Manual-only access stage: $name"
    Require ($code.Contains('WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK') -and $code.Contains('WHENEVER OSERROR EXIT FAILURE ROLLBACK')) "Stop on first error: $name"
    Require ($code.Contains('SET DEFINE OFF')) "No substitution secrets: $name"
    Require ($code -notmatch '(?im)^\s*(DROP|TRUNCATE|DELETE|UPDATE|INSERT|MERGE|REVOKE|ALTER\s+TABLE|CREATE\s+(?:OR\s+REPLACE\s+|FORCE\s+|TABLE))\b') "No table/data replacement or automatic revocation: $name"
}
$root = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$root = Split-Path $root -Parent
$query = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'oracle-adapter/src/main/java/pe/monitorcampus/oracleadapter/JdbcCourseQueries.java')
$integration = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'backend/src/test/java/pe/monitorcampus/backend/OracleReadOnlyIT.java')
Require ($query.Contains('MONITOR_IA_V2.V_USUARIOS_CURSOS') -and -not $query.Contains('MONITOR_IA_V2.USUARIOS')) 'JDBC never queries the base user table'
Require ($query.Contains('u.ID = :actorUserId') -and $query.Contains("u.ESTADO = 'activo'")) 'Authenticated identity and active-state filter retained'
Require ($integration.Contains('"SESIONES_CLASE", "USUARIOS"') -and $integration.Contains('assertCourseActorViewIsRestricted')) 'Live checks deny base users and inspect view shape'
Require ($integration.Contains('ORACLE_RUN_READ_ONLY_CHECKS')) 'Live Oracle check remains explicitly opt-in'
Write-Output "$checks course-access security checks passed. Static analysis only; Oracle not contacted."
