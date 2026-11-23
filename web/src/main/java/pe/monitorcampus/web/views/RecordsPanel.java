package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.*;
import java.util.List;
import static pe.monitorcampus.web.ui.Elements.*;

/** Read-only demo records. Teacher never sees courses outside the assigned fixture. */
public class RecordsPanel extends Div {
    private final PreviewRole role; private final boolean attendance; private final String courseScope;
    private final com.vaadin.flow.component.HtmlContainer content=node("div","");
    private String selected="Todos mis cursos";
    public RecordsPanel(PreviewRole role, boolean attendance, String courseScope) {
        this.role=role;this.attendance=attendance;this.courseScope=courseScope;setClassName("page wb-page");
        add(heading(role==PreviewRole.STUDENT?"EXPEDIENTE PERSONAL · EJEMPLO":"CURSOS ASIGNADOS · EJEMPLO",
                attendance?(role==PreviewRole.STUDENT?"Mi asistencia":"Asistencia"):(role==PreviewRole.STUDENT?"Mis calificaciones":"Calificaciones"),
                "Solo lectura de datos sintéticos. Ninguna nota o asistencia se publica ni se modifica."));
        var options=new java.util.ArrayList<String>();options.add("Todos mis cursos");
        DemoCatalog.courses(role).forEach(c->options.add(c.name()));
        add(node("div","rose-toolbar",choice("Filtrar por curso",value->{selected=value;render();},options.toArray(String[]::new)),
                text("span","wb-source-badge","DATOS DE DEMOSTRACIÓN")),content);render();
    }
    private void render(){
        content.removeAll();
        var courses=DemoCatalog.courses(role).stream().filter(c->(courseScope==null||c.id().equals(courseScope))&&
                (selected.equals("Todos mis cursos")||c.name().equals(selected))).toList();
        if(courses.isEmpty()){content.add(empty("Sin registros","No hay coincidencias con el filtro de demostración."));return;}
        if(!attendance && role==PreviewRole.STUDENT){
            var cards=node("section","grade-course-grid");
            for(var c:courses) cards.add(node("article","grade-course-card",photo(c.photo(),""),
                    node("div","",text("small","",c.code()),text("h3","",c.name()),text("p","",c.teacher()),
                            node("div","grade-average",text("span","","Promedio demo"),text("strong","",DemoRecords.average(c.id())==null?"—":DemoRecords.average(c.id()).toPlainString())),
                            text("span","status",c.id().equals("ia")?"Pendiente de publicación":"Ejemplo publicado"),
                            button("Ver mis evaluaciones →","secondary full",()->showGrades(c)))));
            content.add(cards);
        } else if(attendance){
            var table=node("table","rose-table",text("caption","","Registro de asistencia sintético"),
                    row(true,List.of("Curso","Fecha demo","Sesión","Estado demo","Hora demo")));
            int count=0;
            for(var c:courses)for(var a:DemoRecords.attendance(role,c.id())){
                table.add(row(false,List.of(c.name(),a.date(),a.session(),a.state(),a.time())));count++;
            }
            if(count==0)content.add(empty("Sin registros de asistencia","No hay sesiones en los fixtures del curso seleccionado."));
            else content.add(node("div","rose-table-wrap",table));
        } else {
            var table=node("table","rose-table",text("caption","",attendance?"Registro de asistencia sintético":"Libro docente de ejemplo"));
            table.add(row(true,attendance?List.of("Curso","Estudiante demo","Fecha","Estado","Detalle"):List.of("Curso","Estudiante demo","Evaluación","Nota","Detalle")));
            for(var c:courses){
                for(int i=0;i<(role==PreviewRole.TEACHER?3:1);i++){
                    var tr=node("tr", "");
                    for(var value:attendance?List.of(c.name(),"Estudiante demo "+(i+1),"10/06/2025",i==1?"Tardanza":"Presente"):
                            List.of(c.name(),"Estudiante demo "+(i+1),"Proyecto de unidad","17.4"))tr.add(text("td","",value));
                    tr.add(node("td","",button("Ver detalle","text-button",()->PreviewDialogs.info(attendance?"Asistencia demo":"Nota demo",
                            attendance?"Fecha: 10/06/2025. Estado: Presente. Ejemplo visual sin registro facial real.":"Proyecto de unidad: 17.4. La visibilidad y publicación real de notas sigue pendiente de aprobación."))));
                    table.add(tr);
                }
            }
            content.add(node("div","rose-table-wrap",table));
        }
    }
    private void showGrades(DemoCatalog.Course course){
        var table=node("table","rose-table",row(true,List.of("Evaluación demo","Nota","Estado")));
        if(!course.id().equals("ia")){
            table.add(row(false,List.of("Práctica de unidad","18","Publicada · ejemplo")),
                    row(false,List.of("Proyecto","16.8","Publicada · ejemplo")));
        }else table.add(row(false,List.of("Evaluación","—","Pendiente")));
        PreviewDialogs.show(course.name(),node("div","rose-table-wrap",table));
    }
    public static com.vaadin.flow.component.HtmlContainer row(boolean header,List<String> values){
        var row=node("tr","");values.forEach(value->row.add(text(header?"th":"td","",value)));return row;
    }
}
