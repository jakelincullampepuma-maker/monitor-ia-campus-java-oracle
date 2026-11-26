# Recursos del diseño de Rose

Recursos copiados/descargados el 23/11/2026. No incluyen datos de Oracle.

- CSS: index.css, identity.css y modules.css del ZIP, con sus imports externos retirados.
- Iconos: 19 SVG utilizados, con los paths exactos de Icon.tsx. Se retiraron diez
  recursos sin referencias Java antes de publicar.
- Favicon: se excluyó el PNG del scaffold, cuya licencia no venía acreditada.
  La pestaña utiliza ahora `assets/icons/courses.svg`, con los avisos de licencia incluidos.
- Fuentes: DM Sans y Manrope, ocho estilos TrueType locales; licencias SIL OFL incluidas.
- Fotografías: mismas URLs Unsplash del prototipo, servidas como archivos locales.
- Avisos de iconos ISC/MIT incluidos en `assets/icons/LICENSE.txt`, conservando
  los créditos de Lucide Icons y Cole Bemis/Feather. Fuente del aviso:
  [LICENSE de Lucide](https://github.com/lucide-icons/lucide/blob/main/LICENSE),
  blob verificado `718bb3f0e44153809972abed31839375804bf652`;
  también disponible en la [licencia oficial](https://lucide.dev/license).
- Las fuentes se redistribuyen sin modificar sus binarios y con sus avisos OFL 1.1.
- Las fotos se utilizan dentro de la interfaz, no como colección de stock ni venta
  independiente. La [licencia Unsplash](https://unsplash.com/license) permite su
  reproducción/distribución en este contexto; se conservan las URLs de procedencia.
- CSS y composición de la interfaz proceden del material de Rose aportado
  para esta migración. No se les atribuye una licencia de terceros ni se inventa
  una licencia general del proyecto; se conservan los créditos del equipo.

| Foto local | Fuente del prototipo | SHA-256 |
| --- | --- | --- |
| java.jpg | https://images.unsplash.com/photo-1723987135977-ae935608939e?auto=format&fit=crop&w=1200&q=85 | AEB51DF5B7C0F34660A93453B8539F336F9B6D68FA41D134FF773BD2F40C154E |
| database.jpg | https://images.unsplash.com/photo-1695668548342-c0c1ad479aee?auto=format&fit=crop&w=1200&q=85 | F9CA980376D8CA3A13118C36C115AF7BD42B1EF1CD33B89ADD769E74D0B1FD25 |
| web.jpg | https://images.unsplash.com/photo-1604872412583-53667c1a6fcf?auto=format&fit=crop&w=1200&q=85 | CBA97D90175539AC9082337A65CFD96331B798BC0672CEFB770ED180641632E4 |
| ai.jpg | https://images.unsplash.com/photo-1485827404703-89b55fcc595e?auto=format&fit=crop&w=1200&q=85 | 56D3CEE76F2136856AE67986AEADBF492406580F2DC95CA9DE9957F408DB9C74 |
| classroom.jpg | https://images.unsplash.com/photo-1778489769184-45868633c527?auto=format&fit=crop&w=1400&q=85 | C53A44C149939AB12C445A25849BDAFA8BA12A46C327656F853123D6A0B64352 |

La carga de estilos sigue el mecanismo @StyleSheet de Vaadin 25:
[guía oficial de estilos](https://vaadin.com/docs/latest/styling).
Las fotos, iconos y fuentes se resuelven en el contexto local de la aplicación.
No se usan URLs temporales Figma ni se distribuye el ZIP React original.
