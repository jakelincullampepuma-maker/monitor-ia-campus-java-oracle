$ErrorActionPreference = 'Stop'
$root = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$file = Join-Path $root 'database/oracle/network/tailscale-course-access.template.json'
$policy = Get-Content -Raw -Encoding UTF8 -LiteralPath $file | ConvertFrom-Json
$checks = 0
function Require([bool]$condition, [string]$message) {
    if (-not $condition) { throw $message }
    $script:checks++
}
$placeholder = '<IDENTIDAD_TAILSCALE_JAKELIN_PENDIENTE>'
Require (@($policy.grants).Count -eq 1) 'Exactly one proposed access grant'
Require (@($policy.grants[0].src).Count -eq 1 -and $policy.grants[0].src[0] -ceq $placeholder) 'No real or invented identity committed'
Require (@($policy.grants[0].dst).Count -eq 1 -and $policy.grants[0].dst[0] -ceq '100.127.27.32') 'Only the Oracle peer is a destination'
Require (@($policy.grants[0].ip).Count -eq 1 -and $policy.grants[0].ip[0] -ceq 'tcp:2484') 'Only the agreed TCP application port'
Require (@($policy.PSObject.Properties.Name | Where-Object { $_ -notin @('grants','tests') }).Count -eq 0) 'No SSH, routing, node attributes or extra policy sections'
Require (@($policy.grants[0].PSObject.Properties.Name | Where-Object { $_ -notin @('src','dst','ip') }).Count -eq 0) 'No additional grant capabilities'
Require (@($policy.tests).Count -eq 2) 'TCP and UDP regression test proposals included'
Require ($policy.tests[0].src -ceq $placeholder -and $policy.tests[1].src -ceq $placeholder) 'Tests use the same pending recipient identity'
Require ($policy.tests[0].proto -ceq 'tcp' -and ($policy.tests[0].accept -join ',') -ceq '100.127.27.32:2484') 'TCP positive assertion is exact'
$denied = @('100.127.27.32:22','100.127.27.32:80','100.127.27.32:443','100.127.27.32:445','100.127.27.32:1521','100.127.27.32:3389','100.127.27.32:8080','100.127.27.32:8082' | Sort-Object)
Require (($policy.tests[0].deny | Sort-Object) -join ',' -ceq ($denied -join ',')) 'Other representative TCP ports must be denied'
Require ($policy.tests[1].proto -ceq 'udp' -and ($policy.tests[1].deny -join ',') -ceq '100.127.27.32:2484') 'Oracle port is not opened over UDP'
Write-Output "$checks private-access template checks passed. JSON/intent checks only; real identity and Tailscale console validation pending."
