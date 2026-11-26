# Integración local I1–I3–I4–I5

Rama `integracion/i1-i3-i4-i5`, worktree `.runtime/worktrees/i1-i3-i4-i5` del repositorio principal. Base I1 `bf8299e`. Fuentes exactas en [sources.json](sources.json).

## Qué se incorporó

- I4 `24832b0`: fuentes y recursos Vaadin, tests, licencias y documentación de entrega. Login visual deshabilitado y preview opt-in sin autoridad académica.
- I3 `6609bde`: módulo DL completo y sus perfiles opcionales; sin importar POM raíz, contratos ni backend de esa rama. No se descargan modelos ni se habilitan motores.
- I5 `8da815c`: proyecto Android completo, conservando Gradle y DTO Java 17. Sin dependencias Spring en Android.
- I1: backend, contratos v1, Oracle, seguridad y ML conservados. Solo se añade LaboratoryStatusQueries a application y su adaptador/test en DL. No hay bean, endpoint ni acceso Oracle nuevo.

Son importaciones por rutas en el árbol de trabajo, no una fusión de historias. No hay commits nuevos. No ejecutar un merge automático para reemplazar estos cambios. Las ramas originales y main permanecen en sus commits.

**Conflicto pendiente:** I1 y Rose cambiaron web/pom.xml. I1 incluye vaadin-dev como dependencia opcional general; I4 lo mueve al perfil development activo por defecto. Se mantiene el POM I1 para esta compilación; no se eligió ni fusionó el POM I4. Revisar con Rose antes de una integración definitiva. No se sustituyeron contratos compartidos por las versiones antiguas de otras ramas.

## Código y pruebas añadidos

- LaboratoryStatusQueries / DlLaboratoryStatusAdapter: puerto Java interno de estados del laboratorio, sin tipos DJL, rutas, multimedia, identidad ni Oracle. No carga motores; el dueño del laboratorio controla apertura/cierre. La inferencia completa del boceto I3 sigue pendiente de contrato y revisión.
- DlLaboratoryStatusAdapterTest: verifica aislamiento, estado inicial y cierre sin activación.
- contract-tests: harness Maven independiente, sin agregar módulos al POM raíz. Compila como código **de test** las fuentes JVM puras reales seleccionadas de I4/I5 y contracts; release 17, ejecutado por JDK 21. No empaqueta Android ni sustituye Gradle/SDK.
- PublishedClientsHttpContractTest: siete pruebas contra un servidor HTTP de fixtures en 127.0.0.1, puerto efímero. No verifica credenciales ni emite JWT válidos. Prueba tipos Vaadin/páginas/nulos/estados y reproduce incompatibilidades Android de rutas, token, formato y fallback. Los casos que esperan un defecto aprobado como diagnóstico NO declaran compatible al cliente.

## Ejecución segura

