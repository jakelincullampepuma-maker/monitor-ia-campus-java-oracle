# Verificación local con Java 21

Fecha: 2026-11-10. La estructura nueva compila; sigue siendo una base de
preparación, no una migración funcional completa. Este informe describe las
comprobaciones locales anteriores al commit y a la publicación autorizada. No se utilizaron las pruebas del proyecto anterior como evidencia.

## Resultado del reactor Maven

`mvnw.cmd -B verify` terminó con **BUILD SUCCESS** en el padre y los ocho módulos.
Microsoft JDK 21.0.13.0.2 y Maven Wrapper 3.9.16. Perfil `preparation`, sin
credenciales Oracle, sin SQL automático ni conexiones a bases de datos.

| Módulo | Compilación/JAR | Pruebas JUnit |
|---|---|---:|
| contracts | SUCCESS; bytecode Java 17 | 2 aprobadas |
| domain | SUCCESS; bytecode Java 21 | 6 aprobadas |
| application | SUCCESS; bytecode Java 21 | sin casos preparados |
| oracle-adapter | SUCCESS; bytecode Java 21 | 3 aprobadas |
| ml | SUCCESS; bytecode Java 21 | 3 aprobadas |
| dl | SUCCESS; bytecode Java 21 | sin casos preparados |
| backend | SUCCESS; bytecode Java 21 | 4 aprobadas |
| web | SUCCESS; bytecode Java 21 | sin casos preparados |

Total: **18 ejecutadas, 18 aprobadas, 0 fallidas, 0 errores y 0 omitidas**.
Los XML Surefire de cada módulo son la evidencia. El empaquetado Vaadin repite
dos pruebas de contracts: no se cuentan como pruebas únicas adicionales.
Los tests del backend arrancan un servidor loopback con puerto aleatorio,
comprueban status, rechazo de acceso y ausencia de DataSource. Los tests de
oracle-adapter comprueban configuración de transporte; no conectan a Oracle.

## Vaadin y Android

`mvnw.cmd -B -Pproduction -pl web -am package`: **BUILD SUCCESS**, Boot 4.1.2 y
Vaadin 25.3.5. El JAR web contiene `flow-build-info.json` con productionMode=true.
Vaadin reutilizó el bundle de producción precompilado; el log dice que no hacía
falta generar uno nuevo. No se atribuye a esta ejecución un build npm/Vite
personalizado ni una revisión visual en navegador. Flow 25.3.7 es la versión
interna administrada por el BOM, no un conflicto con la plataforma 25.3.5.

`android/gradlew.bat --no-daemon --version`: **SUCCESS**, Gradle 8.13 con JDK 21.
No hay SDK Android en las rutas revisadas ni variables ANDROID_HOME /
ANDROID_SDK_ROOT ni local.properties. **APK, lint y cuatro pruebas Android:
pendientes; cero ejecutadas**, sin declararlas aprobadas ni omitidas. Instalar
SDK Platform 36 / Build Tools 35.0.0 y seleccionar JDK 21 según
[android/README.md](../android/README.md). No se instaló SDK automáticamente.

## JDK, advertencias y correcciones mínimas

JAVA_HOME persistente estaba sin definir y PATH resolvía Java 8. Se obtuvo un
JDK 21 portátil de Microsoft, se verificó su SHA-256 oficial antes de ejecutarlo
y respondieron java y javac. SHA-256 del ZIP:
`c5706a9cf482ef1a0622a86eea5b13d557b07f04554572af061e2d02b58c0f99`.
JAVA_HOME y PATH se seleccionaron solo en los procesos de revisión; no se cambió
el registro, Java del sistema ni configuración persistente. La ruta temporal
exacta está únicamente en `.runtime/java21-review/*-execution.json`, ignorado.
Para próximas sesiones usar un JDK 21 verificado en una ubicación estable.

No se necesitaron cambios Java, de dependencias o versiones. Apareció la
advertencia de Mockito por adjuntar su agente dinámicamente en JDK 21; no es
un fallo JUnit. Un primer ejecutor PowerShell interpretó stderr como excepción;
se corrigió el ejecutor temporal para respetar el código de salida nativo y el
reactor completo se repitió con salida 0. No se silenciaron advertencias ni
se omitieron pruebas. La futura configuración explícita del agente Mockito
queda como mantenimiento para versiones JVM posteriores.

Vaadin genera recursos .ts/.tsx incluso con vistas de aplicación Java. Se
añadió al .gitignore únicamente `web/src/main/frontend/generated/` y el
verificador estructural permite ese directorio generado. Continúa rechazando
fuentes Python/Kotlin/TypeScript escritas fuera de ese directorio. No se
introdujo una aplicación React ni se cambió la tecnología acordada.

## Reproducción sin credenciales

En PowerShell, desde la raíz nueva, sin activar perfil oracle ni configurar
variables privadas de base de datos; sustituir la ruta de ejemplo:

