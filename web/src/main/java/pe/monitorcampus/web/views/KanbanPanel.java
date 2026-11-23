package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.*;
import static pe.monitorcampus.web.ui.Elements.*;

public class KanbanPanel extends Div {
    private final PreviewRole role;private final PreviewState state;private final String courseScope;
    private String search="";
    private final com.vaadin.flow.component.HtmlContainer board=node("section","rose-kanban");
    public KanbanPanel(PreviewRole role,PreviewState state,String courseScope){
        this.role=role;this.state=state;this.courseScope=courseScope;setClassName("page wb-page");
        add(heading("ORGANIZA TU APRENDIZAJE",role==PreviewRole.STUDENT?"Mi Kanban":"Actividades",
                "Los cambios personales solo viven en esta pestaña. No modifican el estado oficial ni envían entregas."));
        add(node("div","rose-toolbar",input("Buscar actividad","Buscar actividad…",value->{search=value;render();})),board);
        if(role==PreviewRole.TEACHER) add(notice("Creación, borradores y publicación docente pendientes de contrato. No se simula una escritura académica real."));
        render();
    }
    private void render(){
        board.removeAll();
        for(var status:PreviewState.PERSONAL_STATES){
            var column=node("div","rose-kanban-column",text("h2","",status));
            for(var task:state.tasks(role)){
                if((courseScope!=null&&!courseScope.equals(task.courseId()))||!task.title().toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT))||
                        !(role==PreviewRole.STUDENT?state.personalState(task):PreviewState.PERSONAL_STATES.getFirst()).equals(status))continue;
                var card=node("article","rose-task",text("small","",DemoCatalog.course(role,task.courseId()).orElseThrow().code()),
                        text("h3","",task.title()),text("small","",task.deadline()),
                        button("Ver instrucciones →","text-button",()->PreviewDialogs.info(task.title(),"Actividad sintética. Consulta el enunciado, organiza tu trabajo y cambia tu estado personal. No se adjuntan ni envían archivos.")));
                if(role==PreviewRole.STUDENT){
                    var options=new java.util.ArrayList<String>(); options.add(status);
                    PreviewState.PERSONAL_STATES.stream().filter(s->!s.equals(status)).forEach(options::add);
                    card.add(choice("Estado personal de "+task.title(),value->{state.movePersonal(role,task.id(),value);render();},options.toArray(String[]::new)));
                }
                column.add(card);
            }
            board.add(column);
        }
    }
}
