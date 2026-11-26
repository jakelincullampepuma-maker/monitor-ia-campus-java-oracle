package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import java.util.Locale;
import pe.monitorcampus.web.preview.*;
import static pe.monitorcampus.web.ui.Elements.*;

public class KanbanPanel extends Div {
    private final PreviewRole role;
    private final PreviewState state;
    private final String courseScope;
    private String search = "";
    private final com.vaadin.flow.component.HtmlContainer board = node("section", "rose-kanban");
    private final com.vaadin.flow.component.HtmlContainer teacherBox = node("div", "");

    public KanbanPanel(PreviewRole role, PreviewState state, String courseScope) {
        this.role = role;
        this.state = state;
        this.courseScope = courseScope;
        setClassName("page wb-page");
        add(heading("ORGANIZA TU APRENDIZAJE",
                role == PreviewRole.STUDENT ? "Mi Kanban" : "Actividades",
                role == PreviewRole.STUDENT
                        ? "Los cambios personales y entregas DEMO solo viven en esta pestaña. No se suben archivos reales ni se modifican registros oficiales."
                        : "Gestiona actividades DEMO del curso asignado en borrador o publicadas. Sin escritura real en Oracle."));

        var toolbar = node("div", "rose-toolbar",
                input("Buscar actividad", "Buscar actividad…", value -> {
                    search = value;
                    render();
                }));
        if (role == PreviewRole.TEACHER) {
            toolbar.add(button("＋ Nueva actividad DEMO", "primary", () -> openActivityDialog(null)));
        }
        add(toolbar);
        if (role == PreviewRole.TEACHER) {
            add(teacherBox, notice("Modo DEMO: borradores y publicación docente temporales en memoria hasta acordar contratos de escritura I1."));
        } else {
            add(board);
        }
        render();
    }

