package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.*;
import pe.monitorcampus.web.ui.CourseCard;
import pe.monitorcampus.web.ui.QuickLinks;
import static pe.monitorcampus.web.ui.Elements.*;

public class DashboardPanel extends Div {
    public DashboardPanel(PreviewRole role, PreviewState state) {
        setClassName("page fade-up");
        var title=switch(role) {
            case STUDENT -> "¡Hola, Alex! Bienvenido nuevamente.";
            case TEACHER -> "Buenos días, María.";
            case ADMIN -> "Resumen del campus";
        };
        var intro=heading(role==PreviewRole.STUDENT?"MI ESPACIO ACADÉMICO":role==PreviewRole.TEACHER?"PANEL DOCENTE":"VISIÓN INSTITUCIONAL",
                title,"Periodo 2025-I · Vista previa con datos sintéticos del diseño de Rose.");
        intro.add(node("div","date-card",icon("calendar"),node("div","",text("small","","FECHA DE EJEMPLO"),text("b","","Martes, 17 de junio"))));
        add(intro);
        add(new QuickLinks(role));
        var metrics=node("section","metrics-grid",
                metric("courses",role==PreviewRole.TEACHER?"Cursos asignados":"Cursos de ejemplo",String.valueOf(DemoCatalog.courses(role).size()),"Periodo 2025-I","violet"),
                metric("grade",role==PreviewRole.ADMIN?"Usuarios demo":"Promedio demo",role==PreviewRole.ADMIN?"6":"16.8","Ejemplo visual; sin Oracle","teal"),
                metric("attendance","Asistencia demo",role==PreviewRole.TEACHER?"89%":"92%","No representa asistencia real","amber"),
                metric("clock","Actividades demo",String.valueOf(state.tasks(role).size()),"Sin entregas reales","graphite"));
        add(metrics);
        if(role==PreviewRole.TEACHER) add(node("section","teacher-feature",node("div","",
                text("span","eyebrow light","PRÓXIMA SESIÓN · EJEMPLO"),text("h2","","Fundamentos de programación"),
                text("p","","Programación Java · DEV-204 · Sección A"),
                text("div","session-meta","17:00 — 18:30     ·     32 estudiantes     ·     LAB-04"),
                button("Administrar sesión →","light-button",()->PreviewShell.navigate(role,"calendario"))),
                photo("classroom","Docente guiando una clase de tecnología")));
        add(node("div","section-head",node("div","",text("span","eyebrow","CONTINÚA APRENDIENDO"),text("h2","","Mis cursos")),
                button("Ver todos →","text-button",()->PreviewShell.navigate(role,"cursos"))));
        var courses=node("section","course-grid"+(role==PreviewRole.TEACHER?" teacher-courses":""));
        for(var c:DemoCatalog.courses(role)) courses.add(new CourseCard(c,()->PreviewShell.course(role,c.id())));
        add(courses);
        var activities=node("section","panel rose-card-list",text("span","eyebrow","ORGANIZA TU SEMANA"),text("h2","","Próximas actividades"));
        state.tasks(role).forEach(task->activities.add(button(task.title()+" · "+task.deadline()+" →","course-button",()->PreviewShell.navigate(role,role==PreviewRole.ADMIN?"cursos":"actividades"))));
        var chart=node("section","panel",text("span","eyebrow","EVOLUCIÓN · DATOS SINTÉTICOS"),text("h2","","Rendimiento del periodo"));
        var bars=node("div","rose-chart"); bars.getElement().setAttribute("role","img");
        bars.getElement().setAttribute("aria-label","Gráfica de ejemplo: 48, 62, 55, 73, 68, 84, 78, 91, 86, 96, 82, 94 por ciento");
        for(var value:new int[]{48,62,55,73,68,84,78,91,86,96,82,94}){var bar=node("span","");bar.getStyle().set("height",value+"%");bars.add(bar);}
        chart.add(bars);
        var recommendation=node("section","panel recommendation",node("div","rec-image",photo("database","Servidores de datos"),
                text("span","","RECOMENDADO PARA TI · EJEMPLO")),node("div","rec-copy",text("small","","BASE DE DATOS ORACLE"),
                text("h3","","Domina las consultas SQL avanzadas"),text("p","","Ejemplo de recomendación: repasa subconsultas antes de una evaluación. No se ha analizado tu rendimiento real."),
                button("Ver recomendación →","secondary full",()->PreviewShell.course(role,"oracle"))));
        add(node("section","lower-grid",activities,role==PreviewRole.STUDENT?recommendation:chart));
    }
    public static com.vaadin.flow.component.HtmlContainer metric(String icon,String label,String value,String detail,String tone) {
        var bar=node("span","");bar.getStyle().set("width",value.endsWith("%")?value:"68%");
        return node("div","metric-card",node("div","metric-icon "+tone,icon(icon)),
                node("div","metric-top",text("span","",label)),text("strong","",value),text("small","",detail),
                node("div","mini-line",bar));
    }
}
