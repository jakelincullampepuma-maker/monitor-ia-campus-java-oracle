package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import java.util.List;
import java.util.Locale;
import pe.monitorcampus.web.preview.*;
import pe.monitorcampus.web.ui.CourseCard;
import static pe.monitorcampus.web.ui.Elements.*;

public class CoursesPanel extends Div {
    private final PreviewRole role;
    private final PreviewState state;
    private final boolean enrollmentsMode;
    private final com.vaadin.flow.component.HtmlContainer cards = node("section", "course-grid");
    private final com.vaadin.flow.component.HtmlContainer enrollmentsBody = node("div", "");
    private String search = "", status = "Todos los estados";

    public CoursesPanel(PreviewRole role) {
        this(role, new PreviewState(), false);
    }

    public CoursesPanel(PreviewRole role, PreviewState state) {
        this(role, state, false);
    }

    public static CoursesPanel enrollments(PreviewRole role, PreviewState state) {
        return new CoursesPanel(role, state, true);
    }

    private CoursesPanel(PreviewRole role, PreviewState state, boolean enrollmentsMode) {
        this.role = role;
        this.state = state;
        this.enrollmentsMode = enrollmentsMode;
        setClassName("page wb-page fade-up");

        if (enrollmentsMode) {
            buildEnrollmentsView();
            return;
        }

        add(heading(role == PreviewRole.TEACHER ? "CURSOS ASIGNADOS" : role == PreviewRole.ADMIN ? "CATÁLOGO INSTITUCIONAL · DEMO" : "MIS MATRÍCULAS",
                role == PreviewRole.ADMIN ? "Cursos" : "Mis cursos",
                "Consulta contenidos, sesiones y progreso de los cursos de demostración."));

        var toolbar = node("div", "rose-toolbar",
                input("Buscar curso", "Buscar por código o nombre…", value -> {
                    search = value;
                    render();
                }),
                choice("Estado del curso", value -> {
                    status = value;
                    render();
                }, "Todos los estados", "Activo", "Finalizado"));

        if (role == PreviewRole.ADMIN) {
            toolbar.add(button("＋ Nuevo curso DEMO", "primary", () -> openCourseDialog(null)));
        }

        add(toolbar, cards);
        render();
        add(notice("Datos de demostración: los cursos reales (solo id, codigo, nombre, activo) todavía no están conectados."));
    }

    private void render() {
        cards.removeAll();
        if (role == PreviewRole.ADMIN) {
            String q = search.toLowerCase(Locale.ROOT);
            var filtered = state.adminCourses().stream()
                    .filter(c -> (c.name() + " " + c.code()).toLowerCase(Locale.ROOT).contains(q))
                    .filter(c -> status.equals("Todos los estados")
                            || (status.equals("Activo") && c.active())
                            || (status.equals("Finalizado") && !c.active()))
                    .toList();
            filtered.forEach(c -> {
                var asCatalog = new DemoCatalog.Course(c.id(), c.code(), c.name(), c.teacher(), c.photo(),
                        c.progress(), c.students(), c.schedule(), c.description());
                Runnable open = () -> {
                    if (DemoCatalog.course(role, c.id()).isPresent()) PreviewShell.course(role, c.id());
                    else PreviewDialogs.info(c.code() + " · " + c.name(),
                            "Curso agregado en modo DEMO temporal. " + c.description());
                };
                cards.add(node("div", "",
                        new CourseCard(asCatalog, open),
                        node("div", "wb-course-extras",
                                text("p", "", c.description()),
                                text("span", "", c.active() ? "Estado DEMO: Activo" : "Estado DEMO: Finalizado"),
                                node("div", "",
                                        button("Editar", "text-button", () -> openCourseDialog(c)),
                                        button(c.active() ? "Finalizar" : "Reactivar", "text-button", () -> {
                                            state.setAdminCourseActive(role, c.id(), !c.active());
                                            render();
                                        })))));
            });
            if (filtered.isEmpty()) {
                cards.add(empty("Sin cursos para este filtro", "Prueba otro nombre o estado. No se consulta Oracle."));
            }
            return;
        }

        var filtered = DemoCatalog.search(role, search, !status.equals("Finalizado"));
        filtered.forEach(c -> cards.add(node("div", "",
                new CourseCard(c, () -> PreviewShell.course(role, c.id())),
                node("div", "wb-course-extras", text("p", "", c.description()), text("span", "", c.schedule())))));
        if (filtered.isEmpty()) {
            cards.add(empty("Sin cursos para este filtro", "Prueba otro nombre o estado. No se consulta Oracle."));
        }
    }

