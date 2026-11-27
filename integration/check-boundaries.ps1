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
            if($parts[1] -in $manifest.adaptedPaths){continue}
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
    # Pin the three authorized I1 adaptations rather than exempting whole modules.
    $i1Changes = @(git.exe diff --name-only $manifest.base.commit -- backend api contracts database oracle-adapter domain)
    if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect protected I1 boundaries' }
    foreach ($path in $i1Changes) {
        if ($path -notin @($manifest.i1Adaptations.path)) { throw ('Unexpected I1 change: ' + $path) }
    }
    foreach ($adaptation in $manifest.i1Adaptations) {
        $actualBlob = git.exe hash-object -- $adaptation.path
        if ($LASTEXITCODE -ne 0 -or $actualBlob -ne $adaptation.blob) {
            throw ('I1 adaptation differs from the reviewed content: ' + $adaptation.path)
        }
    }
    if (@(git.exe ls-files --others --exclude-standard -- database).Count -gt 0) { throw 'SQL adicional no revisado' }
    [xml]$pom = Get-Content -Raw (Join-Path $repo 'pom.xml')
    if (@($pom.project.modules.module).Count -ne 9 -or @($pom.project.modules.module) -contains 'android' -or @($pom.project.modules.module) -notcontains 'academic-client') {
        throw 'Android debe conservar su construcción Gradle separada'
    }
    [xml]$client=Get-Content -Raw (Join-Path $repo 'academic-client/pom.xml')
    $frameworkDependencies=@($client.project.dependencies.dependency | Where-Object { $_.groupId -match 'springframework|^com\.vaadin|oracle' })
    if($client.project.properties.'maven.compiler.release' -ne '17' -or $frameworkDependencies.Count -gt 0){
        throw 'Shared Android client must remain Java 17 without framework/Oracle dependencies'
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
    Write-Output ('Adaptaciones Android declaradas: '+$manifest.adaptedPaths.Count)
    Write-Output ('Protected I1 boundaries verified; pinned adaptations: ' + @($manifest.i1Adaptations).Count)
    Write-Output 'Android separado; cliente Java 17; seguridad cerrada; sin adaptador Oracle en web/DL/ML.'
} finally { Pop-Location }
