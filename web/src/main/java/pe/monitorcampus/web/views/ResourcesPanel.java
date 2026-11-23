package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import static pe.monitorcampus.web.ui.Elements.*;

public class ResourcesPanel extends Div {
    public ResourcesPanel(boolean announcements){
        setClassName("page wb-page");
        String title=announcements?"Anuncios":"Evaluaciones";
        add(heading("PROGRAMACIÓN JAVA · DEMOSTRACIÓN",title,"Consulta de ejemplo. Creación, edición y publicación pendientes de contratos de escritura."));
        var list=node("section","rose-card-list");
        for(var name:announcements?new String[]{"Bienvenidos a la unidad de patrones","Recordatorio del proyecto"}:
                new String[]{"Proyecto de unidad","Práctica de programación orientada a objetos"}){
            list.add(node("article","panel",text("span","eyebrow","DEV-204 · EJEMPLO"),text("h2","",name),
                    text("p","",announcements?"Mensaje sintético del curso de demostración.":"Evaluación sintética. Fecha de ejemplo: 18/06/2025."),
                    button("Ver detalle →","secondary",()->PreviewDialogs.info(name,"Contenido de ejemplo, sin datos académicos reales. No se ha publicado ni enviado nada al backend."))));
        }
        add(list);
    }
}
