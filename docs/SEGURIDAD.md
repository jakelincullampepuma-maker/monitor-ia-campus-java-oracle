# Seguridad y privacidad de la preparación
Sin credenciales predefinidas ni copia de .env, tokens, hashes o wallets.
Backend expone solo GET estado; todo el resto se deniega. No hay login
operativo ni usuario de demostración con contraseña conocida. Antes de
funciones reales: identidad verificada en Spring Security, expiración JWT,
algoritmo/issuer/audience fijados, scopes por fila y pruebas negativas.
Las sesiones FastAPI no se convierten automáticamente en sesiones Java.

Oracle JDBC requiere TCPS y ssl_server_dn_match=true. La truststore/wallet
permanece fuera de Git. No crear un TrustManager permisivo ni cambiar
certificados para conseguir una conexión. El perfil base no crea DataSource.
`002_read_grants_template.sql` es una propuesta y no habilita el login real.
Ni Spring ni el wrapper ejecutan el DDL durante arranque; Oracle RLS/VPD
deberá aprobarse por separado, no se hereda de PostgreSQL.

Las preferencias son voluntarias y no equivalen a diagnósticos ni estilos
de aprendizaje clínicamente validados. Consentimientos de identidad facial,
expresiones y personalización son separados. Esta base no captura biometría.
Futuras revocaciones deben eliminar datos derivados y registrar una retención
mínima justificada, incluyendo cómo vencerán copias de respaldo. Plazos y
base legal están pendientes de revisión institucional; no inventar garantías.

Profesores solo datos de sus cursos; estudiantes solo propios. Resultados
individuales de expresiones faciales no van a profesores/admin por defecto.
Alertas exigen revisión humana; detectar objetos no prueba copia ni sanciona.
Modelos académicos experimentales, sin activación de los 60 candidatos previos.
No se copiaron esos artefactos; el repositorio anterior permanece disponible.

Vaadin usa estado servidor; habrá que revisar CSRF/sesión antes de login.
REST conserva CSRF por defecto y no usa cookie de autenticación en esta fase.
Android usa HTTP únicamente para loopback debug y HTTPS normal en release,
no registra claves ni solicita cámara/micrófono. CI sin secretos Oracle y con
contents:read; sin deploy, importación de datos ni entrenamiento automático.
