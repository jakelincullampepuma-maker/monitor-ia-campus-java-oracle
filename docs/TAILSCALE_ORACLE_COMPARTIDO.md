# Oracle mediante una máquina compartida entre dos tailnets

Preparación: 2026-11-14. Documentación oficial consultada en esa fecha. Jesús compartió la máquina y Jakelin informa haber aceptado la invitación. El agente solo leyó el estado local de Tailscale y resolvió DNS: no abrió consolas de cuentas, envió invitaciones, modificó políticas/firewall ni probó puertos remotos.

| Extremo | Nombre informado | IPv4 Tailscale informada | Función |
|---|---|---|---|
| Jakelin | WS-JCULLAMPE | 100.64.190.16 | Cliente Java 21/JDBC en Windows 10 corporativo con uso académico restringido |
| Jesús | DESKTOP-V4ER0TT | 100.127.27.32 | Oracle FREEPDB1; TCPS TCP 2484 acordado, todavía sin listener |

El cliente local está en Running, reconoce a DESKTOP-V4ER0TT Online con la IP esperada y su FQDN resolvió a `100.127.27.32`. Son comprobaciones básicas de estado y DNS; no prueban autorización TCP, TLS o JDBC. Un puerto cerrado sin listener no demuestra un fallo de VPN. Las dos tailnets permanecen independientes y el Share ya está aceptado. Solo Jesús comparte su máquina; Jakelin no comparte su equipo ni otras máquinas corporativas. No se habilitan Exit Nodes, Subnet Routes, Funnel, Serve ni Tailscale SSH para Oracle. No hay publicación de puertos en el router ni nuevas conexiones entrantes hacia el equipo corporativo; las respuestas a una sesión JDBC iniciada por Jakelin son tráfico de retorno.

**Estado de la política informado por Jesús:** retiró la regla general y conserva dos reglas: Jakelin hacia el servidor Oracle solo por `tcp:2484`, y administración de todos los puertos desde su propia identidad. La identidad GitHub de Jakelin fue suministrada por el equipo y se mantiene en la copia local privada de las pruebas, no en la plantilla versionada. La política completa, el selector exacto de Jesús y el destino de su regla administrativa **no han sido inspeccionados**. La estructura es adecuada en principio si esos son los permisos efectivos y los orígenes no se solapan; no se declara validada. TCP/2484 sigue cerrado según Jesús y el listener TCPS no está operativo.

**Revisión del 2026-11-16:** Jesús informa haber guardado pruebas para Jakelin, pero la captura descrita no especifica protocolo. No se ha recibido el resultado de las pruebas corregidas TCP/UDP ni revisado la política completa y sus permisos efectivos. El estado sigue pendiente de validación; Online/DNS no prueba aislamiento. Oracle pasará a seis vistas restringidas, sin SELECT directo sobre tablas base; CREATE VIEW para el propietario sigue pendiente de concesión del DBA tras revisión y respaldo.

## 1. Identificadores que deben confirmarse en privado

