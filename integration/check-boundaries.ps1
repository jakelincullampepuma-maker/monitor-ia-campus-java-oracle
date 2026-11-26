$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$manifest = Get-Content -Raw -Encoding UTF8 (Join-Path $PSScriptRoot 'sources.json') | ConvertFrom-Json
Push-Location $repo
try {
    foreach ($import in $manifest.imports) {
        $rows = @(git.exe ls-tree -r $import.commit -- @($import.paths))
        if ($LASTEXITCODE -ne 0 -or $rows.Count -eq 0) { throw 'No se puede comprobar la fuente importada' }
        $paths = @(); $expected = @()
        foreach ($row in $rows) {
            $parts = $row -split "`t",2
            $expected += ($parts[0] -split ' ')[2]
            $paths += $parts[1]
        }
        $actual = @($paths | git.exe hash-object --stdin-paths)
        if ($LASTEXITCODE -ne 0 -or $actual.Count -ne $expected.Count) { throw 'No se pudo verificar el inventario' }
        for ($i=0; $i -lt $expected.Count; $i++) {
            if ($actual[$i] -ne $expected[$i]) { throw ('Cambió un archivo importado: ' + $paths[$i]) }
        }
        Write-Output ($import.branch + ': ' + $paths.Count + ' archivos coinciden con el commit fijado')
    }
    git.exe diff --quiet $manifest.base.commit -- backend api contracts database oracle-adapter domain ml pom.xml web/pom.xml
    if ($LASTEXITCODE -ne 0) { throw 'Cambió una frontera protegida de I1' }
    if (@(git.exe ls-files --others --exclude-standard -- database).Count -gt 0) { throw 'SQL adicional no revisado' }
    [xml]$pom = Get-Content -Raw (Join-Path $repo 'pom.xml')
    if (@($pom.project.modules.module).Count -ne 8 -or @($pom.project.modules.module) -contains 'android') {
        throw 'Android debe conservar su construcción Gradle separada'
    }
    $security = Get-Content -Raw (Join-Path $repo 'backend/src/main/java/pe/monitorcampus/backend/SecurityConfiguration.java')
    if (-not $security.Contains('.anyRequest().denyAll()')) { throw 'Seguridad académica inesperada' }
    $productionDependencies = @(Get-ChildItem backend,application,domain,contracts,ml,dl,web -Filter pom.xml)
    foreach ($file in $productionDependencies | Where-Object { $_.Directory.Name -in @('dl','web','ml') }) {
        if ((Get-Content -Raw $file.FullName) -match '<artifactId>campus-oracle-adapter</artifactId>') {
            throw 'Dependencia Oracle inesperada en cliente/laboratorio'
        }
    }
    git.exe diff --check
    if ($LASTEXITCODE -ne 0) { throw 'Errores de whitespace' }
    Write-Output 'Fronteras I1 intactas; Android separado; seguridad cerrada; sin adaptador Oracle en web/DL/ML.'
} finally { Pop-Location }
