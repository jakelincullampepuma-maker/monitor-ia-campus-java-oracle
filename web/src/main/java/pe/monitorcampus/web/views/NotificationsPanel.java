package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.PreviewState;
import static pe.monitorcampus.web.ui.Elements.*;

public class NotificationsPanel extends Div {
    private final PreviewState state; private boolean onlyUnread;
    private final com.vaadin.flow.component.HtmlContainer list=node("section","rose-card-list");
    public NotificationsPanel(PreviewState state){
        this.state=state;setClassName("page");
        add(heading("TU CAMPUS AL DÍA","Notificaciones","Avisos sintéticos. Marcar como leído afecta únicamente esta pestaña."),
                node("div","rose-toolbar",choice("Filtrar notificaciones",value->{onlyUnread=value.equals("Sin leer");render();},"Todas","Sin leer"),
                        button("Marcar todas como leídas","secondary",()->{for(int i=0;i<3;i++)state.markRead(i);render();})),list);render();
    }
    private void render(){
        list.removeAll();var titles=new String[]{"Nueva actividad en Programación Java","Calificación de SQL disponible · Ejemplo","Clase de IA reprogramada · Ejemplo"};
        for(int i=0;i<titles.length;i++){
            int id=i;if(onlyUnread&&state.isRead(id))continue;
            list.add(node("article","panel"+(state.isRead(id)?" rose-read":""),text("h2","",titles[id]),
                    text("p","",state.isRead(id)?"Leída en esta vista previa":"Sin leer · Datos demo"),
                    button("Marcar como leída","text-button",()->{state.markRead(id);render();})));
        }
        if(list.getChildren().findAny().isEmpty())list.add(empty("Estás al día","No quedan notificaciones demo sin leer."));
    }
}
