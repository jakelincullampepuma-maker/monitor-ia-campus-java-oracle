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
| Reactor completo | **BUILD SUCCESS**, 373 pruebas: contracts 4, academic-client 4, domain 10, application 47, oracle-adapter 40, ml 63, dl 82, backend 99, web 24. |
| Harness HTTP/JVM Android | **BUILD SUCCESS**, 33 pruebas: ocho intercambios HTTP de consumidores y 25 pruebas JVM Android originales/actualizadas mediante Vintage. |
| Vaadin production | **BUILD SUCCESS**; pruebas de contracts/cliente/web ya contadas arriba. No se necesitó reconstruir el bundle. |
| JAR backend iniciado en loopback | status 200; login 403; cursos 401; indicadores apagados, sin runtimes ML/DL y sin JDBC. Proceso detenido al terminar. |
| DEMO web, classpath de test | Comprobación de arranque y registro Flow `/demo-academico`; proceso detenido al terminar. No equivale a inspección visual o prueba de navegador. |
| Gradle | AGP 8.13.2 resuelto desde repositorios oficiales, sin cambiar versiones. Configuración `help`: **BUILD SUCCESSFUL**. assembleDebug/testDebugUnitTest/lintDebug: **BUILD FAILED**, `SDK location not found`, antes de compilar. |
| Controles estáticos | API 885, SQL/auth 65, metadatos 1151, cursos/permisos 106, plantillas privadas 11 y estructura 25 aprobados. SQL inspeccionado como texto. |

**406 pruebas JUnit distintas**, cero fallos/errores/omisiones. No se suman otra vez ejecuciones parciales o production. No se ejecutaron OracleReadOnlyIT ni perfiles nativos DL/voz; no se consideran aprobados. Los tests JVM Android no validan APK, D8/desugaring, lint, Activities o dispositivo. XML y logs/JSON actuales quedan ignorados en `.runtime/integration-validation`; se retiró del conteo el XML histórico de los antiguos probes sustituidos.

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

Las cuatro OracleReadOnlyIT existentes se conservan, incluida TLS_VERSION. Solo tras autorización específica del DBA y entrada privada nueva: confirmar conectividad/TCPS, cuenta y estado de datos, ejecutar primero la mínima y luego las cuatro, verificando XML nuevo y cero omisiones. El perfil Maven es oracle-readonly-it y el opt-in ORACLE_RUN_READ_ONLY_CHECKS=true; el runner offline nunca lo activa.

Variables CAMPUS_APP: ORACLE_JDBC_URL, ORACLE_DB_USER, ORACLE_DB_PASSWORD, ORACLE_TRUSTSTORE_PATH, ORACLE_TRUSTSTORE_PASSWORD, ORACLE_TRUSTSTORE_TYPE. DNS del certificado, TCPS, FREEPDB1 y truststore externo; sin cuentas DBA. Vistas: V_USUARIOS_CURSOS, V_ESTUDIANTES_CURSOS, V_PROFESORES_CURSOS, V_CURSOS_LECTURA, V_MATRICULAS_CURSOS, V_ASIGNACIONES_CURSOS.

Preparación auth separada y apagada: ORACLE_AUTH_JDBC_URL, ORACLE_AUTH_DB_USER, ORACLE_AUTH_DB_PASSWORD, ORACLE_AUTH_TRUSTSTORE_PATH, ORACLE_AUTH_TRUSTSTORE_PASSWORD, ORACLE_AUTH_TRUSTSTORE_TYPE. Sus proyecciones V_CREDENCIALES_LOGIN, V_CREDENCIALES_ESTADO y V_USUARIOS_AUTH son propuestas, no existencia comprobada. No reutilizar CAMPUS_APP como cuenta auth ni abrir rutas antes de ensayar estados/versiones/roles y denegaciones.

El cierre real exige Web/Android → I1 autenticado → Oracle con identidades/datos autorizados, fallos de Oracle/limitador sanitizados y aislamiento por matrícula/asignación. No se ejecutó SQL, JDBC real o migraciones en esta integración.

## Recuperación y Git

Respaldo privado íntegro fuera del repositorio, con inventario SHA-256, verificación de cada entrada ZIP y bundle de historia. Incluye archivos ignorados/no versionados; consultar RESTORE.txt del respaldo y restaurar solo en un directorio nuevo, excluyendo el puntero .git del ZIP. Checkpoint base local: db238c4. El avance final se guarda solo en esta rama de integración; consultar git log. No hay push, merge de PR, rebase o cambios en main/ramas personales.
