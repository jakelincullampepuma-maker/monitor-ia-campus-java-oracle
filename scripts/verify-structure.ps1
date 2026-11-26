$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$checks = [System.Collections.Generic.List[string]]::new()
function Require([bool]$condition,[string]$message) { if (-not $condition) { throw $message }; $checks.Add($message) }
$pom=[xml](Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'pom.xml'))
$modules=@($pom.project.modules.module)
Require ($modules.Count -eq 9 -and $modules -contains 'academic-client' -and $modules -notcontains 'android') 'Nine JVM modules; shared Java client; Android remains Gradle'
foreach($module in $modules) { Require (Test-Path -LiteralPath (Join-Path $root ($module+'/pom.xml'))) ('POM exists: '+$module) }
Require ($pom.project.properties.'java.version' -eq '21') 'JVM baseline Java 21'
$contracts=[xml](Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'contracts/pom.xml'))
Require ($contracts.project.properties.'maven.compiler.release' -eq '17') 'Android DTO bytecode target 17'
$spec=Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'api/openapi.json') | ConvertFrom-Json
Require ($spec.openapi -eq '3.1.0') 'OpenAPI version explicit'
$implemented=0; $proposed=0
foreach($path in $spec.paths.PSObject.Properties) {
  foreach($operation in $path.Value.PSObject.Properties) {
    if($operation.Name -in @('get','post','put','patch','delete')) {
      if($operation.Value.'x-implementation-status' -eq 'IMPLEMENTED_PREPARATION_ONLY') {$implemented++}
      elseif($operation.Value.'x-implementation-status' -eq 'PROPOSED_NOT_IMPLEMENTED') {$proposed++}
      else {throw 'Operation missing implementation status'}
    }
  }
}
Require ($implemented -eq 1 -and $proposed -eq 9) 'One implemented status route and nine proposed operations'
foreach($json in Get-ChildItem -LiteralPath (Join-Path $root 'api') -Recurse -File -Filter '*.json') { $null=Get-Content -Raw -Encoding UTF8 -LiteralPath $json.FullName | ConvertFrom-Json }
& (Join-Path $root 'scripts/verify-api-proposals.ps1')
Require ($true) 'API proposal references and disabled operation boundaries validated offline'
& (Join-Path $root 'scripts/verify-academic-auth-review.ps1')
Require ($true) 'Academic authentication SQL and contracts remain review-only'
$sql=Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $root 'database/oracle/001_initial.sql')
Require ([regex]::Matches($sql,'(?im)^\s*CREATE TABLE ').Count -eq 10) 'Oracle proposal has 10 tables (static check only)'
Require ([regex]::Matches($sql,'(?i)FOREIGN KEY').Count -eq 12) 'Oracle proposal has 12 foreign keys (static check only)'
Require ($sql.Contains('RAISE_APPLICATION_ERROR(-20090')) 'Retired prototype is blocked in script mode'
& (Join-Path $root 'database/oracle/tools/Test-SupabaseMigration.ps1')
Require ($true) 'Complete 38-table migration metadata validated offline'
& (Join-Path $root 'database/oracle/tools/Test-CourseReadSecurity.ps1')
Require ($true) 'Restricted course view and grants validated offline'
& (Join-Path $root 'database/oracle/tools/Test-PrivateAccessPolicy.ps1')
Require ($true) 'Private Tailscale access template validated offline'
Require (Test-Path -LiteralPath (Join-Path $root '.mvn/wrapper/maven-wrapper.properties')) 'Maven wrapper configuration present'
Require (Test-Path -LiteralPath (Join-Path $root 'android/gradle/wrapper/gradle-wrapper.properties')) 'Gradle wrapper configuration present'
# Prune generated directories before descending; filtering after -Recurse still
# walks every Maven/Vaadin cache and can make this source check very slow.
$excludedDirectories = @('.git','target','build','node_modules','.runtime','.gradle','.vaadin')
$directories = [System.Collections.Generic.Stack[string]]::new()
$directories.Push($root)
$files = [System.Collections.Generic.List[System.IO.FileInfo]]::new()
while ($directories.Count -gt 0) {
  foreach ($entry in Get-ChildItem -Force -LiteralPath $directories.Pop()) {
    if ($entry.PSIsContainer) {
      if ($entry.Name -notin $excludedDirectories -and -not ($entry.Attributes -band [System.IO.FileAttributes]::ReparsePoint)) {
        $directories.Push($entry.FullName)
      }
    } else { $files.Add($entry) }
  }
}
foreach($file in $files) {
  if(($file.Name -like '.env*' -and $file.Name -ne '.env.example') -or $file.Extension -in @('.pem','.key','.p12','.pfx','.pkcs12','.sso','.p8','.pk8','.pkcs8','.der','.ppk','.jks','.keystore','.dmp','.dump','.backup')) { throw 'Private file detected in project tree' }
  # Vaadin generates browser interop even for Java-only Flow views.
  # Permit only this disposable directory; handwritten TS/React is still rejected.
  $relativePath=$file.FullName.Substring($root.Length+1).Replace('\','/')
  $vaadinGenerated=$relativePath.StartsWith('web/src/main/frontend/generated/',[System.StringComparison]::Ordinal)
  if($file.Extension -in @('.py','.kt','.tsx','.ts') -and -not $vaadinGenerated) { throw 'Application source outside Java scope' }
}
Require ($true) 'No private files or Python/Kotlin/TypeScript application sources'
$output=Join-Path $root '.runtime'
New-Item -ItemType Directory -Force -Path $output | Out-Null
@{passed=$true;checks=$checks.Count;implementedOperations=$implemented;proposedOperations=$proposed;oracleExecuted=$false;gitInitialized=(Test-Path -LiteralPath (Join-Path $root '.git'));limitations='Structure checks do not compile Java or execute Oracle DDL'} | ConvertTo-Json | Set-Content -Encoding UTF8 -LiteralPath (Join-Path $output 'structure.json')
Write-Output ($checks.Count.ToString()+' structure checks passed; Oracle DDL not executed.')