- **Identidad Tailscale de Jakelin:** recibida del equipo; confirmar que sea el mismo login que acepte el Share y al que pertenezca WS-JCULLAMPE. No se infiere del usuario de Windows, de un correo de contacto ni del nombre del equipo. El formato `usuario@github` es un selector admitido cuando la sesión Tailscale usa GitHub; no se transforma en un correo `@github.com`. [Selectores oficiales](https://tailscale.com/docs/reference/targets-and-selectors).
- **Identidad y alcance de administración de Jesús:** pendientes de comprobar en el JSON completo. No se inventa su login ni se añade una regla administrativa de ejemplo que amplíe su acceso.
- **FQDN MagicDNS del equipo Oracle:** ya recibido; coincide con el peer local y resolvió a la IP esperada. Se conserva en `.runtime/oracle-v2/oracle-endpoint.private.json`, ignorado por Git. Jesús debe contrastarlo con los detalles de su máquina antes de emitir el certificado. Su forma es `<nombre-maquina>.<tailnet-real>.ts.net`, sin inventar el sufijo ni usar el nombre corto.
- **Permisos para compartir/aceptar y políticas aplicables:** pendientes de confirmar por sus administradores. La documentación exige Owner, Admin o IT admin para compartir o aceptar; editar Access controls requiere un rol autorizado para políticas (Owner, Admin o Network admin). Si el cliente está identificado mediante un tag, revisa con el administrador: el Share individual requiere un dispositivo del usuario, sin cambiar la propiedad o etiquetas del equipo corporativo para eludir restricciones.
- **Interfaz y perfil de firewall de Tailscale en Jesús:** pendientes; no se supone que se llamen `Tailscale` o que el perfil sea Private.

Las identidades reales, enlaces de invitación y exportaciones completas de políticas se revisan por un canal privado y no se guardan en Git. La documentación oficial indica que el receptor puede aceptar una invitación con una cuenta distinta del correo al que se envió: comprueba el login aceptante, no solo el destino del mensaje. [Compartición de máquinas](https://tailscale.com/docs/features/sharing).

## 2. Grant propuesto en la tailnet de Jesús

La [plantilla JSON](../database/oracle/network/tailscale-course-access.template.json) contiene un fragmento para integrar en la política existente. **No es una política completa para reemplazar la de Jesús y no es desplegable mientras tenga el marcador pendiente.** Sustituye el marcador únicamente en una copia privada o en el editor, después de confirmar la identidad:

```json
{
  "grants": [
    {
      "src": ["<IDENTIDAD_TAILSCALE_JAKELIN_PENDIENTE>"],
      "dst": ["100.127.27.32"],
      "ip": ["tcp:2484"]
    }
  ]
}
```

El destino usa la dirección del equipo Oracle en la tailnet de Jesús. Se autoriza un puerto TCP para esa identidad; no se concede `*`, UDP, 1521, RDP, SMB, HTTP ni SSH. La sintaxis de `ip` permite indicar protocolo y puerto. [Grants: sintaxis oficial](https://tailscale.com/docs/reference/syntax/grants).

**La regla limitada no cancela permisos anteriores.** Revisa tanto `grants` como `acls`, grupos, rangos de IP y alias: cualquier otra regla que coincida con la identidad y destino puede ampliar el acceso. En particular, revisa fuentes `*`, `autogroup:shared` y grupos que incluyan al receptor, destinos amplios, `ip:["*"]`, `tcp:*` y ACLs `dst:["*:*"]`. En ACLs antiguas, omitir protocolo puede autorizar TCP y UDP. Jesús debe retirar o reducir los permisos coincidentes excesivos preservando accesos legítimos de su tailnet; si no puede hacerlo con seguridad, no comparte todavía la máquina. No hay una regla `deny` que pueda contradecir un grant: `deny` aparece en las pruebas como una aserción. [Cómo se combinan los permisos](https://tailscale.com/docs/features/access-control/grants/grants-explained).

La plantilla añade pruebas TCP que aceptan 2484 y rechazan 22, 80, 443, 445, 1521, 3389, 8080 y 8082, además de rechazar UDP/2484. Son muestras de regresión, no una prueba exhaustiva de todos los puertos o destinos. El editor de Tailscale debe validar las pruebas contra la **política completa** y la identidad real; nuestras comprobaciones locales solo analizan JSON e intención. Las pruebas de política no contactan Oracle ni necesitan un listener. [Pruebas de la política](https://tailscale.com/docs/reference/syntax/policy-file#tests).

La plantilla ya tiene protocolos explícitos y negativas TCP adicionales. La corrección solicitada para la captura se prepara en `.runtime/oracle-v2/tailscale-tests-jakelin-protocolos.private.json`, ignorado por Git, con solo `tests` y el login recibido. Conserva la copia privada anterior. Este es el fragmento equivalente con marcador; reemplázalo solo en la copia privada o en la consola:

```json
{
  "tests": [
    {
      "src": "<IDENTIDAD_TAILSCALE_JAKELIN_PENDIENTE>",
      "proto": "tcp",
      "accept": ["100.127.27.32:2484"],
      "deny": ["100.127.27.32:1521", "100.127.27.32:22", "100.127.27.32:445", "100.127.27.32:3389"]
    },
    {
      "src": "<IDENTIDAD_TAILSCALE_JAKELIN_PENDIENTE>",
      "proto": "udp",
      "deny": ["100.127.27.32:2484"]
    }
  ]
}
```

Jesús debe abrir Access controls en su propia tailnet, respaldar privadamente el JSON actual e integrar **solo los dos objetos** en el array `tests` existente. Si ya están las pruebas de Jakelin para ese destino sin protocolo, reemplaza únicamente esas entradas; conserva las demás pruebas, incluidas las administrativas y negativas adicionales. Si no existe `tests`, agrega esa única propiedad al objeto raíz. No dupliques la clave ni pegues este fragmento como reemplazo de toda la política. Mantén intactos `grants`, `acls`, grupos y la regla administrativa al evaluar las pruebas. No publiques identidades, invitaciones ni exportaciones completas de su política.

Según la documentación oficial, una prueba sin `proto` comprueba acceso TCP o UDP; no demuestra por separado ambos protocolos. `deny` es una aserción de prueba, no una regla que retire permisos. Guarda/valida con el editor y conserva privadamente el resultado de **ambas** pruebas con protocolo visible. Si falla una negativa, revisa la concesión que la permite: no elimines la regla administrativa ni rebajes la aserción para aprobar. Estas pruebas evalúan la política y no necesitan listener ni conexión a Oracle. Guardar las pruebas, incluso si el editor acepta el archivo, no sustituye revisar permisos efectivos, grupos, reglas amplias y la restricción por equipo del firewall. [Sintaxis oficial de tests y proto](https://tailscale.com/docs/reference/syntax/policy-file#tests).

### Revisión concreta de las dos reglas informadas

1. En Access controls abre el JSON completo y confirma que el `src` de Jakelin contenga únicamente su identidad; `dst` debe ser `100.127.27.32` e `ip` únicamente `tcp:2484`.
2. La regla administrativa debe tener como `src` únicamente el login exacto de Jesús. Un destino/puerto amplio no da permisos a Jakelin por sí solo si ella no coincide con ese origen. Revisa el destino real y reduce su alcance cuando la administración no lo necesite. Ser administrador de la consola no concede automáticamente acceso de red; lo deciden las reglas.
3. Inspecciona todas las entradas de `grants` y `acls`, grupos y sus miembros, `hosts` e IP sets usados: no debe quedar una regla `src:["*"]`, `autogroup:shared`, un grupo que incluya a Jakelin o un rango de origen que admita sus equipos con más puertos hacia Oracle. Revisa también capabilities de aplicación y la sección `ssh` si existen; esta conexión no necesita Tailscale SSH.
4. Integra las dos pruebas de la copia privada con `proto` explícito y valida **junto con la regla administrativa real**, sin retirarla temporalmente para aprobar. Esperado: TCP/2484 permitido; TCP/1521, TCP/22, TCP/445 y TCP/3389 denegados, además de UDP/2484 y las demás negativas conservadas. Si una concesión general o administrativa admite a Jakelin en esos puertos, la prueba negativa debe fallar. Corrige la regla que concede el acceso, no la aserción.
5. Conserva evidencia privada del resultado y revisa otra vez después de aceptar el Share. Que pasen estas muestras no prueba ausencia de permisos en los 65.535 puertos ni que exista conectividad, TLS o listener. La inspección de todo el JSON sigue siendo necesaria. Mientras no se vea ese JSON y el resultado del editor, el estado es **pendiente de validación**.

La plantilla no incluye una prueba positiva de la identidad administrativa porque su login y destino no se han facilitado. Jesús puede añadirla con sus valores reales y los accesos administrativos que deba preservar; las negativas desde Jakelin deben mantenerse en la misma política. No se inventan identidades ni se prueban puertos remotos durante esta preparación.

## 3. Revisión en consola y referencia del procedimiento Share

**Para el estado actual no se crea otra invitación:** el Share ya fue aceptado. Los pasos 1 a 4 sirven para validar la política pendiente; los pasos 5 y 6 documentan el procedimiento únicamente si una invitación futura fuera necesaria y autorizada, por ejemplo tras revocar una incorrecta. Revalidar visibilidad/identidad antes del ensayo no requiere escanear puertos.

1. Inicia sesión con **su propia cuenta**, en la tailnet propietaria de DESKTOP-V4ER0TT; no solicites las credenciales de Jakelin. En `Machines`, confirma máquina e IP 100.127.27.32 y copia su FQDN completo. Mantén desactivadas las funciones de rutas/salida/publicación indicadas arriba.
2. Abre `Access controls`, conserva una copia privada de la política actual y revisa el editor JSON. Confirma antes la identidad exacta de Jakelin por un canal privado. Integra el grant y las pruebas en sus secciones existentes; no dupliques las claves `grants` o `tests`, ni pegues una segunda política completa.
3. Revisa todas las reglas amplias y sus coincidencias, incluida cualquier regla predeterminada de permitir todo. Reduce solo las que den acceso adicional al receptor. La revisión y las pruebas deben abarcar ambas secciones `grants`/`acls`. Si hay fallos, resuelve las reglas permisivas; no borres las pruebas para que la política guarde.
4. Una vez revisados alcance e impacto, Jesús podrá guardar la política desde la consola. No se ha guardado en esta entrega. Confirma el resultado de las pruebas del editor y conserva la posibilidad de recuperar su política previa.
5. En `Machines`, abre el menú `…` de **DESKTOP-V4ER0TT** y elige `Share`. Usa una invitación individual; si copia un enlace, deja `Reusable link` desactivado. Envíalo privadamente solo a Jakelin. No invites a Jakelin como miembro general de la tailnet ni publiques el enlace.
6. Jakelin acepta con el login confirmado y permisos autorizados de su propia tailnet. Si requiere intervención del administrador corporativo, coordina con él; no cambies la tailnet o propiedad del equipo para saltarte controles. Jesús comprueba en el diálogo Share que la identidad aceptante coincide con `src`. Si no coincide, revoca esa invitación y revisa; no amplíes `src` a todos los compartidos.
7. Confirma la visibilidad del equipo compartido y el FQDN en el cliente autorizado. Un Share puede mostrar una IP distinta en el receptor por una colisión de direcciones; si ocurre, detente y confirma el mapa de direcciones antes de fijar reglas. No cambies a rangos amplios. La dirección del destino en la política propietaria sigue siendo la registrada por Jesús.
8. Mantén la compartición **unidireccional**: no hagas un Share de vuelta desde WS-JCULLAMPE. Si se termina el trabajo, Jesús revoca la compartición desde `Machines > Share` y revisa la retirada del grant específico, sin modificar otras políticas.

Estas instrucciones siguen el flujo de [Share individual](https://tailscale.com/docs/features/sharing). Los cambios de cuenta/Share los realizó el equipo; el agente no ejecutó operaciones en las cuentas.

## 4. Restricción adicional por equipo en el firewall de Jesús

El `src` de usuario puede alcanzar el destino desde otros dispositivos de esa misma identidad. Por eso la protección adicional debe estar **en Jesús**, con estas condiciones simultáneas:

- Origen IPv4: **100.64.190.16** (WS-JCULLAMPE).
- Destino local IPv4: **100.127.27.32**.
- Entrada TCP al puerto local **2484** por la interfaz real de Tailscale.
- Perfil de esa interfaz confirmado; entrada predeterminada bloqueada, sin otras reglas amplias que permitan Oracle desde otros orígenes.

Ejemplo para **revisión posterior**, no para ejecutar ahora. `-WhatIf` solo simula; la aplicación real, si se autoriza, corresponde al administrador de Jesús:

```powershell
$interfazTailscale = Read-Host 'Alias exacto de Tailscale en Jesus'
$perfilTailscale = Read-Host 'Perfil actual confirmado: Private, Public o Domain'
if ($interfazTailscale -match '[*?]' -or $perfilTailscale -notin @('Private','Public','Domain')) { throw 'Interfaz o perfil no valido' }
New-NetFirewallRule -Name 'Campus-Oracle-TCPS-WS-JCULLAMPE' -DisplayName 'Campus Oracle TCPS desde WS-JCULLAMPE' -Direction Inbound -Action Allow -Protocol TCP -LocalPort 2484 -LocalAddress 100.127.27.32 -RemoteAddress 100.64.190.16 -InterfaceAlias $interfazTailscale -Profile $perfilTailscale -EdgeTraversalPolicy Block -WhatIf
```

Una nueva regla restringida no invalida reglas de Windows/GPO que ya permitan más. Jesús debe revisar reglas existentes por puerto, aplicación, servicio, perfil y origen; si una política administrada impide restringirlas, necesita intervención de su administrador antes del ensayo. No se desactiva el firewall y no se abre el bloque 100.64.0.0/10 completo. Si cambia o se remapea una IP, detente y revalida origen/destino; no asumas que esta regla sigue identificando el equipo correcto.

El listener TCPS se enlazará solo a **100.127.27.32:2484**, sin `0.0.0.0`, interfaces LAN/WAN o un listener IPv6 adicional. Si se necesita IPv6 en el futuro, requiere controles equivalentes y revisión independiente. No se modifica ni agrega ninguna regla de entrada en WS-JCULLAMPE. [Condiciones de una regla de Windows](https://learn.microsoft.com/en-us/powershell/module/netsecurity/new-netfirewallrule).

## 5. DNS, certificado y conexión JDBC

Jesús contrasta en `Machines` el nombre completo ya recibido y comprobado en DNS. Para una máquina compartida se utiliza el FQDN completo, no el nombre corto de Windows. La disponibilidad de MagicDNS y la política del receptor deben revisarse con sus administradores, sin modificar DNS corporativo. [MagicDNS para máquinas compartidas](https://tailscale.com/docs/features/magicdns).

Ese **mismo nombre** debe aparecer en el SAN del certificado de servidor, firmado por la CA institucional o privada de laboratorio elegida. No uses la IP como sustituto del nombre certificado ni desactives DN matching. No se necesita Funnel, Serve ni publicación HTTPS para TCPS de Oracle.

El [procedimiento TCPS](ORACLE_TCPS_LABORATORIO.md) mantiene CA y clave privada separadas, respaldo recuperable, `WALLET_ROOT\GUID_FREEPDB1\tls`, listener, reinicio planificado y recuperación. WALLET_ROOT aún está vacío; sus cambios los hará Jesús/DBA en su ventana. CAMPUS_APP se crea bloqueada; las seis vistas y permisos se preparan según [su manual](../MANUAL_CONEXION_JESUS.md). Solo después de auditar y preparar TCPS se desbloquea para el ensayo.

Jakelin importa únicamente la CA pública verificada en un truststore Java externo a Git y configura variables privadas del proceso. La URL futura tendrá la forma:

```text
jdbc:oracle:thin:@tcps://<FQDN_TAILSCALE_CONFIRMADO_EN_PRIVADO>:2484/FREEPDB1
```

El marcador debe reemplazarse por el FQDN real ya comprobado antes de usarla. Solo se resolvió DNS; no se abrió una conexión al puerto. `ORACLE_DB_USER=CAMPUS_APP`; contraseñas, truststore, enlace Share y políticas completas permanecen privados. Nunca se entregan wallets de servidor/CA a Jakelin. Los archivos `.runtime` no viajan en Git: Jesús usa los valores reales de su consola y el equipo comparte por un canal privado la copia de pruebas que necesite.

## 6. Orden hasta las cuatro pruebas reales

1. Revalidar que Share aceptado, identidad y equipo coincidan; IPs y FQDN ya se comprobaron localmente. Confirmar interfaz/perfil de Jesús sin cambios corporativos.
2. Jesús valida la política completa y las pruebas del editor, incluida su regla administrativa. No genera otro Share ni un Share inverso para esta etapa.
3. El DBA completa inventario y respaldo recuperable de base, parámetros, red y permisos **antes del DDL/GRANT**. El administrador de Jesús revisa respaldo/políticas de firewall y, con autorización posterior, limita el único origen y destino al TCP/2484 indicado.
4. Tras respaldo, en FREEPDB1 el DBA concede CREATE VIEW directo a MONITOR_IA_V2 sin ADMIN OPTION y crea CAMPUS_APP bloqueada con solo CREATE SESSION; como propietario ejecuta `045`, `046`, `047`, `050` y `055`, conservando `001_assert_target.sql`. `047` también se invoca automáticamente para validar las seis vistas antes de conceder. No ejecuta `000_install.sql` ni altera las 38 tablas.
5. El DBA prepara CA/certificado con SAN exacto, respaldo recuperable y ventana; configura WALLET_ROOT/listener en 100.127.27.32:2484 y realiza el reinicio planificado.
6. El DBA audita cuenta, seis SELECT solo sobre las seis vistas, ausencia de lectura directa de cualquiera de las 38 tablas base y políticas efectivas. Desbloquea solo cuando lo anterior esté listo.
7. Jakelin selecciona temporalmente Java 21, crea truststore privado de CA pública y define las variables privadas conforme a [su manual](../MANUAL_CONEXION_JAKELIN.md).
8. **Solo entonces**, y con ambos de acuerdo, comprueban DNS/alcance privado y ejecutan `oracle-readonly-it` con `ORACLE_RUN_READ_ONLY_CHECKS=true`. Exigen cuatro ejecutadas, cero fallos/errores/omitidas. Un ping, Tailscale conectado o un puerto alcanzable no acredita TLS ni los permisos Oracle. Confirman además rechazo por CA no confiable y por nombre incorrecto.

En esta preparación solo se ejecutan verificaciones locales, lectura del estado Tailscale y DNS, sin acceso al puerto ni a Oracle. Según Jesús, aún no hay listener TCPS operativo. No aplicamos la plantilla ni verificamos la política real; la validación queda en su consola.
