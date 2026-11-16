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
function QuotedNames([string]$text) {
    return @([regex]::Matches($text, "'([A-Z_]+)'") | ForEach-Object { $_.Groups[1].Value } | Sort-Object)
}
$preflight = SqlCode '045_assert_course_runtime.sql'
$create = SqlCode '046_course_actor_view.sql'
$assertViews = SqlCode '047_assert_course_actor_view.sql'
$grants = SqlCode '050_course_read_grants.sql'
$verify = SqlCode '055_verify_course_read_access.sql'
$install = SqlCode '000_install.sql'
$expected = @('V_ASIGNACIONES_CURSOS','V_CURSOS_LECTURA','V_ESTUDIANTES_CURSOS','V_MATRICULAS_CURSOS','V_PROFESORES_CURSOS','V_USUARIOS_CURSOS')
$actual = @([regex]::Matches($grants, '(?m)^GRANT SELECT ON "MONITOR_IA_V2"\."([A-Z_]+)" TO CAMPUS_APP;$') |
    ForEach-Object { $_.Groups[1].Value } | Sort-Object)
Require ($actual.Count -eq 6 -and ($actual -join ',') -ceq ($expected -join ',')) 'Exactly six restricted-view grants, no base tables'
Require ([regex]::Matches($grants, '(?im)^\s*GRANT\b').Count -eq 6) 'No extra grants or grant options'
Require ($grants.Contains('@@047_assert_course_actor_view.sql')) 'All views validated before GRANT'
Require ($grants.Contains('@@055_verify_course_read_access.sql')) 'Final owner audit required'
Require ($grants.IndexOf('@@047_assert_course_actor_view.sql') -lt $grants.IndexOf('GRANT SELECT')) 'Validation must precede every grant'
Require ($preflight.Contains('@@001_assert_target.sql')) 'Owner/PDB guard retained'
Require ($preflight.Contains("FROM all_users WHERE username = 'CAMPUS_APP'")) 'Application account must already exist'
Require ($preflight.Contains('n <> 38') -and $preflight.Contains('n <> 273') -and $preflight.Contains('n <> 30')) '38 tables / 273 table columns / 30 IDENTITY retained'
Require ($preflight.Contains('JOIN user_tables t ON t.table_name = c.table_name')) 'View columns excluded from table column count'
Require ($preflight.Contains("table_name IN ('ESTUDIANTES', 'PROFESORES') AND column_name IN ('ID', 'USUARIO_ID')") -and $preflight.Contains('n <> 15')) 'Required columns for six views checked'
foreach ($baseContract in @(
    "table_name = 'USUARIOS' AND column_name IN ('ID', 'ROL', 'ESTADO')",
    "table_name = 'CURSOS' AND column_name IN ('ID', 'CODIGO', 'NOMBRE', 'ACTIVO')",
    "table_name = 'MATRICULAS' AND column_name IN ('ESTUDIANTE_ID', 'CURSO_ID')",
    "table_name = 'ASIGNACIONES_PROFESOR' AND column_name IN ('PROFESOR_ID', 'CURSO_ID')"
)) { Require ($preflight.Contains($baseContract)) ('Preflight column contract: ' + $baseContract) }
Require ($preflight.Contains("grantee = 'PUBLIC'") -and $preflight.Contains("privilege <> 'SELECT'")) 'Public and non-SELECT grants rejected'
Require ($preflight.Contains("grantable <> 'NO'") -and $preflight.Contains('user_col_privs_made')) 'Delegation and column grants rejected'
$preflightNames = QuotedNames ([regex]::Match($preflight, '(?s)table_name NOT IN\s*\(([^)]+)\)').Groups[1].Value)
$verifyNames = QuotedNames ([regex]::Match($verify, '(?s)table_name IN\s*\(([^)]+)\)').Groups[1].Value)
Require (($preflightNames -join ',') -ceq ($expected -join ',')) 'Preflight rejects direct grants on every base table'
Require (($verifyNames -join ',') -ceq ($expected -join ',')) 'Final audit uses the same exact allowlist'
$contracts = @(
    @{View='V_USUARIOS_CURSOS';Base='USUARIOS';Columns=@('ID','ROL','ESTADO')},
    @{View='V_ESTUDIANTES_CURSOS';Base='ESTUDIANTES';Columns=@('ID','USUARIO_ID')},
    @{View='V_PROFESORES_CURSOS';Base='PROFESORES';Columns=@('ID','USUARIO_ID')},
    @{View='V_CURSOS_LECTURA';Base='CURSOS';Columns=@('ID','CODIGO','NOMBRE','ACTIVO')},
    @{View='V_MATRICULAS_CURSOS';Base='MATRICULAS';Columns=@('ESTUDIANTE_ID','CURSO_ID')},
    @{View='V_ASIGNACIONES_CURSOS';Base='ASIGNACIONES_PROFESOR';Columns=@('PROFESOR_ID','CURSO_ID')}
)
$ddl = @([regex]::Matches($create, "'(CREATE VIEW[^']+)'") | ForEach-Object { $_.Groups[1].Value })
Require ($ddl.Count -eq 6) 'Exactly six literal view definitions'
Require ([regex]::Matches($assertViews, "(?m)^\s*assert_view\('").Count -eq 6) 'Exactly six view-validation calls'
foreach ($contract in $contracts) {
    $columns = ($contract.Columns | ForEach-Object { '"' + $_ + '"' }) -join ', '
    $statement = 'CREATE VIEW "MONITOR_IA_V2"."' + $contract.View + '" (' + $columns + ') AS SELECT ' + $columns + ' FROM "MONITOR_IA_V2"."' + $contract.Base + '" WITH READ ONLY'
    Require (@($ddl | Where-Object { $_ -ceq $statement }).Count -eq 1) ("Exact direct projection, no extra fields: " + $contract.View)
    $assertion = "assert_view('" + $contract.View + "', '" + $contract.Base + "', '" + ($contract.Columns -join ',') + "');"
    Require ($assertViews.Contains($assertion)) ("Validate exact columns/base: " + $contract.View)
}
Require ($create.Contains("FROM user_sys_privs WHERE privilege = 'CREATE VIEW' AND admin_option = 'NO'")) 'Direct CREATE VIEW without ADMIN OPTION required for owner'
Require ($create.Contains('@@045_assert_course_runtime.sql') -and $create.IndexOf('@@045_assert_course_runtime.sql') -lt $create.IndexOf('DECLARE')) 'Account and target preflight before any DDL'
Require ($create.Contains('IF n = 0 THEN EXECUTE IMMEDIATE v.ddl; END IF;')) 'Create only missing views from fixed literal plan'
Require ([regex]::Matches($create, '(?i)EXECUTE IMMEDIATE').Count -eq 1) 'Only one bounded DDL execution site'
Require ($create.IndexOf('-20045') -lt $create.IndexOf('EXECUTE IMMEDIATE')) 'Existing definitions checked before any DDL'
Require ($create.Contains('@@047_assert_course_actor_view.sql')) 'Post-creation validation retained'
foreach ($validation in @($create, $assertViews)) {
    Require ($validation.Contains("read_only = 'Y'") -and $validation.Contains("status = 'VALID'")) 'Existing/new views must be valid READ ONLY'
    Require ($validation.Contains('LISTAGG(column_name') -and $validation.Contains('ORDER BY column_id') -and $validation.Contains('actual_columns IS NULL')) 'Exact column names/order, including missing views'
    Require ($validation.Contains('REGEXP_REPLACE(UPPER(text_vc)') -and $validation.Contains('text_length <= 4000')) 'Definition checked without truncation'
    Require ($validation.Contains('expected_query') -and $validation.Contains("'WITHREADONLY'") -and $validation.Contains('-20045')) 'Sensitive expressions under aliases rejected'
    Require ($validation.Contains('user_dependencies') -and $validation.Contains("referenced_owner = 'MONITOR_IA_V2'") -and $validation.Contains("referenced_type = 'TABLE'")) 'Single expected base dependency checked'
}
Require ($verify.Contains('n <> 6') -and $verify.Contains('@@047_assert_course_actor_view.sql')) 'Final six grants checked without row reads'
foreach ($name in @('045_assert_course_runtime.sql','046_course_actor_view.sql','047_assert_course_actor_view.sql','050_course_read_grants.sql','055_verify_course_read_access.sql')) {
    $code = SqlCode $name
    Require (-not $install.Contains('@@' + $name)) ("Manual-only stage: " + $name)
    Require ($code.Contains('WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK') -and $code.Contains('WHENEVER OSERROR EXIT FAILURE ROLLBACK')) ("Stop on error: " + $name)
    Require ($code.Contains('SET DEFINE OFF')) ("No substitution input: " + $name)
    Require ($code -notmatch '(?im)^\s*(DROP|TRUNCATE|DELETE|UPDATE|INSERT|MERGE|REVOKE|ALTER\s+TABLE)\b') ("No table/data changes or automatic revocation: " + $name)
    Require ($code -notmatch '(?i)\bCREATE\s+(?:OR\s+REPLACE|FORCE|TABLE)\b') ("No replacement or new base tables: " + $name)
}
$root = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$query = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'oracle-adapter/src/main/java/pe/monitorcampus/oracleadapter/JdbcCourseQueries.java')
$integration = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'backend/src/test/java/pe/monitorcampus/backend/OracleReadOnlyIT.java')
$objects = @([regex]::Matches($query, 'MONITOR_IA_V2\.([A-Z_]+)') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
Require (($objects -join ',') -ceq ($expected -join ',')) 'JDBC uses exactly six views and no base tables'
Require ($query.Contains('u.ID = :actorUserId') -and $query.Contains("u.ESTADO = 'activo'")) 'Bound identity and active-state authorization retained'
Require ($query.Contains('m.ESTUDIANTE_ID = e.ID') -and $query.Contains('a.PROFESOR_ID = p.ID') -and $query.Contains('e.USUARIO_ID = u.ID') -and $query.Contains('p.USUARIO_ID = u.ID')) 'Separate profile IDs and user IDs retained'
$allowedJava = QuotedNames (([regex]::Match($integration, '(?s)ALLOWED = Set.of\((.*?)\);').Groups[1].Value).Replace('"', "'"))
$deniedJava = QuotedNames (([regex]::Match($integration, '(?s)DENIED = List.of\((.*?)\);').Groups[1].Value).Replace('"', "'"))
$sourceTables = @(Import-Csv -Encoding UTF8 -LiteralPath (Join-Path $root 'database/oracle/source/estructura_supabase_completa.csv'))
$expectedDenied = @($sourceTables | ForEach-Object { $_.table_name.ToUpperInvariant() } | Sort-Object)
Require (($allowedJava -join ',') -ceq ($expected -join ',')) 'Live audit allowlist matches grants'
Require ($deniedJava.Count -eq 38 -and ($deniedJava -join ',') -ceq ($expectedDenied -join ',')) 'Live audit denies all 38 base tables'
foreach ($contract in $contracts) {
    $sourceTable = @($sourceTables | Where-Object { $_.table_name.ToUpperInvariant() -ceq $contract.Base })
    Require ($sourceTable.Count -eq 1) ('Existing source table: ' + $contract.Base)
    $baseColumns = @(($sourceTable[0].detalle_columnas | ConvertFrom-Json) | ForEach-Object { $_.columna.ToUpperInvariant() })
    Require (@($contract.Columns | Where-Object { $_ -notin $baseColumns }).Count -eq 0) ('Projection columns exist: ' + $contract.View)
    $liveAssertion = [regex]::Match($integration, ('assertRestrictedView\(connection, "' + $contract.View + '", List.of\(([^)]+)\),\s*List.of\(([^)]+)\)\);'))
    $liveColumns = @([regex]::Matches($liveAssertion.Groups[1].Value, '"([A-Z_]+)"') | ForEach-Object { $_.Groups[1].Value })
    Require ($liveAssertion.Success -and ($liveColumns -join ',') -ceq ($contract.Columns -join ',')) ('Live exact columns/order: ' + $contract.View)
    $forbiddenColumns = QuotedNames ($liveAssertion.Groups[2].Value.Replace('"', "'"))
    $expectedForbidden = @($baseColumns | Where-Object { $_ -notin $contract.Columns } | Sort-Object)
    # The user view checks PASSWORD_HASH explicitly; exact-column validation excludes all its other fields too.
    if ($contract.Base -eq 'USUARIOS') { $expectedForbidden = @('PASSWORD_HASH') }
    Require (($forbiddenColumns -join ',') -ceq ($expectedForbidden -join ',')) ('Live hidden-column denials: ' + $contract.View)
}
Require ($integration.Contains('FROM MONITOR_IA_V2.V_CURSOS_LECTURA ORDER BY ID FETCH FIRST 1 ROWS ONLY')) 'Empty course diagnostic also uses restricted view'
Require ($integration.Contains('904, error.getErrorCode()') -and $integration.Contains('"TELEFONO"') -and $integration.Contains('"PASSWORD_HASH"')) 'Hidden columns rejected by Oracle without data reads'
Require ($integration.Contains('@EnabledIfEnvironmentVariable(named = "ORACLE_RUN_READ_ONLY_CHECKS", matches = "true")')) 'Live Oracle test remains explicitly opt-in'
Write-Output "$checks course-access security checks passed. Static analysis only; Oracle not contacted."
