package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.PreviewRole;
import java.util.List;
import static pe.monitorcampus.web.ui.Elements.*;

public class PeoplePanel extends Div {
    private String query="";
    private final com.vaadin.flow.component.HtmlContainer content=node("div","");
    private final PreviewRole role;
    public PeoplePanel(PreviewRole role){
        this.role=role;setClassName("page wb-page");
        add(heading(role==PreviewRole.ADMIN?"GESTIÓN INSTITUCIONAL":"CURSO ASIGNADO · DEV-204",
                role==PreviewRole.ADMIN?"Usuarios":"Estudiantes","Personas sintéticas de la demostración. Sin CRUD real ni datos de Oracle."),
                node("div","rose-toolbar",input("Buscar persona demo","Buscar estudiante de ejemplo…",value->{query=value;render();})),content);
        render();
    }
    private void render(){
        content.removeAll();var table=node("table","rose-table",text("caption","","Directorio sintético · Solo lectura"),
                RecordsPanel.row(true,List.of("Persona demo","Rol visual","Estado demo","Curso demo","Detalle")));
        int matches=0;
        for(int i=1;i<=4;i++){
            String name="Estudiante demo "+i;
            if(!name.toLowerCase(java.util.Locale.ROOT).contains(query.toLowerCase(java.util.Locale.ROOT)))continue;
            matches++;var row=RecordsPanel.row(false,List.of(name,"Estudiante",i==4?"Inactivo":"Activo","DEV-204"));
            row.add(node("td","",button("Ver perfil","text-button",()->PreviewDialogs.info(name,"Perfil sintético de DEV-204. No se expone información personal ni se modifica matrícula, usuario o permisos."))));
            table.add(row);
        }
        if(matches==0)content.add(empty("Sin coincidencias","Prueba otro nombre en el directorio demo."));
        else content.add(node("div","rose-table-wrap",table));
        if(role==PreviewRole.ADMIN)content.add(notice("Crear, editar y desactivar usuarios requiere contratos y autorización backend. Estos controles no están habilitados."));
    }
}
