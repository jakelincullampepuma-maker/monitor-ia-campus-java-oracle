param([Parameter(Mandatory=$true)][string]$JavaHome)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
foreach($item in @(Get-ChildItem Env:|Where-Object { $_.Name -match '^(ORACLE_|SPRING_|CAMPUS_|LOADER_)' -or $_.Name -in @('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS') })) {
    [Environment]::SetEnvironmentVariable($item.Name,$null,'Process')
}
$jar=Join-Path $repo 'web/target/campus-web-0.1.0-SNAPSHOT.jar'
$tests=Join-Path $repo 'web/target/test-classes'
if(-not(Test-Path (Join-Path $tests 'pe/monitorcampus/web/api/DemoWebApplication.class'))){throw 'Test application must be compiled first'}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive=[IO.Compression.ZipFile]::OpenRead($jar)
try {
    if(@($archive.Entries|Where-Object { $_.FullName -match 'BOOT-INF/classes/.*/Demo(WebApplication|AcademicServer)' }).Count -gt 0){throw 'Test server leaked into production jar'}
    if($null -eq $archive.GetEntry('org/springframework/boot/loader/launch/PropertiesLauncher.class')){throw 'Boot test launcher unavailable'}
}finally{$archive.Dispose()}
$listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0);$listener.Start();$port=$listener.LocalEndpoint.Port;$listener.Stop()
$logs=Join-Path $repo '.runtime/integration-validation';New-Item -ItemType Directory -Force $logs|Out-Null
$started=[DateTimeOffset]::Now
@{completed=$false;started=$started.ToString('o');oracleInvoked=$false}|ConvertTo-Json|Set-Content -Encoding UTF8 (Join-Path $logs 'web-demo.json')
$process=$null;$http=$null
try {
    $process=Start-Process -FilePath (Join-Path $JavaHome 'bin/java.exe') -ArgumentList @(
        ('-Dloader.path='+$tests),'-Dloader.main=pe.monitorcampus.web.api.DemoWebApplication','-cp',$jar,
        'org.springframework.boot.loader.launch.PropertiesLauncher',('--server.port='+$port),'--server.address=127.0.0.1'
    ) -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $logs 'web-demo.log') -RedirectStandardError (Join-Path $logs 'web-demo.stderr.log')
    Add-Type -AssemblyName System.Net.Http
    $http=[Net.Http.HttpClient]::new();$http.Timeout=[TimeSpan]::FromSeconds(3)
    $ready=$false
    for($i=0;$i -lt 60;$i++){
        if($process.HasExited){throw 'Test-only Vaadin app stopped before readiness'}
        try{
            $response=$http.GetAsync(('http://127.0.0.1:'+$port+'/demo-academico')).GetAwaiter().GetResult()
            if([int]$response.StatusCode -eq 200){$ready=$true;break}
        }catch{}
        Start-Sleep -Milliseconds 500
    }
    if(-not $ready){throw 'Test-only Vaadin route did not start'}
    $flow=$http.GetAsync(('http://127.0.0.1:'+$port+'/vaadinServlet/')).GetAwaiter().GetResult()
    if(-not (Get-Content -Raw (Join-Path $logs 'web-demo.log')).Contains('CAMPUS_DEMO_ROUTE_REGISTERED')){throw 'DEMO Flow route registration not confirmed'}
    $result=@{completed=$true;started=$started.ToString('o');demoRoute=200;flowRouteRegistered=$true;testClasspathOnly=$true;productionJarContainsDemo=$false;oracleInvoked=$false;visualBrowserChecked=$false}
    Write-Output 'Vaadin DEMO de test iniciado en loopback: /demo-academico=200; clases DEMO ausentes del JAR productivo.'
}finally{
    if($http){$http.Dispose()}
    if($process -and -not $process.HasExited){Stop-Process -Id $process.Id -Force;$process.WaitForExit()}
}
$result.processStopped=$process.HasExited
$result.ended=[DateTimeOffset]::Now.ToString('o')
if(-not $result.processStopped){throw 'Test application was not stopped'}
$result|ConvertTo-Json|Set-Content -Encoding UTF8 (Join-Path $logs 'web-demo.json')
