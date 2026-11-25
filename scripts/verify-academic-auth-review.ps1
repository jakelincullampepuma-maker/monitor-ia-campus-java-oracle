$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$reviewDir = Join-Path $repo 'database/oracle/proposals/academic-auth-v1'
$checks = 0
function Require([bool]$condition, [string]$message) {
    if (-not $condition) { throw $message }
    $script:checks++
}
function Read-Json([string]$relative) {
    Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $repo $relative) | ConvertFrom-Json
}
function Sql-Text([string]$name) {
    $text = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $reviewDir $name)
    [regex]::Replace($text, '(?m)^\s*--[^\r\n]*', '')
}

$sqlFiles = @(Get-ChildItem -LiteralPath $reviewDir -Filter '*.review.sql' -File)
Require ($sqlFiles.Count -eq 4) 'Exactly four review-only SQL designs'
foreach ($file in $sqlFiles) {
    $code = Sql-Text $file.Name
    $barrier = [regex]::Match($code, '(?m)^EXIT FAILURE ROLLBACK\s*$')
    Require ($barrier.Success) 'Every SQL design stops before its body in SQLPlus/SQLcl'
    $firstBody = [regex]::Match($code, '(?im)^\s*(DECLARE|SELECT|CREATE|ALTER|GRANT|REVOKE|DROP)\b')
    Require ($firstBody.Success -and $barrier.Index -lt $firstBody.Index) 'Barrier precedes every SQL body'
    Require ($code -notmatch '(?im)^\s*(INSERT|UPDATE|DELETE|MERGE|TRUNCATE)\b') 'No credential data or academic DML'
    Require ($code -notmatch '(?i)\bIDENTIFIED\s+BY\b|\bACCOUNT\s+UNLOCK\b|\bWITH\s+(?:GRANT|ADMIN)\s+OPTION\b|\b(?:SELECT|CREATE|ALTER|DROP|GRANT)\s+ANY\b') 'No secret literals, unlock or delegated/admin runtime privileges'
    Require ($code -notmatch '(?im)^\s*(?:GRANT|REVOKE|ALTER USER).*\bCAMPUS_APP\b') 'Existing read account is never mutated'
    Require ($code -notmatch '(?im)^\s*ALTER\s+TABLE\s+(?:MONITOR_IA_V2\.)?USUARIOS\b') 'Existing user table is never changed'
}

$ddl = Sql-Text '010_credentials.review.sql'
Require ($ddl -match "CHAR_USED = 'C'" -and $ddl -match "CHAR_LENGTH = 50" -and $ddl -match "DATA_PRECISION = 10 AND DATA_SCALE = 0") 'Candidate ID and USERNAME types fail closed rather than assuming live compatibility'
Require ($ddl -match 'DBA_CONS_COLUMNS' -and $ddl -match "c.VALIDATED = 'VALIDATED'" -and $ddl -match 'ID > 2147483647') 'PK/uniqueness and Java/JWT range are explicit preflight requirements'
Require ($ddl -match 'CREATE USER MONITOR_AUTH_OWNER NO AUTHENTICATION') 'Credential owner has no login'
Require ($ddl -match 'CREATE USER CAMPUS_AUTH NO AUTHENTICATION ACCOUNT LOCK') 'Technical account starts unusable pending private provisioning'
Require ([regex]::Matches($ddl, '(?im)^\s*CREATE USER\b').Count -eq 2) 'Only the two reviewed accounts'
Require ([regex]::Matches($ddl, '(?im)^\s*CREATE TABLE\b').Count -eq 1) 'Only one new table in separate owner'
Require ($ddl -match 'CREATE TABLE MONITOR_AUTH_OWNER\.CREDENCIALES_ACADEMICAS') 'Credentials are owned outside the academic runtime account'
Require ($ddl -match 'PRIMARY KEY \(USUARIO_ID\)' -and $ddl -match 'REFERENCES MONITOR_IA_V2\.USUARIOS \(ID\) ENABLE VALIDATE') 'One credential per existing user, PK/FK validated'
Require ($ddl -notmatch '(?i)ON DELETE CASCADE|USUARIOS\.PASSWORD_HASH') 'No cascading user deletion or old-password fallback'
Require ($ddl -match 'PASSWORD_BCRYPT VARCHAR2\(60 BYTE\)' -and $ddl -match 'LENGTHB\(PASSWORD_BCRYPT\) = 60') 'Raw BCrypt stored in exactly bounded byte representation'
Require ($ddl.Contains('^\$2b\$(12|13|14)\$[./A-Za-z0-9]{53}$')) 'BCrypt variant and cost envelope are explicit'
Require ($ddl -match 'HABILITADA NUMBER\(1,0\) DEFAULT 0 NOT NULL') 'Provisioned rows default disabled'
Require ($ddl -match 'VERSION_CREDENCIAL NUMBER\(10,0\) DEFAULT 1 NOT NULL') 'Credential-version field exists without session rows'
Require ([regex]::Matches($ddl, '(?im)^\s*CREATE VIEW\b').Count -eq 3 -and [regex]::Matches($ddl, '(?i)WITH READ ONLY').Count -eq 3) 'Three explicit read-only projections'
$grants = @([regex]::Matches($ddl, '(?ims)^\s*(GRANT\s+[^;]+);') |
    ForEach-Object { [regex]::Replace($_.Groups[1].Value.Trim(), '\s+', ' ') })
