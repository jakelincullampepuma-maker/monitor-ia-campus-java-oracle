[CmdletBinding()]
param(
    [string] $Config,
    [string] $JavaHome,
    [string] $MavenRepository,
    [string] $WrapperHome,
    [ValidateSet('Both','Onnx','Voice','History')]
    [string] $Mode = 'Both',
    [switch] $Offline
)
$ErrorActionPreference = 'Stop'
$previousLocation = Get-Location
$previousJavaHome = $env:JAVA_HOME
$previousPath = $env:PATH
$previousWrapper = $env:MAVEN_USER_HOME
try {
    $repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
    $wrapper = Join-Path $repo 'mvnw.cmd'
    if (-not (Test-Path -LiteralPath $wrapper -PathType Leaf)) {
        throw 'No se encontró el Maven Wrapper en la raíz del proyecto.'
    }

    $javaArgs = @()
    if ($Config) {
        $javaArgs += (Resolve-Path -LiteralPath $Config).Path
    }
    if ($MavenRepository) { $MavenRepository = (Resolve-Path -LiteralPath $MavenRepository).Path }
    if ($WrapperHome) { $env:MAVEN_USER_HOME = (Resolve-Path -LiteralPath $WrapperHome).Path }
    if ($JavaHome) { $env:JAVA_HOME = (Resolve-Path -LiteralPath $JavaHome).Path }
    if ($env:JAVA_HOME) { $env:PATH = "$(Join-Path $env:JAVA_HOME 'bin');$env:PATH" }

    $javac = Get-Command javac.exe -ErrorAction SilentlyContinue
    $java = Get-Command java.exe -ErrorAction SilentlyContinue
    if (-not ($java -and $javac)) {
        throw 'Se requiere Java y javac. Especifique un JDK 21 con -JavaHome.'
    }
    $compilerVersion = & ($javac.Source) -version
    if ($LASTEXITCODE -or $compilerVersion -notmatch '^javac 21([.\s]|$)') {
        throw 'El compilador activo no es JDK 21. Especifique -JavaHome.'
    }

    $profiles = switch ($Mode) {
        'Both' { '-Ponnx-cpu,voice-cpu' }
        'Onnx' { '-Ponnx-cpu' }
        'Voice' { '-Pvoice-cpu' }
        'History' { }
    }
    $maven = @('-B','-ntp','-pl','dl','-am')
    if ($Offline) { $maven += '-o' }
    if ($MavenRepository) { $maven += "-Dmaven.repo.local=$MavenRepository" }
    if ($profiles) { $maven += $profiles }
    $maven += @('compile','dependency:build-classpath','-Dmdep.includeScope=runtime',
                '-Dmdep.outputFile=target/lab-runtime-classpath.txt')

    Set-Location -LiteralPath $repo
    & $wrapper @maven
    if ($LASTEXITCODE) { throw "Maven no pudo compilar o construir el classpath. Código $LASTEXITCODE." }

    $runtime = (Get-Content -LiteralPath 'dl/target/lab-runtime-classpath.txt' -Raw).Trim()
    $classPath = "$(Join-Path $repo 'dl/target/classes');$runtime"
    $mainClass = 'pe.monitorcampus.dl.desktop.SwingLaboratory'
    if ($Mode -in 'Both','Voice') { $mainClass = 'pe.monitorcampus.dl.desktop.SwingVoiceLaboratory' }
    & ($java.Source) '-cp' $classPath $mainClass @javaArgs
    if ($LASTEXITCODE) { throw "El laboratorio terminó con código $LASTEXITCODE." }
}
finally {
    Set-Location -LiteralPath $previousLocation.Path
    $env:JAVA_HOME = $previousJavaHome
    $env:PATH = $previousPath
    $env:MAVEN_USER_HOME = $previousWrapper
}
