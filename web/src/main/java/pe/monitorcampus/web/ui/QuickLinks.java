package pe.monitorcampus.web.ui;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.views.PreviewShell;
import static pe.monitorcampus.web.ui.Elements.*;

public class QuickLinks extends Div {
    public QuickLinks(PreviewRole role) {
        setClassName("rose-quick-links");
        if(role==PreviewRole.STUDENT){
            add(link(role,"kanban","document","Mi Kanban","Organiza tu semana"),
                    link(role,"emoscan","face","EmoScan","Exploración responsable"),
                    link(role,"asistente","spark","Asistente IA","Tu apoyo académico"));
        } else if(role==PreviewRole.TEACHER){
            add(link(role,"actividades","document","Actividades","Organiza tu curso"),
                    link(role,"asistencia","attendance","Asistencia","Consulta tu sesión"),
                    link(role,"indicadores","activity","Indicadores","Explora tus módulos"));
        } else add(link(role,"usuarios","users","Usuarios","Directorio demo"),
                link(role,"cursos","courses","Cursos","Catálogo de ejemplo"),
                link(role,"auditoria","shield","Auditoría","Integración pendiente"));
    }
    private com.vaadin.flow.component.Component link(PreviewRole role,String path,String icon,String title,String detail){
        var result=button("","rose-quick-link",()->PreviewShell.navigate(role,path));
        result.add(node("span","rose-quick-icon",icon(icon)),node("span","",text("b","",title),text("small","",detail)),text("span","","›"));return result;
    }
}
