# Herramientas reproducibles

Maven Wrapper 3.3.4: distribución oficial only-script desde Maven Central,
comprobada con el SHA-1 publicado y transporte HTTPS. Su distribución Maven
3.9.16 se comprobó con SHA-512 oficial y quedó fijada mediante SHA-256 en
`.mvn/wrapper/maven-wrapper.properties`. No es una firma criptográfica del equipo.

Gradle Wrapper 8.13: scripts y JAR del tag oficial `v8.13.0` de gradle/gradle.
El JAR se contrastó con el SHA-256 publicado por services.gradle.org; la
distribución también tiene SHA-256 fijado en gradle-wrapper.properties.

Los wrappers retienen las cabeceras de licencia Apache y requieren Internet en
su primer uso. No contienen credenciales. Las descargas fallidas del JDK, las
cachés y los helpers de preparación NO forman parte de la entrega. No se ha
instalado ningún programa globalmente ni aceptado licencias de Oracle/Android
en nombre del equipo. Los instaladores oficiales se ejecutarán por el operador.