    private void render() {
        if (role == PreviewRole.TEACHER) {
            renderTeacherActivities();
            return;
        }
        board.removeAll();
        for (var status : PreviewState.PERSONAL_STATES) {
            var column = node("div", "rose-kanban-column", text("h2", "", status));
            for (var task : state.tasks(role)) {
                if ((courseScope != null && !courseScope.equals(task.courseId()))
                        || !task.title().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))
                        || !state.personalState(task).equals(status)) continue;

                var submission = state.submission(task.id());
                var card = node("article", "rose-task",
                        text("small", "", DemoCatalog.course(role, task.courseId()).orElseThrow().code()),
                        text("h3", "", task.title()),
                        text("small", "", task.deadline()),
                        button("Ver instrucciones →", "text-button", () -> PreviewDialogs.info(
                                task.title(),
                                "Actividad sintética. Consulta el enunciado, organiza tu trabajo y registra una entrega visual DEMO sin subir archivos reales.")));

                if (submission.isPresent()) {
                    card.add(text("span", "status complete", "Entregado DEMO · " + submission.get().simulatedFileName()));
                }
                card.add(button(submission.isPresent() ? "Ver / actualizar entrega DEMO" : "Entregar actividad DEMO",
                        "secondary", () -> openSubmissionDialog(task)));

                var options = new java.util.ArrayList<String>();
                options.add(status);
                PreviewState.PERSONAL_STATES.stream().filter(s -> !s.equals(status)).forEach(options::add);
                card.add(choice("Estado personal de " + task.title(), value -> {
                    state.movePersonal(role, task.id(), value);
                    render();
                }, options.toArray(String[]::new)));

                column.add(card);
            }
            board.add(column);
        }
    }

    private void renderTeacherActivities() {
        teacherBox.removeAll();
        String q = search.toLowerCase(Locale.ROOT);
        var list = state.teacherActivities(role, courseScope).stream()
                .filter(a -> (a.title() + " " + a.description()).toLowerCase(Locale.ROOT).contains(q))
                .toList();
        if (list.isEmpty()) {
            teacherBox.add(empty("Sin actividades DEMO", "Crea una actividad con «＋ Nueva actividad DEMO» o cambia el texto de búsqueda."));
            return;
        }
        var cards = node("section", "rose-card-list");
        for (var a : list) {
            String code = DemoCatalog.course(role, a.courseId()).map(DemoCatalog.Course::code).orElse(a.courseId());
            cards.add(node("article", "panel",
                    node("div", "demo-rec-meta",
                            text("span", "eyebrow", code + " · " + a.deadline()),
                            text("span", a.published() ? "status complete" : "status",
                                    a.published() ? "Publicada DEMO" : "Borrador DEMO")),
                    text("h2", "", a.title()),
                    text("p", "", a.description()),
                    node("div", "demo-inline-actions",
                            button("Editar", "secondary", () -> openActivityDialog(a)),
                            button(a.published() ? "Pasar a borrador" : "Publicar DEMO", "primary", () -> {
                                state.saveTeacherActivity(role, a.id(), a.courseId(), a.title(),
                                        a.description(), a.deadline(), !a.published());
                                render();
                            }))));
        }
        teacherBox.add(cards);
    }

    private void openActivityDialog(PreviewState.DemoActivity existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Editar actividad DEMO" : "Nueva actividad DEMO");
        dialog.setWidth("min(520px, calc(100vw - 32px))");

        var assigned = DemoCatalog.courses(role);
        ComboBox<DemoCatalog.Course> courseField = new ComboBox<>("Curso asignado");
        courseField.setItems(assigned);
        courseField.setItemLabelGenerator(c -> c.code() + " · " + c.name());
        courseField.setWidthFull();
        courseField.setValue(assigned.getFirst());

        TextField title = new TextField("Título de la actividad");
        title.setRequiredIndicatorVisible(true);
        title.setWidthFull();

        TextField desc = new TextField("Instrucciones breves");
        desc.setWidthFull();

        TextField deadline = new TextField("Fecha límite DEMO");
        deadline.setPlaceholder("Ej. 30 nov · 23:59");
        deadline.setRequiredIndicatorVisible(true);
        deadline.setWidthFull();

        Checkbox published = new Checkbox("Publicar inmediatamente (DEMO)", editing && existing.published());

        if (editing) {
            title.setValue(existing.title());
            desc.setValue(existing.description());
            deadline.setValue(existing.deadline());
        }

        Div form = new Div(courseField, title, desc, deadline, published);
        form.setClassName("wb-form wb-form-grid");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button("Guardar actividad DEMO", e -> {
            try {
                state.saveTeacherActivity(role, editing ? existing.id() : null,
                        courseField.getValue().id(), title.getValue(),
                        desc.getValue(), deadline.getValue(), Boolean.TRUE.equals(published.getValue()));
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

    private void openSubmissionDialog(PreviewState.Task task) {
        var existing = state.submission(task.id());
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Entrega DEMO · " + task.title());
        dialog.setWidth("min(520px, calc(100vw - 32px))");

        var uploadPlaceholder = node("div", "wb-upload-pending",
                icon("document"),
                text("b", "", "Adjuntos reales deshabilitados en modo DEMO"),
                text("span", "", "No se suben ni almacenan archivos en el servidor. Escribe un nombre de archivo simulado para probar la interfaz."));

        TextField fileName = new TextField("Nombre de archivo simulado (DEMO)");
        fileName.setPlaceholder("Ej. proyecto-patrones-v1.pdf");
        fileName.setRequiredIndicatorVisible(true);
        fileName.setWidthFull();

        TextField comment = new TextField("Comentario de entrega DEMO");
        comment.setPlaceholder("Opcional: notas para el docente");
        comment.setWidthFull();

        if (existing.isPresent()) {
            fileName.setValue(existing.get().simulatedFileName());
            comment.setValue(existing.get().comment());
        }

        Div form = new Div(uploadPlaceholder, fileName, comment);
        form.setClassName("wb-form");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button("Registrar entrega DEMO", e -> {
            try {
                state.saveStudentSubmission(role, task.id(), fileName.getValue(), comment.getValue());
                dialog.close();
                render();
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Validación de entrega", ex.getMessage());
            }
        });
        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }
}
