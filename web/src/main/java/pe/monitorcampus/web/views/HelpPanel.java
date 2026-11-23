package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import static pe.monitorcampus.web.ui.Elements.*;

public class HelpPanel extends Div {
    public HelpPanel(){
        setClassName("page wb-page");add(heading("ESTAMOS PARA AYUDARTE","Centro de ayuda","Guía de navegación de esta migración Java y sus límites actuales."));
        var list=node("section","rose-card-list");
        String[][] questions={{"¿Cómo exploro mis cursos?","Usa Mis cursos, busca por código o nombre y abre Entrar al curso. Las pestañas muestran contenidos y registros de ejemplo."},
                {"¿El selector de rol inicia una sesión?","No. Es una vista previa explícita. No se validan credenciales ni se crea un principal, token o permiso académico."},
                {"¿Qué ocurre con las notas y asistencia?","Solo se leen fixtures sintéticos. No se guardan cambios ni se llama a Oracle."},
                {"¿Se conectan los modelos de IA?","Todavía no. Los servicios, contratos y consentimiento deben acordarse con el equipo."}};
        for(var q:questions)list.add(node("details","panel",node("summary","",text("b","",q[0])),text("p","",q[1])));
        add(list);
    }
}
