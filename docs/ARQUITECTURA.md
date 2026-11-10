# Arquitectura inicial

```mermaid
flowchart LR
  A[Android Java] --> B[Spring Boot REST]
  W[Navegador] --> V[Vaadin Flow Java]
  V --> B
  B --> U[Application / Domain]
  U --> O[Oracle adapter]
  O --> D[(Oracle nuevo)]
  M[ML Java offline] --> S[Snapshots aprobados]
  L[DL Java offline] --> S
```

Las flechas representan la arquitectura objetivo; en la base solo existe
el endpoint de estado y clientes/vistas de preparación. Web no depende de
oracle-adapter. Vaadin autentica su sesión servidor en una fase futura y
REST aplica permisos igualmente; esconder componentes no es autorización.
Android no contiene JDBC ni duplica biometría, entrenamiento o reglas de acceso.
Monolito modular JVM y dos clientes; no cinco backends. Sin JPMS/module-info
para evitar pelear con reflexión de Spring/Vaadin; son módulos Maven reales.
Los DTO independientes de framework se compilan con release 17, sin records
ni APIs Java recientes para no complicar Android. Los demás módulos usan 21.

Separar app/owner de Oracle y no habilitar Auto-DDL. La configuración Oracle
se importa solo con perfil explícito y exige TCPS. El estado público no
informa usuarios, endpoints privados, claves ni métricas académicas.
ML/DL no están en el classpath del backend por defecto; declarar una librería
no demuestra que un motor o modelo funcione. Extender requerirá medir memoria
y latencia, versionar artefactos y revisar compatibilidad de nativos.
