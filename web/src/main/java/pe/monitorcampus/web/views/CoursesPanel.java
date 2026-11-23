package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.*;
import pe.monitorcampus.web.ui.CourseCard;
import static pe.monitorcampus.web.ui.Elements.*;

public class CoursesPanel extends Div {
    private final PreviewRole role;
    private final com.vaadin.flow.component.HtmlContainer cards=node("section","course-grid");
    private String search="", status="Todos los estados";
    public CoursesPanel(PreviewRole role) {
        this.role=role;setClassName("page wb-page fade-up");
        add(heading(role==PreviewRole.TEACHER?"CURSOS ASIGNADOS":"MIS MATRÍCULAS",role==PreviewRole.ADMIN?"Cursos":"Mis cursos",
                "Consulta contenidos, sesiones y progreso de los cursos de demostración."));
        add(node("div","rose-toolbar",input("Buscar curso","Buscar por código o nombre…",value->{search=value;render();}),
                choice("Estado del curso",value->{status=value;render();},"Todos los estados","Activo","Finalizado")));
        add(cards);render();
        add(notice("Datos de demostración: los cursos reales todavía no están conectados."));
    }
    private void render() {
        cards.removeAll();
        var filtered=DemoCatalog.search(role,search,!status.equals("Finalizado"));
        filtered.forEach(c->cards.add(node("div","",new CourseCard(c,()->PreviewShell.course(role,c.id())),
                node("div","wb-course-extras",text("p","",c.description()),text("span","",c.schedule())))));
        if(filtered.isEmpty())cards.add(empty("Sin cursos para este filtro","Prueba otro nombre o estado. No se consulta Oracle."));
    }
}
