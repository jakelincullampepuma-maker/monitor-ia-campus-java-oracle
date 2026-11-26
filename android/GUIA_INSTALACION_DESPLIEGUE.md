# Guía de Instalación, Clonación y Despliegue — Módulo Android Java (I5)

Esta guía explica paso a paso cómo descargar, clonar la rama **`i5/android-java`**, abrirla en **Visual Studio Code / Antigravity** y ejecutar la aplicación en **Android Studio**.

---

## 1. Requisitos Previos (Programas a Descargar)

Para compilar y visualizar la aplicación Android se necesita instalar lo siguiente:

1. **Git:** Para clonar el repositorio y cambiar de rama.  
   - Descarga: [https://git-scm.com/](https://git-scm.com/)
2. **Java Development Kit (JDK 21):** Requerido por Gradle 8.13 para compilar el proyecto.  
   - Descarga recomendada: Microsoft OpenJDK 21 o Eclipse Temurin 21.
3. **Android Studio (2024/2026 o superior):** Incluye el SDK de Android y el emulador oficial.  
   - Descarga: [https://developer.android.com/studio](https://developer.android.com/studio)
4. **Visual Studio Code (Opcional, para editar código):**  
   - Descarga: [https://code.visualstudio.com/](https://code.visualstudio.com/)

---

## 2. Cómo Clonar el Repositorio y Cambiar a la Rama `i5/android-java`

Abre una terminal (PowerShell o Git Bash) en la carpeta donde quieras guardar el proyecto y ejecuta:

```bash
# 1. Clonar el repositorio
git clone https://github.com/jakelincullampepuma-maker/monitor-ia-campus-java-oracle.git

# 2. Entrar a la carpeta del proyecto
cd monitor-ia-campus-java-oracle

# 3. Descargar todas las ramas remotas
git fetch origin

# 4. Cambiar a la rama de Android (I5)
git checkout i5/android-java
```

---

## 3. Cómo Abrirlo en Visual Studio Code (Opcional para revisar código)

1. Abre **Visual Studio Code**.
2. Ve a **File -> Open Folder...** (o presiona `Ctrl + K` seguido de `Ctrl + O`).
3. Selecciona la carpeta `monitor-ia-campus-java-oracle`.
4. Todo el código de la aplicación móvil se encuentra dentro de la carpeta **`android/`**.

---

## 4. Cómo Configurar y Visualizar la App en Android Studio

### Paso 1: Abrir el proyecto Android
1. Abre **Android Studio**.
2. En la pantalla inicial, haz clic en **Open** (o **File -> Open**).
3. Selecciona **únicamente la subcarpeta `android`** dentro del repositorio:  
   `...\monitor-ia-campus-java-oracle\android`
4. Espera a que Gradle termine de sincronizar las dependencias (verás la barra de progreso abajo a la derecha).

### Paso 2: Verificar el SDK y JDK en Android Studio
Si es la primera vez que lo abres:
1. Ve a **Tools -> SDK Manager** (o el icono del cubo con flecha).
2. En la pestaña **SDK Platforms**, asegúrate de tener marcado **Android API 36** (o Android 15/16).
3. En la pestaña **SDK Tools**, asegúrate de tener instalado **Android SDK Build-Tools 35.0.0** (o 36.0.0).
4. Ve a **File -> Settings -> Build, Execution, Deployment -> Build Tools -> Gradle** y verifica que **Gradle JDK** esté apuntando a **JDK 21**.

### Paso 3: Configurar el Emulador (AVD)
1. Ve a **Tools -> Device Manager** (icono de celular a la derecha).
2. Si no tienes un emulador creado, haz clic en **Create Virtual Device (+)**, elige un teléfono (ej. **Pixel 9**) y selecciona una imagen de sistema Android.

### Paso 4: Ejecutar la Aplicación
1. En la barra superior de Android Studio, verifica que esté seleccionado tu emulador (ej. `Pixel 9`).
2. Presiona el botón verde **Run (▶)** o presiona **`Shift + F10`**.
3. La app se compilará, instalará y abrirá automáticamente en el emulador.

---

## 5. Cómo Probar Todas las Pantallas y el Modo Demo

1. **Login:**
   - La casilla **"Forzar Modo Demo (Sin Backend)"** empieza desmarcada. Selecciónala expresamente para explorar el prototipo local con datos sintéticos. No introduzcas credenciales reales en DEMO.
   - No hay credenciales precargadas. El prototipo local admite textos de prueba no vacíos. Un error del backend real nunca activa DEMO automáticamente.
   - El flujo HTTP v1 abre las nuevas pantallas de cursos y registros por curso, con sesión en memoria. No reutiliza promedios, horarios o perfiles del prototipo. Un servidor exclusivo de pruebas se rotula DEMO y no acredita autenticación Oracle.
2. **Navegación Inferior (Tab Bar Cristal Flotante):**
   - **Inicio:** Próxima clase, métricas (Asistencia 96%, Notas por curso), recomendación IA destacada, últimas sesiones y **Campanita de Notificaciones** (con estado leída/no leída y fecha/hora).
   - **Cursos:** Lista de cursos con búsqueda expandible (`🔍`).
   - **Asistencia:** Anillo animado, contadores y botón de filtro (`☰`).
   - **Notas:** Acordeón interactivo por curso con desglose de rubros y ordenamiento (`☰`).
   - **Más (⋮):** Bento Grid con **Carné Digital (escaneo QR)**, **Recomendaciones IA**, **Mi Perfil** (pantalla completa), **Rutas y Alertas de Llegada (Anexo 15)** hacia **SENATI Sede Independencia** con enlace a Google Maps, **Acerca de** y **Cerrar Sesión**.

---

## 6. Comandos de Verificación por Consola (Pruebas y APK)

Si deseas compilar el APK o correr las pruebas unitarias desde la terminal (dentro de la carpeta `android/`):

```powershell
# Ejecutar pruebas unitarias JUnit
.\gradlew.bat --no-daemon :app:testDebugUnitTest

# Compilar el APK de depuración
.\gradlew.bat --no-daemon :app:assembleDebug
```
El APK generado se guardará en:  
`android\app\build\outputs\apk\debug\app-debug.apk`