Desde este worktree, con JDK 21 externo:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/check-boundaries.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode reactor
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode contracts
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode web-production
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode android
```

El runner limpia variables privadas/profiles heredados solo en su proceso, deshabilita el perfil JDBC y conserva logs ignorados en `.runtime/integration-validation`. Offline no instala dependencias/SDK ni ejecuta scripts SQL. El modo web-production construye el frontend, sin arrancarlo; Android necesita caché Gradle/AGP y SDK 36 configurados por separado. No copiar configuración privada al worktree.

## Resultados reales — 26/11/2026, America/Lima

| Validación | Resultado |
| --- | --- |
| Reactor Java 21, 10:06:17–10:09:10 | **BUILD SUCCESS**; 306 pruebas, 0 fallos, 0 errores, 0 omisiones. |
| HTTP consumidores, 10:32:35–10:33:07 | **BUILD SUCCESS**; 7 pruebas, 0 fallos, 0 errores, 0 omisiones; confirma también defectos esperados de los clientes actuales. |
| Vaadin production | **BUILD SUCCESS**, 25 pruebas de contracts/web aprobadas, ya incluidas en el reactor. prepare-frontend/build-frontend terminan; el plugin informa que no necesita reconstruir el bundle. No se realizó inspección visual ni arranque de servidor. |
| Gradle Android offline | **BUILD FAILED** antes de compilar: no puede resolver com.android.application:8.13.2 desde la caché. No se instalaron dependencias. Tampoco se detectaron ANDROID_HOME/ANDROID_SDK_ROOT, SDK en las ubicaciones convencionales ni local.properties. APK, lint y tests Android siguen pendientes; no se cuentan como aprobados. |
| Límites/procedencia | 89 archivos I4, 115 I3 y 143 I5 coinciden con sus blobs fijados. Backend/API/contracts/Oracle/ML/POM raíz y web POM siguen idénticos a I1. |
| Estructura/API/SQL textual | 885 controles API, 65 auth/review SQL, 1151 metadatos, 106 acceso a cursos, 11 plantillas privadas y 24 estructurales aprobados; ninguna ejecución SQL. |
| Higiene | git diff --check aprobado; nueve archivos propios revisados sin claves, JWT ni hashes completos. Índice vacío; no se añadieron artefactos privados al staging. |

Desglose del reactor: contracts 4, domain 10, application 47, oracle-adapter 40, ml 3, dl 82, backend 99, web 21. Total distinto **313** incluyendo el harness HTTP; no se suman nuevamente las pruebas de producción Vaadin ni ejecuciones previas. Los perfiles nativos opcionales DL/voz y OracleReadOnlyIT no se ejecutaron; no se afirma validación de motores, modelos externos, APK ni Oracle.

Evidencia reproducible: XML en target/surefire-reports de cada módulo y del harness, logs/JSON ignorados en `.runtime/integration-validation`. La primera ejecución del wrapper dentro del sandbox no pudo resolver la caché; las validaciones finales usaron el mismo wrapper con permiso para la caché, Java 21 y modo offline. La configuración real de perfiles y secretos se limpió en el proceso de verificación.

## Cambios concretos por responsable

| Responsable | Trabajo necesario |
| --- | --- |
| Rose / I4 | Resolver el POM pendiente; implementar cliente HTTP de los puertos existentes. Mapear access_token/token_type/expires_in a Access; custodiar token en servidor Vaadin y configurar sesión/cookies/CSRF. No enviar activo a registros, solo a cursos. Consumir páginas y `{detail}` sin convertir preview/roles UI en identidad. |
| Jesús / I5 | Cambiar login a /api/v1/auth/login y cursos a /api/v1/me/cursos. Quitar trim de identificador/password y validar 72 bytes UTF-8 sin transformar. Mapear respuesta de token y usarla en lugar del marcador fijo de Activities/Dashboard. Adaptar páginas, IDs numéricos, cuatro campos de curso y registros mínimos por curso. Separar demo de fallos reales, interpretar 401/403/429/503 y expiración. No inventar perfil, promedios, horarios o porcentajes. |
| Fabián / I3 | Revisar el nuevo puerto de estados y su ciclo de vida; actualizar INTEGRACION-I1.md, cuya auditoría de ramas es histórica. Aprobar firmas de inferencia y traducción de fallos antes de composición backend. Mantener rutas/pesos/transcripciones y motores opcionales dentro del laboratorio; no usar inferencias como asistencia, identidad ni diagnóstico real. |
| Jhoshef / I2 | La rama remota sigue en 477137b. Falta entrega verificable del modelo/objetivo, entradas/salidas, métricas, datos/licencias, versiones y requisitos de ejecución. TribuoCandidate sigue experimental e inactivo; no se inventa modelo ni endpoint. |
| I1 + equipo | Ratificar contratos v1 y sus diferencias con los esquemas iniciales. Elegir almacenamiento atómico del limitador e implementar su adaptador; aprobar issuer, claves externas y despliegue. Completar JDBC de notas/asistencia solo con proyecciones aprobadas. Registrar seguridad únicamente tras revisión y ensayos autorizados; no hay activación ahora. |

Contratos propuestos preservados en api/proposals: login; cursos propios; notas/asistencias propias por curso; lectura docente con courseId y studentUserId destino. En todos los casos el actor procede exclusivamente de identidad verificada del servidor. Errores `{detail}`; cursor afterId/limit con orden ID; no aliases ni campos adicionales aprobados por esta integración.

## Oracle y activación: condiciones pendientes

Solo se preserva el acceso CAMPUS_APP a las seis vistas de cursos autorizadas y sus comprobaciones estáticas. No se ejecutó SQL/JDBC ni se dio por existente ninguna cuenta/proyección nueva. Los SQL review conservan su barrera y no forman parte del arranque.

1. DBA: confirmar ID/USERNAME reales, restricciones/collation/rangos y transición de PASSWORD_HASH NOT NULL con fuente única. Equipo: resolver TARDE/TARDANZA y estados publicados de notas; Android también usa FALTA/JUSTIFICADO sin equivalencia aprobada.
2. DBA: aprobar por separado cuentas/proyecciones auth y permisos mínimos. CAMPUS_AUTH/MONITOR_AUTH_OWNER no se crean aquí; CAMPUS_APP no recibe más permisos. Faltan vistas/SELECT aprobados para registros de notas y asistencia, junto con relaciones de matrícula/asignación.
3. I1: terminar adaptadores exactos y limitador compartido elegido; revisar wiring, secretos externos, HTTPS y errores de indisponibilidad. No basta activar un perfil ni permitir /api/**.
4. Con autorización específica: probar auth por TCPS, estados/versiones/roles, bloqueo, JWT vencido/manipulado, Oracle y limitador caídos; repetir lecturas de cursos y aislamiento/paginación; después notas publicadas/asistencia con vistas autorizadas. Las cuatro JDBC históricas no acreditan estos componentes.
5. Rose/Jesús/I1: pruebas extremo a extremo con token real, sin fixtures/fallback, sesión vencida, 401/403/429/503 y datos cruzados. Compilar y probar APK con SDK/dispositivo y Vaadin con sesión real. Aprobar la apertura de cada ruta por separado; status debe conservarse.

No se publica ni activa nada con esta entrega. Los tests HTTP locales son evidencia de contrato y diagnóstico de consumidores; no equivalen a Oracle, autenticación productiva o certificación de modelos.