$expectedGrants = @(
    'GRANT REFERENCES ("ID") ON MONITOR_IA_V2.USUARIOS TO MONITOR_AUTH_OWNER',
    'GRANT CREATE SESSION TO CAMPUS_AUTH',
    'GRANT SELECT ON MONITOR_AUTH_OWNER.V_CREDENCIALES_LOGIN TO CAMPUS_AUTH',
    'GRANT SELECT ON MONITOR_AUTH_OWNER.V_CREDENCIALES_ESTADO TO CAMPUS_AUTH',
    'GRANT SELECT ON MONITOR_IA_V2.V_USUARIOS_AUTH TO CAMPUS_AUTH'
)
Require ($grants.Count -eq $expectedGrants.Count) 'No additional grants'
foreach ($grant in $expectedGrants) { Require ($grants -ccontains $grant) 'Runtime/owner grant exactly matches approved-review allowlist' }
$stateView = [regex]::Match($ddl, '(?is)CREATE VIEW MONITOR_AUTH_OWNER\.V_CREDENCIALES_ESTADO AS(.+?)WITH READ ONLY;').Groups[1].Value
$userView = [regex]::Match($ddl, '(?is)CREATE VIEW MONITOR_IA_V2\.V_USUARIOS_AUTH AS(.+?)WITH READ ONLY;').Groups[1].Value
Require ($stateView -notmatch '(?i)PASSWORD|HASH' -and $userView -notmatch '(?i)PASSWORD|HASH|EMAIL|NOMBRES|APELLIDOS') 'State/user projections exclude password hashes and unrelated profile data'
$lookup = Sql-Text '030_runtime_queries.review.sql'
Require ($lookup.Contains("NLSSORT(:identificador, 'NLS_SORT=BINARY')") -and $lookup -match 'FETCH FIRST 2 ROWS ONLY') 'Exact parameterized login rejects ambiguous identities'
Require ($lookup -match 'VERSION_CREDENCIAL = :verifiedCredentialVersion' -and $lookup -match 'u\.ESTADO = ''activo''') 'JWT recheck includes credential version and active academic user'
Require ($lookup -match 'c\.HABILITADA = 1' -and $lookup -match 'BLOQUEADA_HASTA <= SYSTIMESTAMP') 'Disabled/blocked credentials cannot pass state recheck'
$audit = Sql-Text '020_verify.review.sql'
$auditIdentifiers = [regex]::Replace($audit, "'(?:''|[^'])*'", "''")
Require ($auditIdentifiers -notmatch '(?i)\bPASSWORD_BCRYPT\b|\bPASSWORD_HASH\b') 'Metadata audit may name a column as a string but never select hash values'
Require ($audit -match 'DATA_LENGTH, CHAR_LENGTH, CHAR_USED, NULLABLE, COLLATION' -and $audit -match 'USERNAMES_OUTSIDE_PROPOSED_LOGIN_LENGTH') 'DBA evidence covers actual character semantics, collation and existing username length compatibility'
$rollback = Sql-Text '090_rollback.review.sql'
Require ($rollback -notmatch '(?i)\bCASCADE\b|\bPURGE\b' -and $rollback -match 'IF n <> 0 THEN') 'Rollback stops for populated credentials and avoids cascade/purge'
Require ($rollback.Contains("REFERENCED_NAME = 'V_USUARIOS_AUTH'") -and $rollback.Contains("target_key.TABLE_NAME = 'CREDENCIALES_ACADEMICAS'")) 'Rollback reviews both cross-schema view consumers and incoming foreign keys'
$installer = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $repo 'database/oracle/supabase-v2/000_install.sql')
Require ($installer -notmatch '(?i)academic-auth|credentials\.review|proposals/') 'Existing installer never includes review-only designs'

