param(
    [Parameter(Mandatory=$true)][string]$JavaHome,
    [Parameter(Mandatory=$true)][string]$PlaywrightModule,
    [Parameter(Mandatory=$true)][string]$BrowserPath
)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$java=Join-Path $JavaHome 'bin/java.exe'
foreach($file in @($PlaywrightModule,$BrowserPath,(Join-Path $repo 'web/target/test-classes/pe/monitorcampus/web/api/DemoWebApplication.class'))){
    if(-not(Test-Path -LiteralPath $file)){throw 'Build web production/test classes and supply installed browser/playwright-core paths'}
}
foreach($entry in @(Get-ChildItem Env: | Where-Object { $_.Name -match '^(ORACLE_|SPRING_|CAMPUS_|LOADER_)' -or $_.Name -in @('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS','MAVEN_OPTS','MAVEN_ARGS') })) {
    [Environment]::SetEnvironmentVariable($entry.Name,$null,'Process')
}
if((& $java --version | Out-String) -notmatch '^(openjdk|java) 21\.') {throw 'Java 21 required'}
$out=Join-Path $repo ('.runtime/visual-review/'+[DateTime]::Now.ToString('yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Force -Path $out|Out-Null
$processes=@();$origins=@{};$http=$null;$result=1
try{
    foreach($name in @('backend','web')){
        $listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
        $listener.Start();$port=$listener.LocalEndpoint.Port;$listener.Stop()
        $origins[$name]='http://127.0.0.1:'+$port+'/'
        if($name -eq 'backend'){
            $arguments=@('-jar',('"'+(Join-Path $repo 'backend/target/campus-backend-0.1.0-SNAPSHOT.jar')+'"'),'--spring.profiles.active=preparation','--spring.sql.init.mode=never','--server.address=127.0.0.1',('--server.port='+$port))
        }else{
            $arguments=@(('-Dloader.path="'+(Join-Path $repo 'web/target/test-classes')+'"'),'-Dloader.main=pe.monitorcampus.web.api.DemoWebApplication','-Dcampus.demo.trace-paths=true','-cp',('"'+(Join-Path $repo 'web/target/campus-web-0.1.0-SNAPSHOT.jar')+'"'),'org.springframework.boot.loader.launch.PropertiesLauncher','--server.address=127.0.0.1',('--server.port='+$port),'--campus.web.preview.enabled=true')
        }
        $processes+=Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $out ($name+'.log')) -RedirectStandardError (Join-Path $out ($name+'.stderr.log'))
    }
    Add-Type -AssemblyName System.Net.Http
    $http=[Net.Http.HttpClient]::new();$http.Timeout=[TimeSpan]::FromSeconds(3)
    foreach($name in @('backend','web')){
        $ready=$false
        for($i=0;$i -lt 60;$i++){
            if(@($processes|Where-Object HasExited).Count -gt 0){throw 'A local test application stopped early'}
            try{
                $path=if($name -eq 'backend'){'api/v1/status'}else{'demo-academico'}
                $response=$http.GetAsync($origins[$name]+$path).GetAwaiter().GetResult()
                $ready=[int]$response.StatusCode -eq 200;$response.Dispose();if($ready){break}
            }catch{}
            Start-Sleep -Milliseconds 500
        }
        if(-not $ready){throw 'Local test application did not become ready'}
    }
    & node (Join-Path $PSScriptRoot 'browser-review.mjs') --web $origins.web --backend $origins.backend --playwright $PlaywrightModule --browser $BrowserPath --out $out
    $result=$LASTEXITCODE
    if($result -ne 0){throw 'Browser review failed; inspect local browser-results.json'}
    $trace=Get-Content -Raw -Encoding UTF8 (Join-Path $out 'web.log')
    foreach($expected in @('POST /api/v1/auth/login 200','GET /api/v1/me/cursos 200','GET /api/v1/me/cursos/11/notas 200','GET /api/v1/me/cursos/11/asistencias 200','GET /api/v1/cursos/11/estudiantes/72/notas 403')){
        if(-not $trace.Contains('CAMPUS_DEMO_HTTP '+$expected)){throw 'Expected fixture exchange absent from server trace'}
    }
    Write-Output ('Capturas y evidencia local: '+$out)
}finally{
    if($http){$http.Dispose()}
    foreach($process in $processes){if(-not $process.HasExited){Stop-Process -Id $process.Id -Force;$process.WaitForExit()}}
    @{processesStopped=(@($processes|Where-Object {-not $_.HasExited}).Count -eq 0);oracleInvoked=$false;ended=[DateTimeOffset]::Now.ToString('o')}|ConvertTo-Json|Set-Content -Encoding UTF8 (Join-Path $out 'cleanup.json')
}
