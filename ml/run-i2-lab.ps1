param([switch]$ExportOnly)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    if (-not $env:JAVA_HOME) { throw 'Configura JAVA_HOME con JDK 21 antes de iniciar.' }
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (-not (Test-Path $java)) { throw 'JAVA_HOME no apunta a un JDK válido.' }
    & .\mvnw.cmd -B -pl ml -am install '-DskipTests'
    if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación Maven.' }
    $cpFile = Join-Path $PSScriptRoot 'target\i2-classpath.txt'
    & .\mvnw.cmd -B -pl ml dependency:build-classpath "-Dmdep.outputFile=$cpFile" '-DincludeScope=runtime'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo preparar el classpath.' }
    $cp = (Join-Path $PSScriptRoot 'target\classes') + ';' + (Get-Content $cpFile -Raw).Trim()
    $out = Join-Path $PSScriptRoot 'target\i2\lab'
    if ($ExportOnly) {
        & $java '-Djava.awt.headless=true' -cp $cp pe.monitorcampus.ml.experiment.LabReport $out
    } else {
        & $java -cp $cp pe.monitorcampus.ml.experiment.LabWindow $out
    }
    if ($LASTEXITCODE -ne 0) { throw 'Falló la ejecución del laboratorio.' }
} finally { Pop-Location }
