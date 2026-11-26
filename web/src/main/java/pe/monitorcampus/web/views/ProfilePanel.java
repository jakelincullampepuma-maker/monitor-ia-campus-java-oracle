package pe.monitorcampus.web.views;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.preview.PreviewState;
import static pe.monitorcampus.web.ui.Elements.*;

public class ProfilePanel extends Div {
    private final PreviewRole role;
    private final PreviewState state;
    private String activeTab;
    private final com.vaadin.flow.component.HtmlContainer body = node("div", "rose-card-list");

    public ProfilePanel(PreviewRole role, boolean settings) {
        this(role, settings, new PreviewState());
    }

    public ProfilePanel(PreviewRole role, boolean settings, PreviewState state) {
        this.role = role;
        this.state = state;
        this.activeTab = settings ? "Consentimiento IA y Seguridad" : "Datos académicos";
        setClassName("page wb-page");

        add(heading("MI ESPACIO",
                settings ? "Configuración" : "Mi perfil",
                "Formularios DEMO temporales. No se modifican credenciales reales, contraseñas ni biometría."));

        add(node("section", "panel rose-profile",
                text("span", "rose-avatar", role.initials()),
                text("h2", "", role.displayName()),
                text("p", "", role.label() + " · Perfil sintético · Alias DEMO: " + state.profilePrefs().displayAlias())));

        var tabs = node("nav", "rose-tabs");
        for (var tabName : new String[]{"Datos académicos", "Preferencias", "Consentimiento IA y Seguridad"}) {
            var btn = button(tabName, tabName.equals(activeTab) ? "active" : "", () -> {});
            btn.addClickListener(e -> {
                tabs.getChildren().forEach(c -> c.getElement().getClassList().remove("active"));
                btn.addClassName("active");
                activeTab = tabName;
                renderTab();
            });
            tabs.add(btn);
        }
        add(tabs, body);
        renderTab();
    }

    private void renderTab() {
        body.removeAll();
        var prefs = state.profilePrefs();
        if (activeTab.equals("Datos académicos")) {
            TextField alias = new TextField("Nombre visible DEMO");
            alias.setValue(prefs.displayAlias());
            alias.setMaxLength(80);
            alias.setWidthFull();

            TextField bio = new TextField("Interés académico DEMO");
            bio.setValue(prefs.academicBio());
            bio.setMaxLength(160);
            bio.setWidthFull();

            var saveBtn = button("Guardar perfil DEMO", "primary", () -> {
                try {
                    state.saveProfilePrefs(new PreviewState.DemoProfilePrefs(
                            alias.getValue(), bio.getValue(), prefs.language(),
                            prefs.emailAlerts(), prefs.weeklyDigest(),
                            prefs.consentPersonalization(), prefs.consentEmoScan(), prefs.consentFacial()));
                    PreviewDialogs.info("Perfil DEMO actualizado",
                            "Guardado únicamente en esta pestaña. La identidad académica real vendrá de GET /api/users/me (I1).");
                } catch (IllegalArgumentException ex) {
                    PreviewDialogs.info("Validación", ex.getMessage());
                }
            });

            body.add(node("section", "panel wb-form",
                    text("span", "eyebrow", "PERFIL ACADÉMICO · DEMO"),
                    text("h3", "", "Información editable de demostración"),
                    text("p", "", "Periodo referencial 2026-II · Rol visual: " + role.label() + "."),
                    alias, bio, saveBtn));
        } else if (activeTab.equals("Preferencias")) {
            ComboBox<String> lang = new ComboBox<>("Idioma preferido (DEMO)");
            lang.setItems("es-PE", "es-ES", "en-US");
            lang.setValue(prefs.language());
            lang.setWidthFull();

            Checkbox alerts = new Checkbox("Recibir notificaciones académicas (DEMO)", prefs.emailAlerts());
            Checkbox digest = new Checkbox("Resumen semanal de actividades (DEMO)", prefs.weeklyDigest());

            var saveBtn = button("Guardar preferencias DEMO", "primary", () -> {
                state.saveProfilePrefs(new PreviewState.DemoProfilePrefs(
                        prefs.displayAlias(), prefs.academicBio(),
                        lang.getValue() == null ? "es-PE" : lang.getValue(),
                        Boolean.TRUE.equals(alerts.getValue()),
                        Boolean.TRUE.equals(digest.getValue()),
                        prefs.consentPersonalization(), prefs.consentEmoScan(), prefs.consentFacial()));
                PreviewDialogs.info("Preferencias DEMO guardadas",
                        "Preferencias temporales actualizadas. La persistencia real corresponde a /api/v1/preferencias (I1).");
            });

            body.add(node("section", "panel wb-form",
                    text("span", "eyebrow", "PREFERENCIAS VOLUNTARIAS · DEMO"),
                    text("h3", "", "Configuración personal de demostración"),
                    lang, alerts, digest, saveBtn));
        } else {
            Checkbox personal = new Checkbox(
                    "Consentimiento DEMO: personalización y recomendaciones de materiales (voluntario)",
                    prefs.consentPersonalization());
            Checkbox emo = new Checkbox(
                    "Consentimiento DEMO: análisis personal en EmoScan (privado; nunca compartido con docentes/admin)",
                    prefs.consentEmoScan());
            Checkbox facial = new Checkbox(
                    "Consentimiento DEMO: verificación facial de asistencia (requiere integración I3 + política legal)",
                    prefs.consentFacial());

            var saveBtn = button("Actualizar consentimientos DEMO", "primary", () -> {
                state.saveProfilePrefs(new PreviewState.DemoProfilePrefs(
                        prefs.displayAlias(), prefs.academicBio(), prefs.language(),
                        prefs.emailAlerts(), prefs.weeklyDigest(),
                        Boolean.TRUE.equals(personal.getValue()),
                        Boolean.TRUE.equals(emo.getValue()),
                        Boolean.TRUE.equals(facial.getValue())));
                PreviewDialogs.info("Consentimientos DEMO guardados",
                        "Los tres consentimientos se gestionan por separado en memoria temporal. No se captura biometría ni se envían imágenes.");
            });

            body.add(node("section", "panel wb-form",
                    text("span", "eyebrow", "PRIVACIDAD Y CONSENTIMIENTOS IA · DEMO"),
                    text("h3", "", "Control granular de consentimiento"),
                    text("p", "", "Cada consentimiento es independiente y revocable. Cambio de contraseña y biometría real permanecen cerrados hasta integración I1/I3."),
                    personal, emo, facial, saveBtn),
                    notice("Seguridad real pendiente: no se solicitan contraseñas ni se registran datos biométricos en esta vista DEMO."));
        }
    }
}
