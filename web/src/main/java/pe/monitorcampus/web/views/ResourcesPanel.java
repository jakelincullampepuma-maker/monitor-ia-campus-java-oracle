package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import pe.monitorcampus.web.preview.DemoCatalog;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.preview.PreviewState;
import static pe.monitorcampus.web.ui.Elements.*;

public class ResourcesPanel extends Div {
    private final PreviewRole role;
    private final boolean announcements;
    private final String courseScope;
    private final PreviewState state;
    private final com.vaadin.flow.component.HtmlContainer list = node("section", "rose-card-list");

    public ResourcesPanel(boolean announcements) {
        this(PreviewRole.TEACHER, announcements, null, new PreviewState());
    }

    public ResourcesPanel(PreviewRole role, boolean announcements, String courseScope, PreviewState state) {
        this.role = role;
        this.announcements = announcements;
        this.courseScope = courseScope;
        this.state = state;
        setClassName("page wb-page");

        String title = announcements ? "Anuncios" : "Evaluaciones";
        String eyebrow = courseScope == null
                ? "CURSOS ASIGNADOS · DEMOSTRACIÓN"
                : DemoCatalog.course(role, courseScope).map(c -> c.code() + " · " + c.name()).orElse("CURSO · DEMO");

        add(heading(eyebrow, title,
                role == PreviewRole.TEACHER
                        ? "Crea, edita y publica en modo DEMO temporal. Sin persistencia en backend."
                        : "Consulta de ejemplo en solo lectura. Sin datos académicos reales."));

        if (role == PreviewRole.TEACHER) {
            add(node("div", "rose-toolbar",
                    button(announcements ? "＋ Nuevo anuncio DEMO" : "＋ Nueva evaluación DEMO",
                            "primary", () -> openDialog(null)),
                    text("span", "wb-source-badge", "BORRADOR / PUBLICACIÓN DEMO")));
        }

        add(list);
        render();
    }

    private void render() {
        list.removeAll();
        var items = state.resources(role, announcements, courseScope);
        if (items.isEmpty()) {
            list.add(empty(announcements ? "Sin anuncios DEMO" : "Sin evaluaciones DEMO",
                    "No hay registros para el curso seleccionado."));
            return;
        }

        for (var item : items) {
            String code = DemoCatalog.course(role, item.courseId()).map(DemoCatalog.Course::code).orElse("DEMO");
            var actions = node("div", "demo-inline-actions",
                    button("Ver detalle →", "secondary", () -> PreviewDialogs.info(
                            item.title(),
                            item.body() + " Fecha referencial: " + item.dateLabel()
                                    + ". Contenido DEMO, sin envío al backend.")));
            if (role == PreviewRole.TEACHER) {
                actions.add(button("Editar", "text-button", () -> openDialog(item)),
                        button(item.published() ? "Pasar a borrador" : "Publicar DEMO", "text-button", () -> {
                            state.saveResource(role, item.id(), item.courseId(), announcements,
                                    item.title(), item.body(), item.dateLabel(), !item.published());
                            render();
                        }));
            }

            list.add(node("article", "panel",
                    node("div", "demo-rec-meta",
                            text("span", "eyebrow", code + " · " + item.dateLabel()),
                            text("span", item.published() ? "status complete" : "status",
                                    item.published() ? "Publicada DEMO" : "Borrador DEMO")),
                    text("h2", "", item.title()),
                    text("p", "", item.body()),
                    actions));
        }
    }

    private void openDialog(PreviewState.DemoResourceItem existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle((editing ? "Editar " : "Nuevo ") + (announcements ? "anuncio DEMO" : "evaluación DEMO"));
        dialog.setWidth("min(520px, calc(100vw - 32px))");

        var assigned = DemoCatalog.courses(role);
        ComboBox<DemoCatalog.Course> courseField = new ComboBox<>("Curso asignado");
        courseField.setItems(assigned);
        courseField.setItemLabelGenerator(c -> c.code() + " · " + c.name());
        courseField.setWidthFull();
        courseField.setValue(assigned.getFirst());

        TextField title = new TextField("Título");
        title.setRequiredIndicatorVisible(true);
        title.setWidthFull();

        TextField body = new TextField("Descripción / contenido");
        body.setRequiredIndicatorVisible(true);
        body.setWidthFull();

        TextField dateLabel = new TextField("Fecha de referencia DEMO");
        dateLabel.setPlaceholder("Ej. 28/11/2026");
        dateLabel.setWidthFull();

        Checkbox published = new Checkbox("Publicar inmediatamente (DEMO)", editing && existing.published());

        if (editing) {
            title.setValue(existing.title());
            body.setValue(existing.body());
            dateLabel.setValue(existing.dateLabel());
        } else {
            dateLabel.setValue("28/11/2026");
        }

        Div form = new Div(courseField, title, body, dateLabel, published);
        form.setClassName("wb-form wb-form-grid");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button("Guardar DEMO", e -> {
            try {
                state.saveResource(role, editing ? existing.id() : null,
                        courseField.getValue().id(), announcements,
                        title.getValue(), body.getValue(), dateLabel.getValue(),
                        Boolean.TRUE.equals(published.getValue()));
                dialog.close();
                render();
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Validación", ex.getMessage());
            }
        });
        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }
}
