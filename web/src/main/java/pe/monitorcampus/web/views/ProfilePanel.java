package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.PreviewRole;
import static pe.monitorcampus.web.ui.Elements.*;

public class ProfilePanel extends Div {
    public ProfilePanel(PreviewRole role,boolean settings){
        setClassName("page wb-page");
        add(heading("MI ESPACIO",settings?"Configuración":"Mi perfil","Datos de demostración. Sin edición de identidad real, contraseñas o biometría."));
        add(node("section","panel rose-profile",text("span","rose-avatar",role.initials()),text("h2","",role.displayName()),
                text("p","",role.label()+" · Perfil sintético")));
        var body=node("div","rose-card-list");
        Runnable academic=()->{body.removeAll();body.add(empty("Datos académicos de ejemplo","Periodo 2025-I. La identidad académica real deberá proceder del backend autenticado."));};
        Runnable security=()->{body.removeAll();body.add(empty("Seguridad pendiente de integración","Cambio de contraseña, recuperación, registro facial e historial de acceso requieren servicios verificados. No se solicitan contraseñas ni se guardan imágenes."));};
        add(node("nav","rose-tabs",button("Datos académicos","",academic),button("Seguridad","",security)),body);
        if(settings)security.run();else academic.run();
    }
}
