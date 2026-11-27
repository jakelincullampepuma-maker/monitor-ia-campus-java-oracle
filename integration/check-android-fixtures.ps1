param([Parameter(Mandatory=$true)][string]$JavaHome)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
foreach($entry in @(Get-ChildItem Env: | Where-Object { $_.Name -match '^(ORACLE_|SPRING_|CAMPUS_|LOADER_)' -or $_.Name -in @('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS') })) {
    [Environment]::SetEnvironmentVariable($entry.Name,$null,'Process')
}
$java=Join-Path $JavaHome 'bin/java.exe'
if((& $java --version | Out-String) -notmatch '^(openjdk|java) 21\.') {throw 'Java 21 required'}
$output=Join-Path $repo '.runtime/integration-validation'
New-Item -ItemType Directory -Force -Path $output|Out-Null
$listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
$listener.Start();$port=$listener.LocalEndpoint.Port;$listener.Stop()
$process=$null;$http=$null;$started=[DateTimeOffset]::Now.ToString('o');$passed=$false
@{completed=$false;started=$started;oracleInvoked=$false}|ConvertTo-Json|Set-Content -Encoding UTF8 (Join-Path $output 'android-fixtures.json')
try {
    $arguments=@(('-Dloader.path="'+(Join-Path $repo 'web/target/test-classes')+'"'),'-Dloader.main=pe.monitorcampus.web.api.DemoAcademicServer','-cp',('"'+(Join-Path $repo 'web/target/campus-web-0.1.0-SNAPSHOT.jar')+'"'),'org.springframework.boot.loader.launch.PropertiesLauncher',[string]$port)
    $process=Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $output 'android-fixtures.log') -RedirectStandardError (Join-Path $output 'android-fixtures.stderr.log')
    Add-Type -AssemblyName System.Net.Http
    $http=[Net.Http.HttpClient]::new();$http.Timeout=[TimeSpan]::FromSeconds(3)
    $origin='http://127.0.0.1:'+$port+'/'
    $ready=$false
    for($i=0;$i -lt 40;$i++) {
        if($process.HasExited){throw 'Standalone fixture server did not start'}
        try {
            $probe=$http.GetAsync($origin+'api/v1/me/cursos').GetAwaiter().GetResult()
            if([int]$probe.StatusCode -eq 401){$ready=$true;$probe.Dispose();break}
            $probe.Dispose()
        }catch{}
        Start-Sleep -Milliseconds 250
    }
    if(-not $ready){throw 'Standalone fixture endpoint unavailable'}
    $body=[Net.Http.StringContent]::new('{"identificador":"synthetic.student","password":"synthetic","recordarme":false}',[Text.Encoding]::UTF8,'application/json')
    $login=$http.PostAsync($origin+'api/v1/auth/login',$body).GetAwaiter().GetResult()
    if([int]$login.StatusCode -ne 200 -or @($login.Headers.GetValues('X-Campus-Test-Source')) -notcontains 'DEMO'){throw 'Unmarked fixture login response'}
    $access=$login.Content.ReadAsStringAsync().GetAwaiter().GetResult()|ConvertFrom-Json
    if($access.rol -ne 'estudiante' -or -not $access.access_token){throw 'Invalid fixture-only access'}
    $http.DefaultRequestHeaders.Authorization=[Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer',$access.access_token)
    $courses=$http.GetAsync($origin+'api/v1/me/cursos?limit=1&afterId=0').GetAwaiter().GetResult()
    $page=$courses.Content.ReadAsStringAsync().GetAwaiter().GetResult()|ConvertFrom-Json
    if([int]$courses.StatusCode -ne 200 -or @($page.items).Count -ne 1 -or -not $page.hasNext -or $page.nextAfterId -ne 11){throw 'Fixture course pagination failed'}
    $notes=$http.GetAsync($origin+'api/v1/me/cursos/11/notas').GetAwaiter().GetResult()
    $attendance=$http.GetAsync($origin+'api/v1/me/cursos/11/asistencias').GetAwaiter().GetResult()
    $denied=$http.GetAsync($origin+'api/v1/cursos/11/estudiantes/72/notas').GetAwaiter().GetResult()
    if([int]$notes.StatusCode -ne 200 -or [int]$attendance.StatusCode -ne 200 -or [int]$denied.StatusCode -ne 403){throw 'Fixture record routing failed'}
    $passed=$true
    Write-Output 'Servidor de fixtures independiente: login 200; cursos paginados 200; notas/asistencia 200; acceso cruzado 403. Sin APK ni Oracle.'
}finally{
    $access=$null
    if($http){$http.DefaultRequestHeaders.Authorization=$null;$http.Dispose()}
    foreach($item in @($probe,$body,$login,$courses,$notes,$attendance,$denied)){if($item){$item.Dispose()}}
    if($process -and -not $process.HasExited){Stop-Process -Id $process.Id -Force;$process.WaitForExit()}
    @{completed=$passed;started=$started;ended=[DateTimeOffset]::Now.ToString('o');testClasspathOnly=$true;processStopped=($process -and $process.HasExited);oracleInvoked=$false;apkOrDeviceTest=$false}|ConvertTo-Json|Set-Content -Encoding UTF8 (Join-Path $output 'android-fixtures.json')
}
