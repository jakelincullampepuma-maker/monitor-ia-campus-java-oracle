param([Parameter(Mandatory=$true)][string]$JavaHome)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
foreach($item in @(Get-ChildItem Env:|Where-Object { $_.Name -match '^(ORACLE_|SPRING_|CAMPUS_)' -or $_.Name -in @('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS') })) {
    [Environment]::SetEnvironmentVariable($item.Name,$null,'Process')
}
$java=Join-Path $JavaHome 'bin/java.exe'
$env:JAVA_HOME=$JavaHome
$jar=Join-Path $repo 'backend/target/campus-backend-0.1.0-SNAPSHOT.jar'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive=[IO.Compression.ZipFile]::OpenRead($jar)
try {
    if(@($archive.Entries | Where-Object { $_.FullName -match 'BOOT-INF/lib/(campus-ml|campus-dl|onnxruntime|vosk|pytorch)' }).Count -gt 0) {
        throw 'Unexpected model runtime in academic backend'
    }
} finally { $archive.Dispose() }
$logs=Join-Path $repo '.runtime/integration-validation'
New-Item -ItemType Directory -Force $logs|Out-Null
$listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
$listener.Start();$port=$listener.LocalEndpoint.Port;$listener.Stop()
$process=$null
try {
    $process=Start-Process -FilePath $java -ArgumentList @('-jar',$jar,'--spring.profiles.active=preparation','--spring.sql.init.mode=never','--server.address=127.0.0.1',('--server.port='+$port)) -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logs 'backend-start.log') -RedirectStandardError (Join-Path $logs 'backend-start.stderr.log')
    Add-Type -AssemblyName System.Net.Http
    $http=[Net.Http.HttpClient]::new();$http.Timeout=[TimeSpan]::FromSeconds(2)
    $status=$null
    for($i=0;$i -lt 60;$i++) {
        if($process.HasExited){throw 'Backend stopped before readiness'}
        try {
            $response=$http.GetAsync(('http://127.0.0.1:'+$port+'/api/v1/status')).GetAwaiter().GetResult()
            if([int]$response.StatusCode -eq 200){$status=$response.Content.ReadAsStringAsync().GetAwaiter().GetResult()|ConvertFrom-Json;break}
        }catch{}
        Start-Sleep -Milliseconds 500
    }
    if($null -eq $status -or $status.stage -ne 'PREPARATION' -or $status.academicEnabled -or $status.modelsEnabled -or $status.biometricsEnabled){throw 'Unexpected enabled service'}
    $courses=$http.GetAsync(('http://127.0.0.1:'+$port+'/api/v1/me/cursos')).GetAwaiter().GetResult()
    $body=[Net.Http.StringContent]::new('{}',[Text.Encoding]::UTF8,'application/json')
    $login=$http.PostAsync(('http://127.0.0.1:'+$port+'/api/v1/auth/login'),$body).GetAwaiter().GetResult()
    if([int]$courses.StatusCode -notin @(401,403) -or [int]$login.StatusCode -notin @(401,403)){throw 'Academic route unexpectedly open'}
    $result=@{status=200;login=[int]$login.StatusCode;courses=[int]$courses.StatusCode;modelsLoaded=$false;oracleInvoked=$false}
    Write-Output ('Backend jar iniciado: status=200, login='+[int]$login.StatusCode+', cursos='+[int]$courses.StatusCode+'; sin ML/DL nativo ni JDBC.')
} finally {
    if($http){$http.Dispose()}
    if($process -and -not $process.HasExited){Stop-Process -Id $process.Id -Force;$process.WaitForExit()}
}
$result.processStopped=$process.HasExited
if(-not $result.processStopped){throw 'Backend process was not stopped'}
$result|ConvertTo-Json|Set-Content -Encoding UTF8 (Join-Path $logs 'backend-start.json')
