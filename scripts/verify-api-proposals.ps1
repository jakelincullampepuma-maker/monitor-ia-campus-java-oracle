$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$apiRoot = [IO.Path]::GetFullPath((Join-Path $repo 'api'))
$documents = @{}
$script:checks = 0

function Require([bool]$condition, [string]$message) {
    if (-not $condition) { throw $message }
    $script:checks++
}

foreach ($file in Get-ChildItem -LiteralPath $apiRoot -Recurse -File -Filter '*.json') {
    $documents[$file.FullName] = Get-Content -LiteralPath $file.FullName -Raw -Encoding UTF8 | ConvertFrom-Json
}

function Resolve-Reference([string]$reference, [string]$sourceFile) {
    Require ($reference -notmatch '^[a-zA-Z]+:') 'API references must resolve offline'
    $parts = $reference -split '#', 2
    $targetFile = $sourceFile
    if ($parts[0]) { $targetFile = [IO.Path]::GetFullPath((Join-Path (Split-Path $sourceFile -Parent) $parts[0])) }
    Require ($targetFile.StartsWith($apiRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) 'Reference must remain inside api'
    Require ($documents.ContainsKey($targetFile)) 'Referenced API file must exist'
    $target = $documents[$targetFile]
    if ($parts.Count -eq 2 -and $parts[1]) {
        Require ($parts[1].StartsWith('/')) 'Only JSON Pointer fragments are supported'
        foreach ($escaped in $parts[1].Substring(1).Split('/')) {
            $name = $escaped.Replace('~1', '/').Replace('~0', '~')
            if ($target -is [array]) {
                Require ($name -match '^\d+$' -and [int]$name -lt $target.Count) 'Array reference must resolve'
                $target = $target[[int]$name]
            } else {
                $property = $target.PSObject.Properties[$name]
                Require ($null -ne $property) 'Object reference must resolve'
                $target = $property.Value
            }
        }
    }
    return $target
}

function Visit-References($node, [string]$sourceFile) {
    if ($null -eq $node) { return }
    if ($node -is [pscustomobject]) {
        foreach ($property in $node.PSObject.Properties) {
            if ($property.Name -eq '$ref') { $null = Resolve-Reference $property.Value $sourceFile }
            else { Visit-References $property.Value $sourceFile }
        }
    } elseif ($node -is [array]) {
        foreach ($element in $node) { Visit-References $element $sourceFile }
    }
}

foreach ($entry in $documents.GetEnumerator()) { Visit-References $entry.Value $entry.Key }
$operationIds = @{}
$operations = 0
$loginOperations = 0
foreach ($file in Get-ChildItem -LiteralPath (Join-Path $apiRoot 'proposals') -Filter '*.openapi.json') {
    $spec = $documents[$file.FullName]
    Require ($spec.openapi -eq '3.1.0') 'Proposal must use OpenAPI 3.1'
    foreach ($path in $spec.paths.PSObject.Properties) {
        foreach ($verb in $path.Value.PSObject.Properties) {
            $isLogin = $file.Name -ceq 'auth-v1.openapi.json' -and $path.Name -ceq '/api/v1/auth/login' -and $verb.Name -ceq 'post'
            Require ($verb.Name -eq 'get' -or $isLogin) 'Only academic reads and the exact proposed login POST are allowed'
            $operation = $verb.Value
            Require ($operation.'x-implementation-status' -in @('OFFLINE_PREPARATION_DISABLED','PROPOSED_NOT_IMPLEMENTED')) 'Academic operations must remain explicitly disabled'
            Require (-not $operationIds.ContainsKey($operation.operationId)) 'Operation IDs must be unique'
            $operationIds[$operation.operationId] = $true
            if ($isLogin) {
                Require ($operation.'x-implementation-status' -ceq 'PROPOSED_NOT_IMPLEMENTED') 'Login must not claim implementation'
                Require ($operation.security.Count -eq 0) 'Login does not require a preexisting bearer token'
                Require ($operation.'x-database-writes' -eq $false) 'Proposed login may not write Oracle'
                Require ($operation.requestBody.required -eq $true) 'Login requires an explicit JSON body'
                Require ($operation.requestBody.content.PSObject.Properties.Name.Count -eq 1 -and $null -ne $operation.requestBody.content.PSObject.Properties['application/json']) 'Login accepts JSON only'
                Require (-not $operation.PSObject.Properties['parameters'] -or @($operation.parameters).Count -eq 0) 'Login may not accept actor IDs via URL/header parameters'
                foreach ($status in @('200','400','401','413','415','429','500','503')) {
                    Require ($null -ne $operation.responses.PSObject.Properties[$status]) 'Login response/error statuses must be complete'
                }
                $loginOperations++
                $operations++
                continue
            }
            Require (-not $operation.PSObject.Properties['requestBody']) 'No academic GET body may establish identity'
            Require ($operation.security.Count -eq 1 -and $null -ne $operation.security[0].PSObject.Properties['bearerAuth']) 'Future identity requirement must be explicit'
            $parameters = @(foreach ($parameter in $operation.parameters) {
                if ($parameter.PSObject.Properties['$ref']) { Resolve-Reference $parameter.'$ref' $file.FullName }
                else { $parameter }
            })
            foreach ($parameter in $parameters) {
                if ($parameter.in -eq 'query') {
                    Require ($parameter.name -in @('afterId','limit','activo')) 'No query parameter may supply actor identity or role'
                } elseif ($parameter.in -eq 'path') {
                    Require ($parameter.required -and $path.Name.Contains('{' + $parameter.name + '}')) 'Path target must be explicitly declared and required'
                } else { throw 'No identity header/cookie parameters are allowed in proposals' }
            }
            foreach ($target in [regex]::Matches($path.Name, '\{([^}]+)\}')) {
                Require (@($parameters | Where-Object { $_.in -eq 'path' -and $_.name -eq $target.Groups[1].Value }).Count -eq 1) 'Every path target needs exactly one parameter'
            }
            foreach ($status in @('200','400','401','403','500','503')) {
                Require ($null -ne $operation.responses.PSObject.Properties[$status]) 'Response/error statuses must be complete'
            }
            $operations++
        }
    }
}
Require ($operations -eq 6 -and $loginOperations -eq 1) 'Exactly one proposed login POST and five academic GET operations are expected'
$records = $documents[[IO.Path]::GetFullPath((Join-Path $apiRoot 'proposals/academic-records-v1.openapi.json'))]
$recordEntryPoints = @{
    '/api/v1/me/cursos/{courseId}/notas' = 'ReadGrades.readOwn'
    '/api/v1/me/cursos/{courseId}/asistencias' = 'ReadAttendance.readOwn'
    '/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas' = 'ReadGrades.readAssignedStudent'
    '/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/asistencias' = 'ReadAttendance.readAssignedStudent'
}
foreach ($entry in $recordEntryPoints.GetEnumerator()) {
    Require ($records.paths.PSObject.Properties[$entry.Key].Value.get.'x-internal-use-case' -ceq $entry.Value) 'Proposed record routes must use the role-specific application entry point'
}
Require (($records.components.schemas.GradeSummaryV1.properties.PSObject.Properties.Name -join ',') -eq 'id,evaluacionId,nota') 'Grade response must omit internal actor/student/course metadata'
Require (($records.components.schemas.AttendanceSummaryV1.properties.PSObject.Properties.Name -join ',') -eq 'id,sesionId,estado') 'Attendance response must omit identity and biometric metadata'
Require ($records.components.schemas.GradeSummaryV1.properties.nota.type -contains 'null') 'Pending grade must remain nullable'
Require (($records.components.schemas.AttendanceSummaryV1.properties.estado.enum -join ',') -eq 'PRESENTE,TARDANZA,AUSENTE,TARDE') 'Attendance states must preserve the local schema values'
Write-Output ("$script:checks API proposal checks passed; 1 proposed login POST and 5 disabled/proposed GET operations. Syntax/references/boundaries only; no endpoints or Oracle calls.")
