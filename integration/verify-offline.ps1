param(
    [Parameter(Mandatory=$true)][string]$JavaHome,
    [ValidateSet('reactor','reactor-resolve','contracts','contracts-resolve','web-production','web-test-compile','android','android-resolve','android-config')][string]$Mode = 'reactor'
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$java = Join-Path $JavaHome 'bin/java.exe'
if (-not (Test-Path -LiteralPath $java)) { throw 'Java 21 JDK requerido' }
$version = (& $java --version | Out-String)
if ($LASTEXITCODE -ne 0 -or $version -notmatch '^(openjdk|java) 21\.') { throw 'Se requiere Java 21' }
$env:JAVA_HOME = $JavaHome
$env:Path = (Join-Path $JavaHome 'bin') + ';' + $env:Path
foreach ($item in @(Get-ChildItem Env: | Where-Object {
    $_.Name -match '^(ORACLE_|SPRING_|CAMPUS_)' -or
    $_.Name -in @('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS','MAVEN_OPTS','MAVEN_ARGS')
})) { [Environment]::SetEnvironmentVariable($item.Name,$null,'Process') }
$env:SPRING_PROFILES_ACTIVE = 'preparation'
$logs = Join-Path $repo '.runtime/integration-validation'
New-Item -ItemType Directory -Force -Path $logs | Out-Null
$log = Join-Path $logs ($Mode + '.log')
$started = [DateTimeOffset]::Now
Push-Location $repo
try {
    $ErrorActionPreference = 'Continue'
    switch ($Mode) {
        'reactor' { & .\mvnw.cmd -o -B '-P!oracle-readonly-it,!onnx-cpu,!voice-cpu' verify *> $log }
        'reactor-resolve' { & .\mvnw.cmd -B '-P!oracle-readonly-it,!onnx-cpu,!voice-cpu' verify *> $log }
        'contracts' { & .\mvnw.cmd -o -B -f integration/contract-tests/pom.xml verify *> $log }
        'contracts-resolve' { & .\mvnw.cmd -B -f integration/contract-tests/pom.xml verify *> $log }
        'web-production' { & .\mvnw.cmd -o -B -pl web -am '-Pproduction,!oracle-readonly-it' verify *> $log }
        'web-test-compile' { & .\mvnw.cmd -o -B -pl web -am '-Pproduction,!oracle-readonly-it' test-compile *> $log }
        'android' { & .\android\gradlew.bat --offline -p android :app:assembleDebug :app:testDebugUnitTest :app:lintDebug *> $log }
        'android-resolve' { & .\android\gradlew.bat --no-daemon -p android :app:assembleDebug :app:testDebugUnitTest :app:lintDebug *> $log }
        'android-config' { & .\android\gradlew.bat --offline --no-daemon -p android help *> $log }
    }
    $result = $LASTEXITCODE
} finally { Pop-Location }
@{ mode=$Mode; started=$started.ToString('o'); ended=[DateTimeOffset]::Now.ToString('o'); exitCode=$result;
   java=21; oracleInvoked=$false } | ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $logs ($Mode + '.json'))
Get-Content -LiteralPath $log | Select-String 'BUILD |Tests run:|Total time:|ERROR|SDK location|FAILURE:' |
    Select-Object -Last 18 | ForEach-Object { $_.Line.Replace($env:USERPROFILE,'<PROFILE>') }
exit $result