```powershell
$env:JAVA_HOME = 'C:\ruta\al\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:SPRING_PROFILES_ACTIVE = 'preparation'
java -version
javac -version
.\mvnw.cmd -version
.\scripts\verify-structure.ps1
.\mvnw.cmd -B verify
.\mvnw.cmd -B -Pproduction -pl web -am package
```

El primer uso requiere red para herramientas y dependencias HTTPS. Las
distribuciones de wrappers están fijadas con SHA-256. Registros locales
(ignorados): `.runtime/java21-review/verify.log`, `vaadin.log`, `gradle-version.log`
y metadatos de ejecución. Reportes JUnit: `*/target/surefire-reports/TEST-*.xml`.
Los JAR generados se encuentran en `*/target/`; no publicar estos registros,
cachés ni artefactos de compilación como fuentes.

## Límites y protección

Oracle DDL (10 tablas / 12 FK), TCPS, permisos efectivos y recuperación no se
ejecutaron. La compilación del adaptador no valida una base Oracle real.
Supabase y las bases anteriores no se contactaron. Solo la API de estado está
implementada; login/cursos/notas/chat continúan siendo contratos propuestos.
No se activaron modelos ni biometría y no se descargaron pesos o motores DL.
Faltan pruebas de inferencia/entrenamiento, navegador, Android real y validación
institucional. La evidencia local no acredita el CI remoto: consultar Actions
después de publicar el repositorio. Las verificaciones no modificaron el
repositorio anterior.

Los resultados agregados, revisión de integridad final y controles estáticos
se guardan en [VERIFICACION.json](VERIFICACION.json). Compatibilidad y fuentes
oficiales: [COMPATIBILIDAD.md](COMPATIBILIDAD.md).

Comprobación final: 18 controles estructurales aprobados y cero hallazgos en el
escaneo estático de archivos privados y firmas de credenciales (no es SCA/CVE
ni certificación de ausencia absoluta de secretos). La comparación de huellas
del código, índice, estado y HEAD del proyecto original coincide con el inicio.
La huella global de referencias difiere: actualmente hay una referencia interna
`refs/codex/turn-diffs/...`; main sigue en el HEAD original. El registro inicial
no guardó cada referencia por separado, por lo que no se afirma identidad de
todas las referencias internas. No se ejecutaron comandos de mutación Git.
El repositorio independiente anterior coincide en todas sus huellas, incluidas
las referencias. No se restauró ni eliminó ninguna referencia interna.


## Revalidación previa a publicación autorizada

Se repitió `verify` con Java 21: padre y ocho módulos SUCCESS, 18 JUnit
aprobadas, sin fallos, errores ni omisiones. Se repiten estructura y auditoría
sobre los archivos que se incluirán en el commit. CI queda habilitado para
push/PR/manual y conserva reportes de pruebas reales; no simula resultados.
Android local sigue pendiente por falta de SDK. Oracle real, permisos TCPS,
emulador/dispositivo y modelos continúan pendientes aunque el CI compile.
El historial nuevo tendrá un único commit raíz; no se importa el historial
del proyecto anterior. Ver README para ramas y clonación por integrante.

## Ajuste del primer CI remoto

La primera ejecución remota del commit inicial 5a34e1d aprobó Vaadin, pero
Android se detuvo durante setup-android antes de compilar o ejecutar pruebas:
`sdkmanager` no encontró el paquete `tools`, incluido por defecto en esa acción.
Se configuró explícitamente `packages: platform-tools` y se conservan SDK 36,
Build Tools 35.0.0 y Java 21. No se elimina el job Android ni se omiten pruebas.
La entrada packages está definida en el [action.yml oficial](https://github.com/android-actions/setup-android/blob/v3/action.yml).
Los textos extensos de licencias se silencian en el log, sin cambiar el flujo
de preparación del SDK. Este ajuste requiere una ejecución nueva del CI; no
se declara aprobado anticipadamente. El historial independiente conserva el
commit raíz y añade la corrección mediante avance normal, sin force push.
El resultado definitivo se consulta en Actions. Android local sigue sin SDK;
emulador/dispositivo y Oracle real continúan pendientes incluso si CI aprueba.

La segunda ejecución aprobó Maven/JUnit y Vaadin; Android completó las tareas
de APK y pruebas, pero lintDebug informó dos atributos includeSubdomains
ausentes. Se añade `false` a ambos dominios locales de debug: no se permiten
subdominios, no se amplía HTTP en release y no se suprime lint. La nueva
ejecución debe confirmar el resultado completo antes de declararlo aprobado.

El inventario SHA-256 describe los blobs canónicos de Git: texto con LF y
binarios sin transformar. Cinco archivos de herramientas/informe tenían CRLF
locales que Git normaliza al publicar; se ajustan sus hashes al contenido Git,
sin cambiar su código. No comparar hashes de archivos Windows transformados
por checkout con hashes de blobs sin aplicar esa normalización. Se comprueba
el inventario contra los blobs del índice antes del commit. No incluye su
propio hash ni cachés, credenciales o resultados de build.