    private void openCourseDialog(PreviewState.DemoCourse existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Editar curso DEMO" : "Nuevo curso DEMO");
        dialog.setWidth("min(540px, calc(100vw - 32px))");

        TextField code = new TextField("Código");
        code.setPlaceholder("Ej. SW-305");
        code.setRequiredIndicatorVisible(true);
        code.setWidthFull();

        TextField name = new TextField("Nombre del curso");
        name.setPlaceholder("Ej. Desarrollo de Software");
        name.setRequiredIndicatorVisible(true);
        name.setWidthFull();

        TextField teacher = new TextField("Docente DEMO");
        teacher.setPlaceholder("Ej. María Torres");
        teacher.setRequiredIndicatorVisible(true);
        teacher.setWidthFull();

        TextField schedule = new TextField("Horario referencial DEMO");
        schedule.setPlaceholder("Ej. Mié · 07:00–08:30 · LAB-04");
        schedule.setWidthFull();

        TextField description = new TextField("Descripción breve DEMO");
        description.setWidthFull();

        if (editing) {
            code.setValue(existing.code());
            name.setValue(existing.name());
            teacher.setValue(existing.teacher());
            schedule.setValue(existing.schedule());
            description.setValue(existing.description());
        }

        Div form = new Div(code, name, teacher, schedule, description);
        form.setClassName("wb-form wb-form-grid");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button(editing ? "Guardar curso DEMO" : "Crear curso DEMO", e -> {
            try {
                state.saveAdminCourse(role, editing ? existing.id() : null,
                        code.getValue(), name.getValue(), teacher.getValue(),
                        schedule.getValue(), description.getValue());
                dialog.close();
                render();
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Validación de curso", ex.getMessage());
            }
        });
        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    // ==================== MATRÍCULAS DEMO (ADMIN) ====================

    private void buildEnrollmentsView() {
        add(heading("GESTIÓN INSTITUCIONAL · DEMO", "Matrículas",
                "Registro visual DEMO de matrículas estudiante–curso. Cambios temporales en memoria, sin persistencia Oracle."));

        if (role != PreviewRole.ADMIN) {
            add(empty("Acceso restringido", "La gestión de matrículas corresponde únicamente al rol visual Administrador."));
            return;
        }

        add(node("div", "rose-toolbar",
                input("Buscar matrícula", "Buscar por estudiante, correo o curso…", value -> {
                    search = value;
                    renderEnrollments();
                }),
                choice("Estado de matrícula", value -> {
                    status = value;
                    renderEnrollments();
                }, "Todos los estados", "Activa", "Retirada"),
                button("＋ Nueva matrícula DEMO", "primary", this::openEnrollmentDialog)),
                enrollmentsBody);
        renderEnrollments();
    }

    private void renderEnrollments() {
        enrollmentsBody.removeAll();
        String q = search.toLowerCase(Locale.ROOT);
        var list = state.enrollments(role).stream()
                .filter(e -> (e.studentName() + " " + e.studentEmail() + " " + e.courseId()).toLowerCase(Locale.ROOT).contains(q))
                .filter(e -> status.equals("Todos los estados")
                        || (status.equals("Activa") && e.active())
                        || (status.equals("Retirada") && !e.active()))
                .toList();

        enrollmentsBody.add(node("div", "wb-toolbar",
                text("span", "eyebrow", "MATRÍCULAS DEMO: " + list.size())));

        if (list.isEmpty()) {
            enrollmentsBody.add(empty("Sin matrículas para este filtro", "Prueba otro término o crea una matrícula DEMO."));
            return;
        }

        var table = node("table", "rose-table",
                text("caption", "", "Matrículas sintéticas · Gestión temporal"),
                RecordsPanel.row(true, List.of("Estudiante DEMO", "Correo DEMO", "Curso", "Periodo", "Estado", "Acción")));
        for (var e : list) {
            String courseLabel = state.adminCourses().stream()
                    .filter(c -> c.id().equals(e.courseId()))
                    .map(c -> c.code() + " · " + c.name())
                    .findFirst().orElse(e.courseId());
            var tr = RecordsPanel.row(false, List.of(
                    e.studentName(), e.studentEmail(), courseLabel, e.period(),
                    e.active() ? "Activa" : "Retirada"));
            tr.add(node("td", "", button(e.active() ? "Retirar" : "Reactivar", "text-button", () -> {
                state.setEnrollmentActive(role, e.id(), !e.active());
                renderEnrollments();
            })));
            table.add(tr);
        }
        enrollmentsBody.add(node("div", "rose-table-wrap", table),
                notice("Modo DEMO: las matrículas aquí creadas se pierden al recargar y no modifican Oracle."));
    }

    private void openEnrollmentDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Nueva matrícula DEMO");
        dialog.setWidth("min(520px, calc(100vw - 32px))");

        TextField student = new TextField("Nombre del estudiante");
        student.setPlaceholder("Ej. Estudiante demo 5");
        student.setRequiredIndicatorVisible(true);
        student.setWidthFull();

        TextField email = new TextField("Correo DEMO");
        email.setPlaceholder("estudiante5@demo.invalid");
        email.setRequiredIndicatorVisible(true);
        email.setWidthFull();

        ComboBox<PreviewState.DemoCourse> course = new ComboBox<>("Curso DEMO");
        var available = state.adminCourses();
        course.setItems(available);
        course.setItemLabelGenerator(c -> c.code() + " · " + c.name());
        course.setWidthFull();
        if (!available.isEmpty()) course.setValue(available.getFirst());

        TextField period = new TextField("Periodo académico DEMO");
        period.setValue("2026-II");
        period.setWidthFull();

        Div form = new Div(student, email, course, period);
        form.setClassName("wb-form wb-form-grid");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button("Registrar matrícula DEMO", e -> {
            try {
                state.createEnrollment(role, student.getValue(), email.getValue(),
                        course.getValue() == null ? null : course.getValue().id(), period.getValue());
                dialog.close();
                renderEnrollments();
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Validación de matrícula", ex.getMessage());
            }
        });
        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }
}
