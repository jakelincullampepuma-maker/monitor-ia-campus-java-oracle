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
