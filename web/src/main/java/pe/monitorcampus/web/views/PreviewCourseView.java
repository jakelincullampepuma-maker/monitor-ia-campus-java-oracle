package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.*;
import pe.monitorcampus.web.preview.*;
import static pe.monitorcampus.web.ui.Elements.*;

@Route("preview/:role/curso/:courseId")
@PageTitle("Monitor IA Campus · Curso de demostración")
public class PreviewCourseView extends Div implements BeforeEnterObserver {
    private final PreviewPolicy policy;private final PreviewState state;
    public PreviewCourseView(PreviewPolicy policy,PreviewState state){this.policy=policy;this.state=state;}
    @Override public void beforeEnter(BeforeEnterEvent event){
        removeAll();if(!policy.enabled()){event.rerouteTo(LoginView.class);return;}
        var role=PreviewRole.parse(event.getRouteParameters().get("role").orElse(""));
        if(role.isEmpty()){event.rerouteTo(LoginView.class);return;}
        var course=DemoCatalog.course(role.get(),event.getRouteParameters().get("courseId").orElse(""));
        if(course.isEmpty()){
            add(new PreviewShell(role.get(),"cursos",empty("Curso no disponible","El curso no pertenece al ámbito visual seleccionado.")));return;
        }
        add(new PreviewShell(role.get(),"curso",new CourseDetailPanel(role.get(),course.get(),state)));
    }
}
