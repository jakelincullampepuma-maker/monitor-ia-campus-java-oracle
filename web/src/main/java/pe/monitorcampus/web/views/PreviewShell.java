package pe.monitorcampus.web.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.*;
import static pe.monitorcampus.web.ui.Elements.*;

public class PreviewShell extends Div {
    public PreviewShell(PreviewRole role, String section, Component page) {
        setClassName("app-shell");
        var sidebar=node("aside","sidebar");
        var main=node("div","main-wrap");
        var overlay=button("Cerrar menú","mobile-overlay",()->sidebar.removeClassName("mobile-open"));
        overlay.setVisible(false);
        overlay.addClickListener(event->overlay.setVisible(false));
        Runnable closeMenu=()->{ sidebar.removeClassName("mobile-open"); overlay.setVisible(false); };
        var brand=node("div","brand brand-dark",node("span","brand-mark",node("span","")),
                node("div","",text("strong","","MONITOR IA"),text("small","","CAMPUS")));
        sidebar.add(node("div","side-head",brand,iconButton("menu","Contraer menú","",()->{
            boolean collapsed=sidebar.getClassNames().contains("collapsed");
            if(collapsed){sidebar.removeClassName("collapsed"); main.removeClassName("wide");}
            else{sidebar.addClassName("collapsed"); main.addClassName("wide");}
        })),node("div","role-chip",text("span","",role.initials()),node("div","",
                text("b","",role.displayName()),text("small","",role.label()+" · Demo"))));
        var nav=node("nav",""); nav.getElement().setAttribute("aria-label","Navegación de demostración");
        for(var item:PreviewNavigation.menu(role)){
            var link=button("", item.path().equals(section)?"active":"",()->navigate(role,item.path()));
            link.add(icon(item.icon()),text("span","",item.title()));
            if(item.path().equals(section)) link.getElement().setAttribute("aria-current","page");
            nav.add(link);
        }
        sidebar.add(nav,node("div","side-bottom",button("← Salir de la vista previa","",()->UI.getCurrent().navigate("")),text("small","","v3.0 · Sin sesión autenticada")));
        var title=PreviewNavigation.menu(role).stream().filter(i->i.path().equals(section)).map(PreviewNavigation.Item::title).findFirst().orElse("Detalle del curso");
        var mobile=iconButton("menu","Abrir menú","mobile-menu",()->{sidebar.addClassName("mobile-open");overlay.setVisible(true);});
        mobile.getElement().setAttribute("aria-controls","rose-sidebar"); sidebar.setId("rose-sidebar");
        sidebar.getElement().addEventListener("keydown",e->closeMenu.run()).setFilter("event.key === 'Escape'");
        var search=input("Buscar sección del campus","Buscar en el campus…",value->{});
        search.getElement().addEventListener("keydown",event->{
            var query=event.getEventData().get("element.value").asText().strip().toLowerCase(java.util.Locale.ROOT);
            if(query.isEmpty())return;
            var match=PreviewNavigation.menu(role).stream().filter(i->i.title().toLowerCase(java.util.Locale.ROOT).contains(query)).findFirst();
            if(match.isPresent())navigate(role,match.get().path());
            else PreviewDialogs.info("Sin coincidencias","Busca un módulo del menú de esta vista previa.");
        }).setFilter("event.key === 'Enter'").addEventData("element.value");
        main.add(node("header","topbar",mobile,node("div","breadcrumbs",text("span","","Campus"),text("b","","/"),text("strong","",title)),
                node("div","top-actions",node("div","search-box",icon("search"),search),text("span","rose-preview-pill","DEMO"),
                        iconButton("bell","Notificaciones demo","icon-button",()->PreviewDialogs.info("Notificaciones de ejemplo","Nueva actividad en Programación Java. No es un aviso del servidor.")),
                        button(role.initials()+" · "+role.label(),"avatar-button",()->navigate(role,"perfil")))));
        var banner=node("div","demo-banner",text("span","","ENTORNO DEMO"));
        banner.add(new com.vaadin.flow.component.Text(" Datos sintéticos. Sin autenticación, Oracle ni cambios reales."));
        var content=node("main","content",banner,
                node("div","access-scope",icon("shield"),text("span","","Ámbito visual: "+role.label()+". La seguridad real corresponde al backend.")),
                page);
        main.add(content); add(sidebar,overlay,main);
        var assistant=button("","chat-fab",()->PreviewDialogs.info("Asistente IA pendiente","El asistente todavía no está conectado. No se enviarán mensajes ni datos académicos."));
        assistant.add(icon("spark"),text("span","","Asistente IA"));assistant.setAriaLabel("Asistente IA pendiente");add(assistant);
    }
    public static void navigate(PreviewRole role,String section) { UI.getCurrent().navigate(PreviewNavigation.url(role,section)); }
    public static void course(PreviewRole role,String id) { UI.getCurrent().navigate("preview/"+role.path()+"/curso/"+id); }
}
