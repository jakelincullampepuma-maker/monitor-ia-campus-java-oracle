# Web Vaadin de I4 · Migración progresiva de Figma Make

Java 21 / Vaadin 25.3.5, según el POM existente. No requiere Oracle.
La aplicación es Java Flow; no ejecuta React ni incrusta el prototipo.

## Compilar y probar

Desde la raíz del worktree, con `JAVA_HOME` apuntando al JDK 21:

```powershell
.\mvnw.cmd -pl web -am -Pproduction verify
```

La primera construcción puede descargar dependencias Maven. Con la caché completa
puede añadirse `-o`. Este comando no incluye el backend ni ningún perfil JDBC.

## Revisar la interfaz local

```powershell
java -jar web/target/campus-web-0.1.0-SNAPSHOT.jar --campus.web.preview.enabled=true
```

Abrir `http://127.0.0.1:8081/`. Seleccionar **Explorar** con el rol visual deseado.
No se necesitan contraseñas. Los campos de login real están deshabilitados.
El cierre de la vista previa vuelve a la portada; no representa un logout JWT.
Los cambios personales de Kanban y avisos viven solo en esa UI/pestaña y se pierden
al recargar. No hay base de datos, almacenamiento local del navegador ni tokens.

Sin `--campus.web.preview.enabled=true`, las URLs `/preview/*` se redirigen a
la portada cerrada, incluso si se escribe el rol en la URL. Conservar la escucha
local de `application.yml`; el modo de revisión no es un despliegue autenticado.

La pantalla Java anterior se conserva en `/preparacion`.

## Organización

- `views`: portada, shell y paneles por funcionalidad. Dos entradas de router para
  módulos y detalle, con comprobaciones antes de construir el contenido demo.
- `ui`: componentes reutilizables y HTML semántico de Flow.
- `preview`: selección visual, navegación, fixtures y estado aislado por UI.
- `api`: puertos locales de futura integración I1, separados de los fixtures.
- `META-INF/resources`: CSS del diseño, adaptación semántica, fotos, SVG y fuentes
  locales con licencias. El favicon usa el SVG de cursos; se excluye el PNG del scaffold.
  No se necesita el ZIP original para ejecutar el JAR.

Estado y limitaciones: [migración](../docs/I4_MIGRACION_VAADIN.md).
Integración futura: [propuesta I1–I4](../docs/I4_INTEGRACION_BACKEND_PROPUESTA.md).
