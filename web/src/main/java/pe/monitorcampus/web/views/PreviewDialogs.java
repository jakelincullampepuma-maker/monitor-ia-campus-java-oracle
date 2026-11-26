package pe.monitorcampus.web.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dialog.Dialog;
import static pe.monitorcampus.web.ui.Elements.*;

public final class PreviewDialogs {
    private PreviewDialogs() {}
    public static void info(String title, String detail) { show(title,text("p","",detail)); }
    public static void show(String title, Component content) {
        var dialog = new Dialog(); dialog.setHeaderTitle(title);
        dialog.setWidth("min(640px, calc(100vw - 32px))"); dialog.add(content);
        dialog.getFooter().add(button("Cerrar","secondary",dialog::close)); dialog.open();
    }
}