$auth = Read-Json 'api/proposals/auth-v1.openapi.json'
$login = $auth.paths.'/api/v1/auth/login'.post
Require ($auth.'x-review-required' -eq $true -and $login.'x-implementation-status' -ceq 'PROPOSED_NOT_IMPLEMENTED') 'Auth contract is review-only'
$policy = $auth.'x-jwt-policy-proposal'
Require ($policy.persistentSessions -eq $false -and $policy.refreshToken -eq $false -and $policy.credentialVersionCheckedOnEveryRequest -eq $true) 'JWT design does not invent persistent sessions or revocation by jti'
Require ($policy.algorithm -ceq 'RS256' -and $policy.minimumRsaBits -ge 3072 -and $policy.accessTokenLifetimeSeconds -eq 300 -and $policy.clockSkewSeconds -eq 0) 'Explicit proposed algorithm, lifetime and clock policy'
$request = Read-Json 'api/proposals/schemas/AcademicLoginRequestV1.schema.json'
Require ($request.allOf[0].'$ref' -ceq '../../schemas/LoginRequest.schema.json') 'Versioned request reuses the shared login fields'
$baseRequest = Read-Json 'api/schemas/LoginRequest.schema.json'
$bundled = Read-Json 'api/openapi.json'
foreach ($passwordSchema in @($baseRequest.properties.password,$bundled.components.schemas.LoginRequest.properties.password,$request.allOf[1].properties.password)) {
    Require ($passwordSchema.maxLength -eq 72 -and $passwordSchema.'x-max-utf8-bytes' -eq 72 -and $passwordSchema.'x-transformations' -ceq 'NONE') 'Every login schema declares the same UTF-8 byte ceiling and no transformations'
}
Require ($request.allOf[1].properties.password.'x-max-utf8-bytes' -eq 72 -and $request.allOf[1].properties.password.'x-transformations' -ceq 'NONE') 'BCrypt byte limit and preservation documented beyond JSON maxLength'
Require ($request.allOf[1].properties.recordarme.const -eq $false) 'No persistent remember-me promised'
$response = Read-Json 'api/proposals/schemas/AcademicTokenResponseV1.schema.json'
Require (($response.properties.PSObject.Properties.Name -join ',') -ceq 'access_token,token_type,expires_in,rol' -and $response.additionalProperties -eq $false) 'New response has no invented name or refresh credentials'
$security = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $repo 'backend/src/main/java/pe/monitorcampus/backend/SecurityConfiguration.java')
Require ($security.Contains('.anyRequest().denyAll()') -and $security -notmatch '/api/v1/auth/login') 'Production security still closes login and academic routes'
Write-Output ("$checks authentication review checks passed. SQL inspected as text only; no SQL engine, JDBC or deployment.")
