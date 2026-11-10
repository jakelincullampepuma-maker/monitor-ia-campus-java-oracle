# Contribución y coordinación
El repositorio privado tiene historial independiente. Las ramas de
[docs/EQUIPO.md](docs/EQUIPO.md) comparten la base inicial de main. Trabajar
solo en la rama asignada; proponer PR hacia main, sin push directo ni force
push. No trasladar el historial ni .env del proyecto anterior. CODEOWNERS
identifica revisores; no sustituye las reglas de protección remotas, pendientes.

Antes de un PR: compilar con JDK 21 y Wrapper fijado, ejecutar verify,
documentar qué endpoint está implementado frente a propuesto y adjuntar
pruebas de roles/usuarios cruzados. Android: assembleDebug, testDebugUnitTest,
lintDebug y checklist manual de emulador/dispositivo. Web: build producción
Vaadin y pruebas de navegador al existir flujos reales.

Revisar diff de secretos, dependencias y licencias. No subir wallets,
contraseñas, tokens, respaldos, perfiles privados, datasets personales ni
modelos grandes. La inferencia y el entrenamiento nunca se ejecutan durante
el arranque o CI básica. Las pruebas Oracle requieren una PDB/esquema aislado
y aprobación; jamás apuntar tests a Supabase o bases académicas existentes.
Cambios incompatibles de API/esquema exigen propuesta y revisión de clientes.
