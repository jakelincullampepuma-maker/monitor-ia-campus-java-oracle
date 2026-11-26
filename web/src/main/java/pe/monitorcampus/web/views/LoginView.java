package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import pe.monitorcampus.web.preview.PreviewPolicy;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.ui.Elements;
import static pe.monitorcampus.web.ui.Elements.*;

@Route("")
@PageTitle("Monitor IA Campus · Acceso")
public class LoginView extends Div {
    public LoginView(PreviewPolicy policy) {
        setClassName("cinema-login");
        var backdrop=node("div","cinema-backdrop",photo("java",""),photo("classroom",""));
        backdrop.getElement().getChild(0).getClassList().add("visible");
        add(backdrop,node("div","cinema-grade"));
        add(node("header","cinema-header",
                node("div","cinema-wordmark", icon("courses"), node("div","",
                        text("strong","","MONITOR IA CAMPUS"), text("small","","APRENDIZAJE SIN LÍMITES")), text("b","","3.0")),
                text("span","cinema-secure","Tu próximo capítulo comienza aquí")));
        add(node("section","cinema-story", text("div","cinema-overline","EL CAMPUS DE TU PRÓXIMA VERSIÓN"),
                node("h1","", text("span","","El aprendizaje"),text("span","","evoluciona"),text("span","","contigo.")),
                text("p","","Una plataforma inteligente que conecta aprendizaje, tecnología e innovación."),
                node("div","cinema-story-bottom",text("span","","01 / CONECTA"),text("span","","02 / APRENDE"),text("span","","03 / TRANSFORMA"))));
        var access = node("section","cinema-access");
        access.getElement().setAttribute("aria-label","Acceso institucional pendiente");
        access.add(text("div","cinema-access-top","ACCESO INSTITUCIONAL"),node("h2","",text("span","","Tu futuro,"),node("br",""),text("span","","a un paso.")),
                text("p","cinema-intro","Ingresa y continúa donde lo dejaste."));
        var identifier = new Input(); identifier.setPlaceholder("Usuario académico");
        identifier.setAriaLabel("Usuario académico"); identifier.setEnabled(false);
        identifier.getElement().setAttribute("autocomplete","off");
        var password = new Input(); password.setType("password"); password.setPlaceholder("Contraseña");
        password.setAriaLabel("Contraseña"); password.setEnabled(false);
        // Disabled inputs deliberately never synchronize real credentials to this visual prototype.
        access.add(node("label","cinema-field",text("span","","Usuario académico"),identifier),
                node("label","cinema-field",text("span","","Contraseña"),password));
        var login = button("Ingresar al campus →","cinema-submit",()->{}); login.setEnabled(false);
        access.add(login, text("p","rose-login-pending","El acceso institucional todavía no está disponible. No introduzcas credenciales."));
        access.add(button("¿Olvidaste tu contraseña?","cinema-forgot",()->
                PreviewDialogs.info("Recuperación pendiente","El equipo debe acordar un canal verificado de recuperación. No se ha enviado ningún correo.")));
        if (policy.enabled()) {
            var preview = node("div","rose-preview-selector",text("b","","VISTA PREVIA · SIN AUTENTICACIÓN"),
                    text("p","","Explora datos sintéticos. Elegir un rol no concede permisos reales."));
            for (var role : PreviewRole.values()) preview.add(button("Explorar · "+role.label(),"secondary full",()->
                    UI.getCurrent().navigate("preview/"+role.path()+"/inicio")));
            access.add(preview);
        } else access.add(text("p","rose-login-pending","Vista previa desactivada en esta configuración."));
        var scenes=node("div","cinema-scene");
        for(int i=0;i<2;i++){
            int index=i;scenes.add(button(i==0?"01":"02","",()->{
                for(int j=0;j<2;j++)backdrop.getElement().getChild(j).getClassList().remove("visible");
                backdrop.getElement().getChild(index).getClassList().add("visible");
            }));
        }
        var pause=button("Ⅱ","",()->{});pause.setAriaLabel("Pausar o reanudar animaciones");
        pause.addClickListener(event->{
            if(getClassNames().contains("motion-paused")){removeClassName("motion-paused");pause.setText("Ⅱ");}
            else{addClassName("motion-paused");pause.setText("▷");}
        });scenes.add(pause);
        scenes.add(text("small","","Aprender haciendo · Selección manual"));
        add(access,node("footer","cinema-footer",scenes,text("span","","MONITOR IA CAMPUS · 2026"),
                button("Estado de preparación","cinema-forgot",()->UI.getCurrent().navigate("preparacion"))));
    }
}
