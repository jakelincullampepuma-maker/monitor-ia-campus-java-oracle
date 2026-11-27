# Integración local de los cinco módulos — 26/11/2026

Rama `integracion/i1-i3-i4-i5`, worktree `.runtime/worktrees/i1-i3-i4-i5`. Base I1 `bf8299e`; fuentes fijadas y adaptaciones explícitas en [sources.json](sources.json). No se fusionaron historiales, publicaron cambios ni modificaron ramas originales.

## Implementación y límites

| Parte | Integración realizada |
| --- | --- |
| I1 | Backend, contratos v1 y configuración Oracle preservados. Login y rutas académicas continúan denegados. Se añaden puertos internos a application; no se registran servicios experimentales al arrancar. |
| I2 `74695c1` | ML completo, documentación/evidencia y CSV/diccionario originales: 600 filas SYN, TRAIN/VALIDATION/TEST. SyntheticAcademicMlAdapter implementa SyntheticAcademicMlPort mediante AcademicMlService/TribuoAcademicMlService existentes. Entrena solo al solicitar prepareSyntheticExperiment y únicamente con el corpus sintético I2; no inventa resultados ni activa modelos. |
| I3 `6609bde` | Cinco experimentos y Swing conservados. DlLaboratoryStatusAdapter conecta el puerto interno de estados. Construcción/consulta no cargan ONNX/Vosk ni conectan Oracle. No relaciona EmoScan con asistencia. Inferencia compartida y datos reales quedan fuera de esta activación. |
| I4 `24832b0` | I1AcademicHttpClient implementa los puertos originales de autenticación, cursos y registros, incluidos destinos docentes. WebAcademicSession mantiene el token en memoria del servidor, rota sesión al autenticar y pierde credenciales al serializarse. AcademicWorkspace ofrece login, cursos/paginación, notas/asistencia propias y lecturas docentes. No tiene @Route productiva: solo se monta en la aplicación DEMO de tests. Las vistas Figma originales siguen como preview, sin autoridad académica. |
| I5 `8da815c` | RemoteCampusDataSource consume v1; CampusRepository ya no convierte fallos en mocks. Nuevas AcademicCoursesActivity/AcademicRecordsActivity leen páginas por curso sin campos inventados. Login conserva contraseña/identificador exactos y valida bytes UTF-8. JWT no viaja en Intents/archivos/logs; actividades privadas, pantalla segura y limpieza del historial al cambiar sesión. Las Activities todavía requieren compilación y ejecución con SDK. |

La biblioteca nueva `academic-client` comparte protocolo, validaciones, transporte y sesión Java 17 entre Vaadin y Android, sin Spring/Vaadin/Oracle. Android la consume por sourceSet y conserva Gradle; el reactor tiene nueve módulos JVM. No se modificaron esquemas ni DTO compartidos de I1.

**POM Vaadin resuelto:** vaadin-dev queda en development activo por defecto, siguiendo I4; production conserva prepare-frontend/build-frontend y desactiva ese perfil por la selección explícita de production. No se cambiaron versiones. Se añadió la dependencia al cliente compartido.

## Seguridad y procedencia

- Rutas canónicas: POST `/api/v1/auth/login`, GET `/api/v1/me/cursos`, registros propios `/api/v1/me/cursos/{courseId}/notas|asistencias`, docentes `/api/v1/cursos/{courseId}/estudiantes/{studentUserId}/notas|asistencias`. No hay aliases ni IDs de actor proporcionados por el cliente.
- Password 1–72 bytes UTF-8 estrictos, sin trim/normalización/truncamiento; recordarme=false. Respuesta de login exacta con access_token/token_type/expires_in/rol. Token y rol visual no sustituyen autorización del servidor.
- Curso: id/codigo/nombre/activo. Registros: id/evaluacionId/nota nullable o id/sesionId/estado. Orden/cursor/límite y publicación previos a paginar; no se inventan promedios, horarios, porcentajes ni perfil.
- HTTPS por defecto, origen raíz sin /api duplicado, sin redirects ni reenvío automático de credenciales, timeouts 5 s, respuesta limitada y JSON estricto sin duplicados. 401 limpia la sesión correspondiente, 429 conserva Retry-After, fallos/503 se muestran sanitizados. Una respuesta tardía no restaura una sesión cerrada ni un 401 antiguo invalida la nueva.
- DEMO local requiere selección expresa. El backend HTTP de tests usa `X-Campus-Test-Source: DEMO`, se rotula en las pantallas y no puede mostrarse como real. El transporte productivo rechaza esa fuente. No hay sustitución de errores/vacíos reales por datos sintéticos.
- DemoAcademicServer y DemoWebApplication están **solo en src/test**; sus tokens opacos de fixtures no son JWT ni autenticación Oracle. No están dentro del JAR productivo. El backend I1 conserva firma/estado/versión/roles preparados, aún sin abrir rutas.

