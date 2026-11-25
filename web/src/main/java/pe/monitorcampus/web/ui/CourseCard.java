package pe.monitorcampus.web.ui;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.DemoCatalog.Course;
import static pe.monitorcampus.web.ui.Elements.*;

public class CourseCard extends Div {
    public CourseCard(Course course, Runnable open) {
        setClassName("course-card");
        var cover = node("div","course-image", photo(course.photo(),"Fotografía de "+course.name()),
                text("span","",course.code()),iconButton("more","Ver detalle de "+course.name(),"",open));
        var progress = node("div","progress",node("span",""));
        progress.getElement().getChild(0).getStyle().set("width",course.progress()+"%");
        var enter=button("Entrar al curso ","course-button",open);enter.add(text("span","","→"));
        add(cover, node("div","course-copy",text("small","",course.code()+" · Sección de ejemplo"),
                text("h3","",course.name()),text("p","",course.teacher()),
                node("div","progress-label",text("span","","Progreso demo"),text("b","",course.progress()+"%")),
                progress, node("div","next-line",icon("clock"),text("span","",course.schedule())),
                enter));
    }
}
