# Dependencias y límites de compatibilidad
Consulta inicial: 2026-11-09. Verificación de compilación: 2026-11-10. Versiones fijas, sin RC/SNAPSHOT de terceros.

| Componente | Versión fijada | Criterio |
|---|---|---|
| JDK servidor/herramientas | 21 | mínimo de Vaadin 25; Maven enforcer 21 |
| Spring Boot | 4.1.2 | Spring 7 / Servlet 6.1; Java 21 compatible |
| Vaadin Flow | 25.3.5 | requiere Boot 4.1+, Java 21 y Node 24 |
| Oracle JDBC ojdbc11 | 23.26.4.0.0 | proveedor certifica JDK 21; DB 19c/21c/23ai/26ai según matriz |
| Tribuo | 4.3.2 | core JVM; algoritmos/entrenamiento se agregan tras pruebas |
| DJL | 0.40.0 BOM/API | sin motores nativos ni inferencia validada |
| Maven | 3.9.16 | wrapper fijado con checksum; no Maven 4 prerelease |
| Android | AGP 8.13.2, Gradle 8.13, SDK 36 | Gradle corre en JDK 21; bytecode de app/DTO 17 |
| Gson Android | 2.13.2 | cliente Java sin Spring/Oracle y sin token predeterminado |

BOM Boot gestiona dependencias Spring; BOM Vaadin solo cliente web; BOM DJL
alinea su API. No mezclar versiones por copiar ejemplos Boot 3 / Vaadin 24.
La compatibilidad documental y la existencia del POM no sustituyen una
compilación/resolución real: consultar VERIFICACION para el resultado exacto.
Android Studio/SDK no están instalados automáticamente. Oracle real, TLS,
permisos, sintaxis ejecutada, emulador y motores DL siguen requiriendo ensayos.

## Compatibilidad comprobada localmente

Microsoft JDK 21.0.13.0.2 (java y javac) y Maven Wrapper 3.9.16 completaron
`verify` en los ocho módulos. Vaadin 25.3.5 y Boot 4.1.2 se empaquetaron con
`-Pproduction -pl web -am package`; Flow interno 25.3.7 procede del BOM y no
representa una incompatibilidad. Vaadin reutilizó su bundle de producción
precompilado: esta ejecución no demuestra un build personalizado de Vite/npm.
Node local v26.13.0 / npm 11.20.0 están disponibles; CI propone Node 24.

Gradle 8.13 arrancó con el mismo JDK 21. AGP 8.13.2 requiere Gradle 8.13,
JDK 17 o compatible y usa Build Tools 35.0.0; SDK 36 es válido. La app sigue
pendiente de compilar y ejecutar cuatro tests porque no hay Android SDK.
Los mínimos Gradle 8.14 de Boot/Vaadin no afectan a este proyecto: ambos se
construyen con Maven; el Gradle 8.13 pertenece exclusivamente a Android.

No se rebajó Java, no se cambiaron versiones acordadas ni se relajó Enforcer.
JDK 21 genera bytecode 65 para siete módulos; `contracts` mantiene bytecode 61
(Java 17) para Android. Los DTO no dependen de Spring ni de Oracle.

Fuentes primarias:
- https://docs.spring.io/spring-boot/system-requirements.html
- https://vaadin.com/docs/latest/upgrading/25-2-to-25-3
- https://www.oracle.com/database/technologies/appdev/jdbc-downloads.html
- https://developer.android.com/build/releases/about-agp
- https://developer.android.com/build/jdks
- https://docs.gradle.org/current/userguide/compatibility.html
- https://tribuo.org/learn/4.3/javadoc/
- https://docs.djl.ai/master/docs/development/dependency_management.html
- https://repo.maven.apache.org/maven2/

- https://developer.android.com/build/releases/agp-8-13-0-release-notes
- https://learn.microsoft.com/en-us/java/openjdk/download
