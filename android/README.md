# Android I5 — integración v1 en el worktree conjunto

JDK 21 para Gradle 8.13 / AGP 8.13.2, compileSdk/targetSdk 36, minSdk 26.
Fuentes Java 17 de contracts y academic-client compartidas por sourceSet; sin Spring/Vaadin/Oracle en Android.

## Flujos separados

- HTTP v1: LoginActivity → AcademicCoursesActivity → AcademicRecordsActivity. Token solo en memoria de AcademicSession, no Intent/archivo/log. Cursor por ID y cuatro campos de curso; notas nullable y estados de asistencia sin equivalencias inventadas. Los métodos docentes usan courseId y studentUserId destino y requieren autorización del servidor.
- DEMO local: elección explícita en login, desmarcada por defecto, sin credenciales precargadas. Dashboard y sus modelos enriquecidos siguen siendo prototipo sintético. Un fallo real no habilita mocks ni inventa datos.
- Servidor DEMO de tests: el header X-Campus-Test-Source identifica datos sintéticos y se muestra en las pantallas HTTP. Solo se admite en el transporte de pruebas locales explícito; release lo rechaza. No son sesiones Oracle ni JWT productivos.

La URL debug sigue siendo http://10.0.2.2:8080/; release usa un dominio example.invalid inoperativo hasta aprobar el despliegue. Usar origen raíz, sin /api añadido. HTTPS obligatorio fuera del desarrollo local, redirects desactivados, timeouts 5 s. La cadena I1 permanece cerrada: el backend real no acepta login ni lecturas académicas todavía.

## Validación y SDK

26/11/2026: Gradle resolvió AGP 8.13.2 conservando versiones. assembleDebug/testDebugUnitTest/lintDebug se detuvieron con **SDK location not found** antes de compilar. No se detectó Android Studio/SDK en las ubicaciones habituales, variables de SDK o local.properties.

Jesús debe instalar/configurar Android Studio compatible con AGP 8.13.2 y, con SDK Manager, Android SDK Platform 36, SDK Build-Tools 35.0.0, Platform-Tools y Command-line Tools. Para ejecutar la app, además un dispositivo o emulador. Seleccionar JDK 21, aceptar licencias personalmente y definir ANDROID_HOME o android/local.properties privado (sdk.dir), nunca versionado. No cambiar AGP/Gradle para ocultar la ausencia de SDK. [Compatibilidad oficial de AGP](https://developer.android.com/build/releases/agp-8-13-0-release-notes).

```powershell
# Desde android/, con Java 21 y el SDK configurados:
.\gradlew.bat --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

El harness integration/contract-tests compila únicamente fuentes JVM puras y ejecuta el intercambio HTTP y los tests JUnit de esas clases, sin SDK. Eso no equivale a APK, D8/desugaring, lint, Activities, dispositivo ni pruebas de usuario. Las Activities nuevas quedan pendientes de esa validación Android completa.

No conectar Oracle desde el dispositivo. El recorrido real depende de aprobar seguridad/SQL/contratos, activar I1 de forma revisada y validar las cuentas/vistas mediante ensayos autorizados.

## Ensayo HTTP con el emulador — preparado, todavía sin APK

El overlay `app/src/debug/res/xml/network_security_config.xml` ya permite HTTP solo para `10.0.2.2` y `127.0.0.1`; el recurso principal utilizado por release lo deniega. No fue necesario cambiar esa política. El harness comprueba ambos XML como archivos fuente; esto no sustituye la verificación del recurso combinado en un APK.

Desde la raíz del worktree, después de compilar Vaadin production y sus test-classes, iniciar el fixture independiente **solo de tests**:

```powershell
& 'C:\ruta\jdk-21\bin\java.exe' '-Dloader.path=web/target/test-classes' '-Dloader.main=pe.monitorcampus.web.api.DemoAcademicServer' -cp web/target/campus-web-0.1.0-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher 8080
```

Se escucha únicamente en `127.0.0.1:8080`; no se abre la LAN. El emulador lo alcanza por la URL debug existente `http://10.0.2.2:8080/`. No apuntar Android a la ruta Vaadin `/demo-academico` ni intentar activar el backend I1 cerrado. El fixture standalone responde a los contratos académicos, no al diagnóstico `/api/v1/status` productivo.

Con SDK y APK debug compilados: abrir LoginActivity, dejar desmarcado el modo DEMO **local**, usar `synthetic.student` o `synthetic.teacher` y exclusivamente texto sintético (por ejemplo `synthetic`). La respuesta HTTP lleva `X-Campus-Test-Source: DEMO`; las pantallas deben mostrar DEMO HTTP. `wrong` provoca 401. Verificar cursos, paginación, notas nulas, estados TARDE/TARDANZA, cierre de sesión y pérdida de red sin fallback. El destino docente de fixture es curso 11/estudiante 71; otro destino debe denegarse por el servidor. Cerrar la JVM del fixture al terminar.

Un dispositivo físico no usa `10.0.2.2`: necesita una configuración debug revisada para loopback y `adb reverse`, o HTTPS. Esa variante todavía no está configurada; no habilitar HTTP remoto de forma general.

El comando `integration/check-android-fixtures.ps1 -JavaHome C:\ruta\jdk-21` comprueba el arranque real de este servidor, login, página de cursos, notas, asistencia y denegación cruzada. Finaliza su JVM automáticamente. **No ejecuta Activities, emulador, APK, D8 ni lint**; esos ensayos siguen bloqueados por el SDK ausente.
