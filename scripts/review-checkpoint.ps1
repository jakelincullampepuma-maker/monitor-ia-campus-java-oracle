# Read-only Git review. Reports categories/counts, never secret values, snippets or hashes.
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$runtime = Join-Path $repo '.runtime'
$null = New-Item -ItemType Directory -Force -Path $runtime
@{readyForReviewedCheckpoint=$false;status='IN_PROGRESS'} | ConvertTo-Json |
    Set-Content (Join-Path $runtime 'phase5-checkpoint-review.json') -Encoding UTF8
$findings = [Collections.Generic.List[object]]::new()
$textFiles = 0
$binaryFiles = 0
$privatePath = '(?i)(^|/)(\.runtime|\.tools|\.campus-private|\.secrets|\.credentials|target|build|backups|wallet[^/]*)(/|$)|\.(log|p12|pfx|pkcs12|jks|keystore|sso|pem|key|p8|pk8|pkcs8|der|ppk|dmp|dump|backup|hprof|jfr)$'
$rules = [ordered]@{
    privateKey = '-----BEGIN (?:[A-Z0-9]+ )*PRIVATE KEY-----'
    accessToken = '\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|sk-proj-[A-Za-z0-9_-]{20,}|AKIA[A-Z0-9]{16})\b'
    signedToken = '\beyJ[A-Za-z0-9_-]{12,}\.eyJ[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\b'
}
$assignmentPattern = @'
(?im)^\s*(?:\$env:|export\s+)?(?:ORACLE_DB_PASSWORD|ORACLE_TRUSTSTORE_PASSWORD|GITHUB_TOKEN|GH_TOKEN|OPENAI_API_KEY|AWS_SECRET_ACCESS_KEY)\s*=\s*["']([^"'\r\n]+)["']
'@
$unquotedAssignmentPattern = @'
(?im)^\s*(?:export\s+)?(?:ORACLE_DB_PASSWORD|ORACLE_TRUSTSTORE_PASSWORD|GITHUB_TOKEN|GH_TOKEN|OPENAI_API_KEY|AWS_SECRET_ACCESS_KEY)[ \t]*=[ \t]*([^#\s"'\r\n][^#\r\n]*)
'@

function Check-Text([string]$content, [string]$path, [string]$area) {
    if (($content -match '"kty"\s*:\s*"(RSA|EC|OKP)"' -and $content -match '"d"\s*:\s*"[A-Za-z0-9_-]{16,}"') -or
        ($content -match '"kty"\s*:\s*"oct"' -and $content -match '"k"\s*:\s*"[A-Za-z0-9_-]{16,}"')) {
        $findings.Add(@{file=$path;area=$area;rule='privateJwkMaterial'})
    }
    foreach ($rule in $rules.GetEnumerator()) {
        if ([regex]::IsMatch($content, $rule.Value)) { $findings.Add(@{file=$path;area=$area;rule=$rule.Key}) }
    }
    foreach ($match in @([regex]::Matches($content, $assignmentPattern)) + @([regex]::Matches($content, $unquotedAssignmentPattern))) {
        $value = $match.Groups[1].Value
        if ($value -notmatch '^(<[^>]+>|\$\{?[^}]*\}?|\.{3}|REPLACE_ME|CHANGE_ME)$') {
            $findings.Add(@{file=$path;area=$area;rule='literalCredentialAssignment'})
        }
    }
    # Narrow exception for the unregistered, cryptographically verified request boundary.
    # Supplement this heuristic with real JWT/HTTP and absent-bean/denyAll tests.
    $verifiedBoundary = ($path -eq 'backend/src/main/java/pe/monitorcampus/backend/security/VerifiedAcademicContextFilter.java' -and
        $content -match 'long id = authentication\.authenticate\(headers\.getFirst\(\)\.substring\(7\)\)' -and
        $content -match 'UsernamePasswordAuthenticationToken\.authenticated\(new AcademicPrincipal\(id\), null, List\.of\(\)\)' -and
        ([regex]::Matches($content,'UsernamePasswordAuthenticationToken\.authenticated')).Count -eq 1 -and
        ([regex]::Matches($content,'\.setAuthentication\s*\(')).Count -eq 1 -and
        $content -match 'finally\s*\{\s*SecurityContextHolder\.clearContext\(\)' -and
        $content -notmatch '@(Component|Bean|Configuration|RestController)\b|TestingAuthenticationToken')
    if ($path -match '/src/main/' -and -not $verifiedBoundary -and $content -match '(UsernamePasswordAuthenticationToken\.authenticated|TestingAuthenticationToken|\.setAuthentication\s*\()') {
        $findings.Add(@{file=$path;area=$area;rule='productionIdentityFixture'})
    }
}

$candidates = @(git -C $repo ls-files --cached --others --exclude-standard | Sort-Object -Unique)
if ($LASTEXITCODE -ne 0) { throw 'Cannot enumerate candidate files' }
foreach ($path in $candidates) {
    $normalized = $path.Replace('\','/')
    if ($normalized -match $privatePath -or ($normalized -match '(^|/)\.env($|\.)' -and $normalized -notmatch '(^|/)\.env\.example$')) {
        $findings.Add(@{file=$path;area='workingTree';rule='privateArtifactPath'})
    }
    $fullPath = Join-Path $repo $path
    if (-not (Test-Path -LiteralPath $fullPath -PathType Leaf)) { continue } # tracked deletion
    $bytes = [IO.File]::ReadAllBytes($fullPath)
    if ($bytes -contains [byte]0) {
        $binaryFiles++
        if ($normalized -notin @('.mvn/wrapper/maven-wrapper.jar','android/gradle/wrapper/gradle-wrapper.jar')) {
            $findings.Add(@{file=$path;area='workingTree';rule='unreviewedBinary'})
        }
        continue
    }
    $textFiles++
    Check-Text ([Text.Encoding]::UTF8.GetString($bytes)) $normalized 'workingTree'
}

$staged = @(git -C $repo diff --cached --name-only --diff-filter=ACMR)
if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect staged files' }
foreach ($path in $staged) {
    $content = @(git -C $repo show (':' + $path)) -join [Environment]::NewLine
    if ($LASTEXITCODE -ne 0) { throw 'Cannot read staged content' }
    Check-Text $content $path 'index'
}
$unmerged = @(git -C $repo ls-files --unmerged)
if ($unmerged.Count) { $findings.Add(@{area='index';rule='unresolvedMerge'}) }
$remoteSettings = @(git -C $repo config --get-regexp '^remote\..*\.url$')
if (@($remoteSettings | Where-Object { $_ -match 'https?://[^/\s]+@' }).Count) {
    $findings.Add(@{area='gitConfig';rule='remoteUserInfo'})
}
$ignoredErrors = Join-Path $runtime 'phase5-ignored-inventory.stderr.log'
$ignored = @(git -C $repo ls-files --others --ignored --exclude-standard 2> $ignoredErrors)
if ($LASTEXITCODE -ne 0) { throw 'Cannot enumerate ignored artifacts' }
if ((Get-Item -LiteralPath $ignoredErrors).Length -gt 0) {
    $findings.Add(@{area='ignoredFiles';rule='incompleteIgnoredInventory'})
}
$probePaths = @('checkpoint-probe.p12','checkpoint-probe.pem','checkpoint-probe.key','checkpoint-probe.log','.runtime/checkpoint-probe.json','.campus-private/checkpoint-probe.json','.env.checkpoint-probe')
$ignoredProbes = @(git -C $repo check-ignore -- $probePaths)
if ($ignoredProbes.Count -ne $probePaths.Count) { $findings.Add(@{area='ignoreRules';rule='privateArtifactNotIgnored'}) }
$workingDiff = @(git -C $repo diff --check)
if ($LASTEXITCODE -ne 0) { $findings.Add(@{area='workingTree';rule='diffWhitespace'}) }
$indexDiff = @(git -C $repo diff --cached --check)
if ($LASTEXITCODE -ne 0) { $findings.Add(@{area='index';rule='diffWhitespace'}) }
$summary = [ordered]@{
    candidateFiles=$candidates.Count; textFiles=$textFiles; binaryFiles=$binaryFiles
    stagedFiles=$staged.Count; ignoredFiles=$ignored.Count
    ignoredLogs=@($ignored | Where-Object { $_ -match '\.log$' }).Count
    ignoredKeyStoresAndKeys=@($ignored | Where-Object { $_ -match '\.(p12|pfx|pkcs12|jks|keystore|pem|key|sso)$' }).Count
    findings=$findings.Count
    readyForReviewedCheckpoint=($findings.Count -eq 0)
    limits='Heuristic content scan and Git/ignore review; not a historical secret audit. Ignored file contents are not published or certified secret-free.'
}
$summary | ConvertTo-Json | Set-Content (Join-Path $runtime 'phase5-checkpoint-review.json') -Encoding UTF8
ConvertTo-Json -InputObject @($findings.ToArray()) | Set-Content (Join-Path $runtime 'phase5-checkpoint-findings.json') -Encoding UTF8
if ($findings.Count) {
    throw ('Checkpoint review found ' + $findings.Count + ' items. Review local .runtime findings; no values were printed.')
}
Write-Output ('Checkpoint review passed: candidates=' + $candidates.Count + ', staged=' + $staged.Count + ', findings=0. Ignored artifacts remain local; Git was not modified.')
