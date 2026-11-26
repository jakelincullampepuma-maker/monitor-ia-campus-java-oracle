param([Parameter(Mandatory=$true)][string]$Output)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$streamType = [Windows.Media.SpeechSynthesis.SpeechSynthesisStream,Windows.Media.SpeechSynthesis,ContentType=WindowsRuntime]
$synth = [Windows.Media.SpeechSynthesis.SpeechSynthesizer,Windows.Media.SpeechSynthesis,ContentType=WindowsRuntime]::new()
$asyncMethod = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetGenericArguments().Length -eq 1 -and
        $_.GetParameters().Length -eq 1
} | Select-Object -First 1
$root = (New-Item -ItemType Directory -Path $Output -Force).FullName
$wav = (New-Item -ItemType Directory -Path (Join-Path $root 'wav') -Force).FullName
$cases = @'
split,id,reference,intent,voice,rate
development,dev-cursos,mostrar mis cursos,SHOW_COURSES,Sabina,+0%
development,dev-notas,consultar mis notas,SHOW_GRADES,Sabina,+0%
development,dev-horario,ver mi horario,SHOW_SCHEDULE,Sabina,+0%
development,dev-asistencia,ver mi asistencia,SHOW_ATTENDANCE,Sabina,+0%
development,dev-recomendaciones,mostrar recomendaciones,SHOW_RECOMMENDATIONS,Sabina,+0%
development,dev-ayuda,ayuda,HELP,Sabina,+0%
test,01-cursos,mostrar mis cursos,SHOW_COURSES,Raul,-12%
test,02-cursos,ver mis cursos,SHOW_COURSES,Sabina,+13%
test,03-notas,consultar mis notas,SHOW_GRADES,Raul,+10%
test,04-notas,ver mis notas,SHOW_GRADES,Sabina,-12%
test,05-horario,ver mi horario,SHOW_SCHEDULE,Raul,-12%
test,06-horario,mostrar mi horario,SHOW_SCHEDULE,Sabina,+13%
test,07-asistencia,ver mi asistencia,SHOW_ATTENDANCE,Sabina,-12%
test,08-asistencia,mostrar mi asistencia,SHOW_ATTENDANCE,Raul,+12%
test,09-recomendaciones,mostrar recomendaciones,SHOW_RECOMMENDATIONS,Raul,-10%
test,10-recomendaciones,ver recomendaciones,SHOW_RECOMMENDATIONS,Sabina,+13%
test,11-ayuda,ayuda,HELP,Raul,+8%
test,12-ayuda,necesito ayuda,HELP,Sabina,-14%
test,13-desconocido,encender la luz,UNKNOWN,Raul,+8%
test,14-incompleto,mostrar mis,UNKNOWN,Sabina,-9%
test,15-ambiguo,ver mis cursos y ver mis notas,UNKNOWN,Raul,-8%
test,16-silencio,,UNKNOWN,silence,+0%
test,17-ruido,,UNKNOWN,noise,+0%
'@
$cases = $cases | ConvertFrom-Csv
$voices = [Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices
try {
    foreach ($sample in $cases) {
        $path = Join-Path $wav ($sample.id + '.wav')
        if ($sample.voice -in 'silence','noise') {
            $writer = New-Object IO.BinaryWriter ([IO.File]::Create($path))
            try {
                $frames = 16000
                $writer.Write([Text.Encoding]::ASCII.GetBytes('RIFF'))
                $writer.Write([int](36 + 2 * $frames))
                $writer.Write([Text.Encoding]::ASCII.GetBytes('WAVEfmt '))
                $writer.Write([int]16)
                $writer.Write([int16]1)
                $writer.Write([int16]1)
                $writer.Write([int]16000)
                $writer.Write([int]32000)
                $writer.Write([int16]2)
                $writer.Write([int16]16)
                $writer.Write([Text.Encoding]::ASCII.GetBytes('data'))
                $writer.Write([int](2 * $frames))
                $random = New-Object Random 466
                for ($i = 0; $i -lt $frames; $i++) {
                    $value = if ($sample.voice -eq 'noise') { $random.Next(-2400, 2401) } else { 0 }
                    $writer.Write([int16]$value)
                }
            } finally { $writer.Dispose() }
            continue
        }
        $voice = $voices | Where-Object { $_.Language -eq 'es-MX' -and $_.DisplayName -like "*$($sample.voice)*" } |
            Select-Object -First 1
        if (!$voice) { throw "Install the Windows es-MX voice $($sample.voice) before generating the fixtures." }
        $synth.Voice = $voice
        $phrase = [Security.SecurityElement]::Escape($sample.reference)
        $ssml = '<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xml:lang="es-MX"><prosody rate="{0}">{1}</prosody></speak>' -f $sample.rate, $phrase
        $async = $synth.SynthesizeSsmlToStreamAsync($ssml)
        $result = $asyncMethod.MakeGenericMethod($streamType).Invoke($null, @($async)).GetAwaiter().GetResult()
        try {
            $stream = [IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($result)
            try {
                $destination = [IO.File]::Create($path)
                try { $stream.CopyTo($destination) } finally { $destination.Dispose() }
            } finally { $stream.Dispose() }
        } finally { $result.Dispose() }
    }
} finally { $synth.Dispose() }
$cases | Export-Csv -LiteralPath (Join-Path $root 'referencias.csv') -NoTypeInformation -Encoding ASCII