## Evidencia actual

| Ejecución con Java 21 | Resultado |
| --- | --- |
| Reactor completo, revisión visual incluida | **BUILD SUCCESS**, 374 pruebas: contracts 4, academic-client 4, domain 10, application 47, oracle-adapter 40, ml 63, dl 82, backend 99, web 25. |
| Harness HTTP/JVM Android | **BUILD SUCCESS**, 35 pruebas: ocho intercambios HTTP de consumidores, 25 pruebas JVM Android originales/actualizadas mediante Vintage y dos verificaciones de recursos de red. |
| Vaadin production | **BUILD SUCCESS**; pruebas de contracts/cliente/web ya contadas arriba. No se necesitó reconstruir el bundle. |
| JAR backend iniciado en loopback | status 200; login 403; cursos 401; indicadores apagados, sin runtimes ML/DL y sin JDBC. Proceso detenido al terminar. |
| DEMO web, classpath de test | Edge/Playwright: **24 comprobaciones y 20 capturas**, 1440×1000 y 390×844; login visual, dashboards, cursos, notas, asistencia, menú móvil y consultas HTTP de estudiante/docente. Sin errores JavaScript, imágenes rotas ni overflow en los recorridos verificados. |
| Fixtures Android standalone | Arranque HTTP real en loopback, login 200, cursos paginados 200, notas/asistencia 200 y lectura cruzada 403; proceso detenido. No ejecuta Android SDK, APK ni dispositivo. |
| Gradle | AGP 8.13.2 resuelto desde repositorios oficiales, sin cambiar versiones. Configuración `help`: **BUILD SUCCESSFUL**. assembleDebug/testDebugUnitTest/lintDebug: **BUILD FAILED**, `SDK location not found`, antes de compilar. |
| Controles estáticos | API 885, SQL/auth 65, metadatos 1151, cursos/permisos 106, plantillas privadas 11 y estructura 25 aprobados. SQL inspeccionado como texto. |

**409 pruebas JUnit distintas**, cero fallos/errores/omisiones. No se suman otra vez ejecuciones parciales, production ni comprobaciones de navegador/arranque. No se ejecutaron OracleReadOnlyIT ni perfiles nativos DL/voz; no se consideran aprobados. Los tests JVM Android no validan APK, D8/desugaring, lint, Activities o dispositivo. XML y logs/JSON actuales quedan ignorados en `.runtime/integration-validation`; se retiró del conteo el XML histórico de los antiguos probes sustituidos.

La verificación ampliada del arranque DEMO detectó un registro de ruta duplicado introducido en el listener de test; se sustituyó por una comprobación del registro automático. No afectó rutas productivas. El primer wrapper del sandbox no pudo acceder a la caché; las ejecuciones finales usaron permiso de caché y dependencias públicas. No se emplearon credenciales reales.

## Reproducir

Desde este worktree, usando un JDK 21 externo:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/check-boundaries.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/verify-structure.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode reactor
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode contracts
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/verify-offline.ps1 -JavaHome C:\ruta\jdk-21 -Mode web-production
```

El runner limpia perfiles/variables privadas heredadas solo en su proceso y deshabilita JDBC. Los modos con sufijo resolve requieren permiso de red para dependencias. Las comprobaciones check-backend-start.ps1 y check-web-demo.ps1 arrancan exclusivamente en loopback y detienen los procesos.

Para revisión manual DEMO, después de compilar production y test-classes, el launcher de pruebas (no desplegarlo) es:

```powershell
& 'C:\ruta\jdk-21\bin\java.exe' '-Dloader.path=web/target/test-classes' '-Dloader.main=pe.monitorcampus.web.api.DemoWebApplication' -cp web/target/campus-web-0.1.0-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher
```

Abrir `http://127.0.0.1:8082/demo-academico`. Identificadores de fixtures: synthetic.student o synthetic.teacher; usar solo texto sintético de prueba como contraseña, nunca una clave real. El destino docente autorizado de fixture es curso 11 / estudiante 71; otros destinos se deniegan. Cerrar la JVM al terminar. El login visual original permanece deshabilitado y esta aplicación no se empaqueta ni activa en producción.

