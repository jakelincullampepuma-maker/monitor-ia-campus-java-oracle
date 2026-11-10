# Android Java — I5
Fuentes de aplicación en Java, sin Kotlin ni Compose. JDK 21 para Gradle,
AGP 8.13.2 / Gradle 8.13 / SDK 36 / minSdk 26. Bytecode Java 17 para Android.
Los DTO iniciales se comparten por sourceSet con `contracts/`, sin dependencias
Spring/Vaadin/Oracle. No se comparte bytecode JVM 21 con ART.

Importar esta carpeta en Android Studio compatible con AGP 8.13.2. Instalar SDK
mediante Android Studio y configurar local.properties localmente, nunca en Git.
`gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
Solo hay una pantalla de preparación y un cliente de estado sin autenticación.
No hay pantallas funcionales de login, cursos, notas ni chatbot todavía.
Se usa HttpURLConnection y Gson en Java; Retrofit puede revisarse después sin
cambiar los contratos. No copiar código Kotlin del repositorio anterior.

Backend emulador: http://10.0.2.2:8080/. Dispositivo USB: adb reverse tcp:8080
tcp:8080 y origen local 127.0.0.1 configurado solo para debug. HTTP restringido
al desarrollo; release conserva HTTPS y una URL example.invalid no operativa.
No se relaja TLS. Sin permisos de cámara/micrófono ni SDK Oracle en el cliente.
APK, emulador y hardware siguen pendientes de validación real.

## Estado de comprobación y requisitos pendientes (2026-11-10)

`gradlew.bat --no-daemon --version` aprobó con Gradle 8.13 y Microsoft JDK 21.
No se ejecutaron `assembleDebug`, `testDebugUnitTest` ni `lintDebug`: no hay SDK
en las ubicaciones revisadas, ANDROID_HOME/ANDROID_SDK_ROOT están sin definir
y no existe local.properties. Los cuatro casos JUnit Android están pendientes;
no se registran como aprobados ni omitidos.

Después de instalar Android Studio/SDK con autorización, seleccionar JDK 21
como Gradle JDK e instalar Android SDK Platform 36 y Build Tools 35.0.0 mediante
SDK Manager (aceptar sus licencias). Definir ANDROID_HOME en esa terminal o
crear local.properties privado apuntando al SDK. Desde la carpeta android:

```powershell
$env:JAVA_HOME = 'C:\ruta\al\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:ANDROID_HOME = 'C:\ruta\al\Android\Sdk'
.\gradlew.bat --no-daemon --version
.\gradlew.bat --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Este comando necesita red para resolver AGP/dependencias al primer uso. Emulador,
dispositivo físico y pruebas de usuario se validan por separado. No cambiar las
versiones para ocultar un SDK ausente ni conectar Oracle desde Android.