## Pendientes exactos

1. **Android/Jesús:** configurar SDK. Instalar SDK Platform 36, Build-Tools 35.0.0, Platform-Tools y Command-line Tools con Android Studio compatible; aceptar licencias personalmente. Definir ANDROID_HOME o local.properties privado. Después ejecutar assembleDebug, testDebugUnitTest y lintDebug, y probar Activities en dispositivo/emulador. [Compatibilidad oficial AGP](https://developer.android.com/build/releases/agp-8-13-0-release-notes). No se instaló SDK ni cambiaron versiones para ocultar el bloqueo.
2. **Oracle/DBA:** confirmar ID/USERNAME reales y transición de PASSWORD_HASH NOT NULL; revisar/aprobar cuentas y proyecciones auth. No se crearon CAMPUS_AUTH/MONITOR_AUTH_OWNER. CAMPUS_APP conserva sus seis SELECT; faltan vistas/SELECT aprobados para notas y asistencia. Los formatos BCrypt/72 bytes están resueltos offline, no certifican DDL ejecutado.
3. **Equipo:** aprobar publicación de notas, TARDE/TARDANZA (sin equiparar FALTA/JUSTIFICADO del prototipo), fuente única de credenciales y contratos v1. Elegir almacenamiento atómico del limitador; issuer, custodia/rotación de claves y despliegue HTTPS. No son pendientes exclusivamente del DBA.
4. **I1 después de esas decisiones:** implementar JDBC de registros con proyecciones exactas y filtro de publicación/alcance en SQL; adaptador del limitador elegido; registrar composición/filtro/rutas tras revisión. El código actual de lectura HTTP no elimina esos bloqueos.
5. **Rose/Jesús:** llevar los componentes/clientes preparados a los flujos finales una vez aprobada la identidad; mantener tokens en servidor Vaadin/memoria Android y probar expiración, 401/403/429/503, páginas y aislamiento sin mocks. El diseño Figma enriquecido sigue como preview mientras no existan datos respaldados.
6. **Jhoshef/Fabián:** revisar los puertos internos nuevos y acordar transporte/contratos experimentales antes de consumo compartido de inferencias. Modelos siguen experimentales e inactivos; ninguna predicción concede permisos o registra asistencia.

## Ventana Oracle futura — NO ejecutar ahora

Preparación local posterior: se retiró el SQL de inicialización `ALTER SESSION SET TIME_ZONE` de CAMPUS_APP sin reemplazarlo por otra mutación de zona. La mínima observa SESSIONTIMEZONE sin exigir -05:00; conserva todas las validaciones PDB/identidad/TCPS/TLS. La [política temporal](../docs/ORACLE_26AI_INTEGRACION.md#zona-horaria-sin-alter-session) limita futuras lecturas TIMESTAMP WITH LOCAL TIME ZONE. Los tres archivos Java adaptados de I1 se inventarían con sus huellas Git en sources.json; check-boundaries.ps1 sigue rechazando otras diferencias en las fronteras protegidas. No se ejecutó JDBC para esta preparación.

Validación específica del ajuste, 26/11/2026: Java 21, `mvnw.cmd -o -B -pl backend -am '-P!oracle-readonly-it,!onnx-cpu,!voice-cpu' verify`, BUILD SUCCESS. XML nuevos de Surefire: contracts 4, domain 10, application 47, oracle-adapter 41 y backend 99; total **201 pruebas offline**, cero fallos, errores u omisiones. Incluye 10 pruebas de transporte y el arranque/préstamo Hikari contra H2 en memoria, sin SQL de inicialización. Las cuatro OracleReadOnlyIT solo se compilaron. También pasaron los controles estructurales/API/SQL estáticos, fronteras y git diff --check. Esta ejecución no repite ni reemplaza la validación previa de los clientes Web/Android, ML/DL o navegador.

Las cuatro OracleReadOnlyIT existentes se conservan, incluida TLS_VERSION. Solo tras autorización específica del DBA y entrada privada nueva: confirmar conectividad/TCPS, cuenta y estado de datos, ejecutar primero la mínima y luego las cuatro, verificando XML nuevo y cero omisiones. El perfil Maven es oracle-readonly-it y el opt-in ORACLE_RUN_READ_ONLY_CHECKS=true; el runner offline nunca lo activa.

Variables CAMPUS_APP: ORACLE_JDBC_URL, ORACLE_DB_USER, ORACLE_DB_PASSWORD, ORACLE_TRUSTSTORE_PATH, ORACLE_TRUSTSTORE_PASSWORD, ORACLE_TRUSTSTORE_TYPE. DNS del certificado, TCPS, FREEPDB1 y truststore externo; sin cuentas DBA. Vistas: V_USUARIOS_CURSOS, V_ESTUDIANTES_CURSOS, V_PROFESORES_CURSOS, V_CURSOS_LECTURA, V_MATRICULAS_CURSOS, V_ASIGNACIONES_CURSOS.

Preparación auth separada y apagada: ORACLE_AUTH_JDBC_URL, ORACLE_AUTH_DB_USER, ORACLE_AUTH_DB_PASSWORD, ORACLE_AUTH_TRUSTSTORE_PATH, ORACLE_AUTH_TRUSTSTORE_PASSWORD, ORACLE_AUTH_TRUSTSTORE_TYPE. Sus proyecciones V_CREDENCIALES_LOGIN, V_CREDENCIALES_ESTADO y V_USUARIOS_AUTH son propuestas, no existencia comprobada. No reutilizar CAMPUS_APP como cuenta auth ni abrir rutas antes de ensayar estados/versiones/roles y denegaciones.

El cierre real exige Web/Android → I1 autenticado → Oracle con identidades/datos autorizados, fallos de Oracle/limitador sanitizados y aislamiento por matrícula/asignación. No se ejecutó SQL, JDBC real o migraciones en esta integración.

## Revisión visual, Android y entrega de integración

La revisión visual del 26/11 se hizo con Edge automatizado real. Se corrigió la presentación de AcademicWorkspace: tarjetas, márgenes, formulario responsive, navegación de vuelta a cursos, etiquetas de origen, estados vacíos y limpieza de controles/datos al salir. Su CSS está limitado al componente; no se alteraron vistas originales de Rose ni seguridad del backend. Continúa sin ruta productiva. [Escritorio HTTP](../docs/capturas/integracion/cursos-http-desktop.png) · [Notas HTTP móvil](../docs/capturas/integracion/notas-http-mobile.png).

**Origen de datos:** `/` es un login institucional visual deshabilitado; `/preview/...` conserva los datos sintéticos locales de Figma. Solo `/demo-academico`, registrado en la aplicación de tests, consume DemoAcademicServer por HTTP. No hay dashboard real ni conexión Oracle. La traza de prueba registra exclusivamente método/ruta/estado, nunca cuerpos ni tokens. Confirma login 401/200, cursos/notas/asistencia 200 y destino docente no autorizado 403. Las notas sin publicar del fixture no aparecen; TARDE y TARDANZA permanecen distintos.

Las **20 capturas inspeccionadas, sin datos reales ni credenciales**, se conservan en [docs/capturas/integracion](../docs/capturas/integracion/). Login visual, dashboards, cursos, notas, asistencia y menú móvil documentan el preview local; las capturas con `http` muestran el consumo de fixtures. Los resultados completos originales permanecen en `.runtime/visual-review/20261126-195920/` (ignorados), con `browser-results.json`, traza local y `cleanup.json`; los logs privados no se publican. El primer intento de captura tuvo timeout; el runner final desactiva animaciones al capturar y espera la carga de imágenes, evitando falsos errores de recursos todavía pendientes. El resultado final no tiene errores.

Repetición reproducible, tras compilar production y test-classes, con Edge/Chromium y playwright-core ya instalados fuera de las dependencias productivas:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/review-browser.ps1 -JavaHome C:\ruta\jdk-21 -PlaywrightModule C:\herramientas\playwright-core\index.mjs -BrowserPath C:\ruta\msedge.exe
powershell.exe -NoProfile -ExecutionPolicy Bypass -File integration/check-android-fixtures.ps1 -JavaHome C:\ruta\jdk-21
```

El runner inicia backend preparation y web de tests en puertos loopback libres, comprueba denegaciones productivas, crea capturas en un directorio nuevo y cierra ambas JVM en finally, incluso al fallar. El segundo comando comprueba el fixture standalone que podrá usar el emulador; [instrucciones Android](../android/README.md#ensayo-http-con-el-emulador--preparado-todavía-sin-apk). La política debug para 10.0.2.2/127.0.0.1 ya existía y se conservó; release sigue denegando HTTP. La prueba Gradle actual continúa fallando antes de compilar por ausencia de SDK.

**Git:** se conservan los checkpoints `db238c4`, `5585c14` y `9c3feef`. Los 13 archivos de la revisión visual coincidieron con su inventario SHA-256 antes de preparar esta entrega; se añadieron las 18 capturas restantes para conservar las 20. El checkpoint de cierre comprende **31 archivos**, con listas explícitas de staging: UI/CSS, fixtures solo de test, pruebas, runners, documentación y capturas. No incluye ZIP, logs, claves, truststores ni artefactos de build. Los cambios Java ya validados no se alteraron durante la preparación de publicación.

El usuario autorizó guardar el checkpoint y realizar un push normal exclusivo a `integracion/i1-i3-i4-i5`. La comprobación remota previa no encontró esa rama y confirmó las fuentes I1–I5 fijadas en sources.json. Antes del push se vuelve a comprobar la referencia de destino; un cambio ajeno debe detener el proceso. Los comandos del procedimiento autorizado son:

```powershell
git branch --show-current
git status --short
git ls-remote --heads origin refs/heads/integracion/i1-i3-i4-i5
# Tras comprobar el commit, el árbol limpio y el destino remoto:
git push -u origin HEAD:refs/heads/integracion/i1-i3-i4-i5
```

La verificación de publicación debe confirmar que el hash remoto coincide con HEAD y que el árbol queda limpio; consultar `git log -1` y el seguimiento de rama para el hash final. No se usa force ni se actualizan ramas personales/main; los módulos se importaron por archivos con procedencia, sin fusionar sus historiales. Login/rutas académicas siguen cerrados y no se ejecuta Oracle como parte de la publicación.

## Secuencia Oracle exacta para una autorización futura

1. **Jesús/DBA, CAMPUS_APP:** confirmar ventana, FREEPDB1 y listener TCPS; Tailscale/DNS/2484 estables; cuenta OPEN, seis SELECT y vistas VALID/READ ONLY con las columnas originales. Confirmar si la base sigue vacía: la tercera OracleReadOnlyIT exige ese estado y fallará si ya hay cursos; nunca borrar datos para hacerla pasar. Preparar usuarios académicos/datos únicamente tras acuerdo y autorización separados.
2. **I1, CAMPUS_APP:** cargar las seis variables ORACLE indicadas arriba mediante entrada privada nueva, Java 21 y truststore externo de CA verificada; DNS del certificado, DN matching activo, sin keyStore de cliente. No activar SQL init ni migraciones. Tras autorización específica: perfil `oracle-readonly-it`, `ORACLE_RUN_READ_ONLY_CHECKS=true`, ejecutar `OracleReadOnlyIT#springJdbcSessionUsesExpectedPdbIdentityAndTls` una sola vez. XML nuevo: 1/0/0/0. Si falla, detenerse y sanitizar causa (TCP/timeout, TLS, autenticación o aserción) sin repetir automáticamente.
3. **CAMPUS_APP, después de la mínima:** ensayar las cuatro OracleReadOnlyIT únicamente con autorización correspondiente: identidad/PDB/TLS, grants/columnas/vistas exactos, consulta vacía si sigue aplicando y denegación de tablas protegidas. XML nuevo: 4/0/0/0 y BUILD SUCCESS. Estos ensayos no validan CAMPUS_AUTH ni una sesión de alumno. Si después se autorizan nuevos grants, revisar expresamente la expectativa de seis permisos, sin relajar controles para ocultar cambios.
4. **DBA y equipo, antes de CAMPUS_AUTH:** aprobar tipos/rango de USUARIOS.ID, unicidad/comparación exacta de USERNAME, fuente única y transición de PASSWORD_HASH NOT NULL; propietarios/cuenta auth separados y proyecciones V_CREDENCIALES_LOGIN/V_CREDENCIALES_ESTADO/V_USUARIOS_AUTH. Confirmar columnas, estados/roles y permisos mínimos. BCrypt $2b$/12 y límite de 72 bytes están validados offline, no equivalen a aprobación del DDL. No se crearon cuentas ni vistas.
5. **I1, antes de activar auth:** configurar DataSource separado con ORACLE_AUTH_* y perfil opt-in `oracle-auth-preparation`; esto prepara infraestructura, **no registra el login ni un filtro productivo**. Acordar issuer HTTPS, audience monitor-campus-academic-api, lifetime 300 s, key-id y fuente privada RS256 fuera del repo; son entradas de composición explícita, no variables mágicas que abran rutas. Falta elegir/implementar el almacenamiento atómico compartido del limitador, su clave de seudonimización externa y la composición Spring Security revisada. Ningún stub de tests puede cubrir ese requisito en producción.
6. **Pruebas reales auth, después de aprobación y despliegue:** TCPS/identidad de cuenta auth; SELECT solo en proyecciones aprobadas y denegaciones; contraseña correcta/incorrecta, usuario inexistente/inactivo, bloqueo, rol, versión y cambio de credencial; JWT expirado/manipulado/algoritmo/issuer/audience erróneos; Oracle y limitador caídos con errores sanitizados. Necesitan un ensayo específico nuevo: las cuatro pruebas originales no cubren esta cuenta.
7. **Notas/asistencia:** acordar publicación/estado de notas y TARDE/TARDANZA; aprobar proyecciones y SELECT mínimos, sin asumir que existen ni ampliar CAMPUS_APP ahora. Completar adaptadores JDBC de registros según las columnas aprobadas, con alcance/publicación antes de paginar. Probar matrícula, asignación docente, permisos, nulos y datos cruzados reales. Las lecturas de autorización ya preparadas no sustituyen los repositorios de datos pendientes.
8. **Vaadin/Android reales:** aprobar contratos v1 y despliegue HTTPS; conectar los clientes a I1 real retirando explícitamente el modo de fixture, sin fallback. Habilitar rutas solo después de validar firma/estado/versión/roles por petición. Verificar que la UI real no acepte fuente DEMO, token solo en memoria, logout/expiración, 401/403/429/503, páginas y aislamiento. Android requiere primero APK/lint/dispositivo; las vistas enriquecidas Figma continúan como preview mientras no existan campos respaldados.

Comandos de referencia CAMPUS_APP, **no ejecutados y sujetos a autorización futura**. Solo en la nueva sesión privada, con Java 21 y las seis variables ya verificadas, habilitar ORACLE_RUN_READ_ONLY_CHECKS=true temporalmente:

```powershell
# Una única mínima autorizada; revisar backend/target/failsafe-reports/TEST-*.xml nuevo:
.\mvnw.cmd -o -B -pl backend -am -Poracle-readonly-it '-Dit.test=OracleReadOnlyIT#springJdbcSessionUsesExpectedPdbIdentityAndTls' verify
# Solo si la mínima pasó, el estado de datos/grants coincide y se autoriza la suite:
.\mvnw.cmd -o -B -pl backend -am -Poracle-readonly-it '-Dit.test=OracleReadOnlyIT' verify
```

Limpiar ORACLE_RUN_READ_ONLY_CHECKS y ambas contraseñas del proceso en finally, cerrar la sesión privada y conservar solo un informe sanitizado. Las contraseñas no van en argumentos Maven, scripts versionados ni capturas.

## Recuperación y Git

Respaldo privado íntegro fuera del repositorio, con inventario SHA-256, verificación de cada entrada ZIP y bundle de historia. Incluye archivos ignorados/no versionados; consultar RESTORE.txt del respaldo y restaurar solo en un directorio nuevo, excluyendo el puntero .git del ZIP. Checkpoint base local: db238c4. La entrega y su seguimiento remoto corresponden exclusivamente a esta rama de integración; consultar git log. No se fusionaron PR, se reescribieron commits ni se modificaron main/ramas personales.
