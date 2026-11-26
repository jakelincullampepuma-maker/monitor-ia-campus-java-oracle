package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import pe.monitorcampus.web.preview.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import static pe.monitorcampus.web.ui.Elements.*;

/** Academic records & attendance DEMO workflow. Teacher schedules sessions; student registers via DEMO camera dialog. */
public class RecordsPanel extends Div {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final PreviewRole role;
    private final boolean attendance;
    private final String courseScope;
    private final PreviewState state;
    private final com.vaadin.flow.component.HtmlContainer content = node("div", "");
    private String selected = "Todos mis cursos";

    public RecordsPanel(PreviewRole role, boolean attendance, String courseScope) {
        this(role, attendance, courseScope, new PreviewState());
    }

    public RecordsPanel(PreviewRole role, boolean attendance, String courseScope, PreviewState state) {
        this.role = role;
        this.attendance = attendance;
        this.courseScope = courseScope;
        this.state = state;
        setClassName("page wb-page");

        String desc = attendance
                ? (role == PreviewRole.TEACHER
                    ? "Programa tus clases DEMO. Los estudiantes registran su asistencia desde su panel (≤15 min: PRESENTE, >15 min: TARDANZA, al cierre sin registro: AUSENTE)."
                    : "Registra tu asistencia DEMO en las clases programadas. ≤15 min desde inicio: PRESENTE; >15 min: TARDANZA; sin registro al cierre: AUSENTE.")
                : (role == PreviewRole.TEACHER
                    ? "Libro de calificaciones DEMO (escala 0–20). La nota pendiente se distingue claramente de 0. Sin persistencia real."
                    : "Solo lectura de datos sintéticos. Ninguna nota o asistencia se publica ni se modifica.");

        add(heading(role == PreviewRole.STUDENT ? "EXPEDIENTE PERSONAL · EJEMPLO" : "CURSOS ASIGNADOS · EJEMPLO",
                attendance ? (role == PreviewRole.STUDENT ? "Mi asistencia" : "Asistencia")
                        : (role == PreviewRole.STUDENT ? "Mis calificaciones" : "Calificaciones"),
                desc));

        var toolbar = node("div", "rose-toolbar");
        if (courseScope == null) {
            var options = new java.util.ArrayList<String>();
            options.add("Todos mis cursos");
            DemoCatalog.courses(role).forEach(c -> options.add(c.name()));
            toolbar.add(choice("Filtrar por curso", value -> {
                selected = value;
                render();
            }, options.toArray(String[]::new)));
        }
        if (attendance && role == PreviewRole.TEACHER) {
            toolbar.add(button("＋ Programar sesión DEMO", "primary", () -> openSessionDialog(null)));
        }
        toolbar.add(text("span", "wb-source-badge", "DATOS DE DEMOSTRACIÓN"));
        add(toolbar, content);
        render();
    }

    private void render() {
        content.removeAll();
        var courses = DemoCatalog.courses(role).stream()
                .filter(c -> (courseScope == null || c.id().equals(courseScope))
                        && (selected.equals("Todos mis cursos") || c.name().equals(selected)))
                .toList();
        if (courses.isEmpty()) {
            content.add(empty("Sin registros", "No hay coincidencias con el filtro de demostración."));
            return;
        }

        if (!attendance && role == PreviewRole.STUDENT) {
            var cards = node("section", "grade-course-grid");
            for (var c : courses) {
                cards.add(node("article", "grade-course-card", photo(c.photo(), ""),
                        node("div", "",
                                text("small", "", c.code()),
                                text("h3", "", c.name()),
                                text("p", "", c.teacher()),
                                node("div", "grade-average",
                                        text("span", "", "Promedio demo"),
                                        text("strong", "", DemoRecords.average(c.id()) == null
                                                ? "—" : DemoRecords.average(c.id()).toPlainString())),
                                text("span", "status", c.id().equals("ia") ? "Pendiente de publicación" : "Ejemplo publicado"),
                                button("Ver mis evaluaciones →", "secondary full", () -> showGrades(c)))));
            }
            content.add(cards);
        } else if (attendance) {
            renderAttendanceWorkflow(courses);
        } else {
            renderTeacherGradebook(courses);
        }
    }

    // ==================== FLUJO DE ASISTENCIA DEMO ====================

    private void renderAttendanceWorkflow(List<DemoCatalog.Course> courses) {
        var allowedIds = courses.stream().map(DemoCatalog.Course::id).toList();
        var scheduled = state.sessions(role, courseScope).stream()
                .filter(s -> allowedIds.contains(s.courseId()))
                .toList();

        if (role == PreviewRole.STUDENT) {
            content.add(node("div", "section-head",
                    node("div", "",
                            text("span", "eyebrow", "CLASES PROGRAMADAS POR EL DOCENTE · DEMO"),
                            text("h2", "", "Registra tu asistencia"))));

            if (scheduled.isEmpty()) {
                content.add(empty("Sin clases programadas",
                        "Cuando tu docente programe una sesión en este curso, aparecerá aquí tu tarjeta para registrar asistencia."));
            } else {
                var grid = node("section", "demo-session-grid");
                for (var s : scheduled) {
                    String courseName = DemoCatalog.course(role, s.courseId())
                            .map(c -> c.code() + " · " + c.name()).orElse(s.courseId());
                    String status = state.studentSessionStatus(s);
                    var checkIn = state.studentCheckIn(s.id());
                    String badgeClass = statusBadgeClass(status);

                    var card = node("article", "panel demo-session-card",
                            node("div", "demo-rec-meta",
                                    text("small", "", courseName),
                                    text("span", badgeClass, status)),
                            text("h3", "", s.topic()),
                            text("p", "", "Fecha: " + s.date().format(DATE_FMT)
                                    + " · Inicio: " + s.startTime().format(TIME_FMT)
                                    + " · " + s.room()),
                            text("small", "", s.closed()
                                    ? "Estado de sesión: Cerrada (la ausencia aplica al cierre si no se registró)."
                                    : "Estado de sesión: Abierta · Tolerancia 15 min (" + s.startTime().format(TIME_FMT)
                                        + "–" + s.startTime().plusMinutes(15).format(TIME_FMT) + " = PRESENTE)."));

                    if (checkIn.isPresent()) {
                        card.add(text("small", "demo-checkin-info",
                                "Registrado a las " + checkIn.get().registeredAt().format(TIME_FMT)
                                        + " · Estado DEMO: " + checkIn.get().status()));
                    } else if (!s.closed()) {
                        card.add(button("Registrar asistencia", "primary", () -> openCameraDemoDialog(s, courseName)));
                    }
                    grid.add(card);
                }
                content.add(grid);
            }
        } else if (role == PreviewRole.TEACHER) {
            content.add(node("div", "section-head",
                    node("div", "",
                            text("span", "eyebrow", "SESIONES PROGRAMADAS · DEMO"),
                            text("h2", "", "Clases habilitadas para registro del estudiante"))));

            if (scheduled.isEmpty()) {
                content.add(empty("Sin sesiones programadas",
                        "Usa «＋ Programar sesión DEMO» para crear una clase. Aparecerá como tarjeta en el panel del estudiante."));
            } else {
                var grid = node("section", "demo-session-grid");
                for (var s : scheduled) {
                    String courseName = DemoCatalog.course(role, s.courseId())
                            .map(c -> c.code() + " · " + c.name()).orElse(s.courseId());
                    var checkIn = state.studentCheckIn(s.id());
                    String studentResult = state.studentSessionStatus(s);

                    var actions = node("div", "demo-inline-actions",
                            button("Editar sesión", "secondary", () -> openSessionDialog(s)));
                    if (!s.closed()) {
                        actions.add(button("Cerrar sesión", "secondary", () -> {
                            state.closeSession(role, s.id());
                            render();
                        }));
                    }

                    grid.add(node("article", "panel demo-session-card",
                            node("div", "demo-rec-meta",
                                    text("small", "", courseName),
                                    text("span", s.closed() ? "status" : "status complete",
                                            s.closed() ? "Sesión cerrada" : "Sesión abierta")),
                            text("h3", "", s.topic()),
                            text("p", "", "Fecha: " + s.date().format(DATE_FMT)
                                    + " · Inicio: " + s.startTime().format(TIME_FMT)
                                    + " (" + s.durationMinutes() + " min) · " + s.room()),
                            text("small", "", checkIn.isPresent()
                                    ? "Último registro DEMO: " + checkIn.get().studentName()
                                        + " a las " + checkIn.get().registeredAt().format(TIME_FMT)
                                        + " (" + checkIn.get().status() + ")"
                                    : "Sin registro de estudiante aún (" + studentResult + ")"),
                            actions));
                }
                content.add(grid);
            }
        }

        // Tabla histórica consolidada (sesiones DEMO + fixtures base)
        var table = node("table", "rose-table",
                text("caption", "", "Historial de asistencia DEMO (PRESENTE / TARDANZA / AUSENTE)"),
                row(true, List.of("Curso", "Fecha", "Sesión", "Estado DEMO", "Hora registro")));
        int count = 0;

        for (var s : scheduled) {
            String courseName = DemoCatalog.course(role, s.courseId()).map(DemoCatalog.Course::name).orElse(s.courseId());
            var checkIn = state.studentCheckIn(s.id());
            if (checkIn.isPresent() || s.closed()) {
                String st = state.studentSessionStatus(s);
                String time = checkIn.map(c -> c.registeredAt().format(TIME_FMT)).orElse("—");
                table.add(attendanceRow(courseName, s.date().format(DATE_FMT), s.topic(), st, time));
                count++;
            }
        }
        for (var c : courses) {
            for (var a : DemoRecords.attendance(role, c.id())) {
                table.add(attendanceRow(c.name(), a.date(), a.session(), a.state().toUpperCase(), a.time()));
                count++;
            }
        }
        if (count == 0) {
            content.add(empty("Sin registros de asistencia", "No hay sesiones cerradas ni registros en los fixtures del curso seleccionado."));
        } else {
            content.add(node("div", "rose-table-wrap", table));
        }
        content.add(notice("Flujo DEMO: el docente programa la sesión y el estudiante registra asistencia mediante verificación visual DEMO. El reconocimiento facial real corresponde a I3 + I1."));
    }

    private com.vaadin.flow.component.HtmlContainer attendanceRow(
            String course, String date, String session, String stateLabel, String time) {
        var tr = node("tr", "");
        tr.add(text("td", "", course), text("td", "", date), text("td", "", session),
                node("td", "", text("span", statusBadgeClass(stateLabel), stateLabel)),
                text("td", "", time));
        return tr;
    }

    private String statusBadgeClass(String status) {
        if ("PRESENTE".equalsIgnoreCase(status)) return "status complete";
        if ("TARDANZA".equalsIgnoreCase(status)) return "status demo-pill-late";
        if ("AUSENTE".equalsIgnoreCase(status)) return "status urgent";
        return "status";
    }

    private void openCameraDemoDialog(PreviewState.ScheduledSession session, String courseName) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Registrar asistencia · Verificación visual DEMO");
        dialog.setWidth("min(560px, calc(100vw - 32px))");

        LocalTime start = session.startTime();
        LocalTime tOnTime = start;
        LocalTime tWithin8 = start.plusMinutes(8);
        LocalTime tLimit15 = start.plusMinutes(15);
        LocalTime tLate16 = start.plusMinutes(16);

        ComboBox<LocalTime> simTime = new ComboBox<>("Hora de registro simulada (regla 15 min)");
        simTime.setItems(tOnTime, tWithin8, tLimit15, tLate16);
        simTime.setItemLabelGenerator(t -> {
            String preview = PreviewState.computeAttendanceStatus(start, t, false);
            return t.format(TIME_FMT) + " → " + preview;
        });
        simTime.setValue(tWithin8);
        simTime.setWidthFull();

        var cameraPlaceholder = node("div", "wb-emoscan-video demo-camera-compact",
                node("div", "",
                        icon("camera"),
                        text("b", "", "Vista previa DEMO de cámara (desactivada)"),
                        text("p", "", "No se activa la cámara ni se capturan rostros. Integración facial real pendiente de I3 (Fabián) + I1.")));

        var info = node("div", "wb-form",
                text("p", "", courseName + " · " + session.date().format(DATE_FMT)
                        + " · Inicio " + start.format(TIME_FMT) + " · " + session.room()),
                cameraPlaceholder,
                simTime);

        dialog.add(info);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button confirm = new Button("Simular registro DEMO", e -> {
            try {
                var checkIn = state.registerStudentAttendance(role, session.id(), simTime.getValue());
                dialog.close();
                render();
                PreviewDialogs.info("Asistencia DEMO registrada",
                        "Hora simulada: " + checkIn.registeredAt().format(TIME_FMT)
                                + " · Resultado calculado: " + checkIn.status()
                                + ". Registro temporal en memoria; sin envío a Oracle ni biometría.");
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("No se pudo registrar", ex.getMessage());
            }
        });
        confirm.addClassName("primary");
        dialog.getFooter().add(cancel, confirm);
        dialog.open();
    }

    public void openSessionDialog(PreviewState.ScheduledSession existing) {
        openSessionDialog(existing, this::render);
    }

    public void openSessionDialog(PreviewState.ScheduledSession existing, Runnable onSaved) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Editar sesión DEMO" : "Programar nueva clase DEMO");
        dialog.setWidth("min(560px, calc(100vw - 32px))");

        ComboBox<DemoCatalog.Course> courseField = new ComboBox<>("Curso asignado");
        var assigned = DemoCatalog.courses(role);
        courseField.setItems(assigned);
        courseField.setItemLabelGenerator(c -> c.code() + " · " + c.name());
        courseField.setWidthFull();
        courseField.setValue(editing
                ? assigned.stream().filter(c -> c.id().equals(existing.courseId())).findFirst().orElse(assigned.getFirst())
                : assigned.getFirst());

        TextField topic = new TextField("Tema de la clase");
        topic.setPlaceholder("Ej. Desarrollo de Software · Arquitectura");
        topic.setWidthFull();
        topic.setRequiredIndicatorVisible(true);
        if (editing) topic.setValue(existing.topic());

        DatePicker date = new DatePicker("Fecha");
        date.setWidthFull();
        date.setValue(editing ? existing.date() : LocalDate.of(2026, 11, 25));

        TimePicker startTime = new TimePicker("Hora de inicio");
        startTime.setWidthFull();
        startTime.setValue(editing ? existing.startTime() : LocalTime.of(7, 0));

        TextField room = new TextField("Aula o modalidad");
        room.setPlaceholder("Ej. LAB-04");
        room.setWidthFull();
        room.setValue(editing ? existing.room() : "LAB-04");

        Div form = new Div(courseField, topic, date, startTime, room);
        form.setClassName("wb-form wb-form-grid");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button(editing ? "Guardar cambios DEMO" : "Programar clase DEMO", e -> {
            try {
                state.saveSession(role,
                        editing ? existing.id() : null,
                        courseField.getValue() == null ? null : courseField.getValue().id(),
                        topic.getValue(), date.getValue(), startTime.getValue(), 90, room.getValue());
                dialog.close();
                if (onSaved != null) onSaved.run();
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Datos incompletos", ex.getMessage());
            }
        });
        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    // ==================== LIBRO DE CALIFICACIONES DOCENTE DEMO ====================

    private void renderTeacherGradebook(List<DemoCatalog.Course> courses) {
        var allowedIds = courses.stream().map(DemoCatalog.Course::id).toList();
        var entries = state.grades(role, courseScope).stream()
                .filter(g -> allowedIds.contains(g.courseId()))
                .toList();

        var table = node("table", "rose-table",
                text("caption", "", "Libro de calificaciones DEMO · Validación 0–20 (Pendiente ≠ 0)"),
                row(true, List.of("Curso", "Estudiante DEMO", "Evaluación", "Nota DEMO", "Publicación", "Acción")));

        for (var entry : entries) {
            String courseName = DemoCatalog.course(role, entry.courseId()).map(DemoCatalog.Course::name).orElse(entry.courseId());
            String scoreLabel = entry.score() == null ? "Pendiente" : entry.score().toPlainString();
            String scoreClass = entry.score() == null ? "status" : "status complete";
            var tr = node("tr", "");
            tr.add(text("td", "", courseName),
                    text("td", "", entry.studentName()),
                    text("td", "", entry.evaluation()),
                    node("td", "", text("span", scoreClass, scoreLabel)),
                    text("td", "", entry.published() ? "Publicada DEMO" : "Borrador DEMO"),
                    node("td", "", role == PreviewRole.TEACHER
                            ? button("Calificar", "text-button", () -> openGradeDialog(entry))
                            : button("Ver detalle", "text-button", () -> PreviewDialogs.info("Nota DEMO",
                                entry.evaluation() + ": " + scoreLabel + ". Solo lectura."))));
            table.add(tr);
        }
        content.add(node("div", "rose-table-wrap", table));
        content.add(notice("Modo DEMO: los cambios de calificación viven únicamente en esta pestaña. Dejar la nota vacía la conserva como «Pendiente» y nunca la convierte en 0."));
    }

    private void openGradeDialog(PreviewState.DemoGradeEntry entry) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Calificar · " + entry.studentName() + " (DEMO)");
        dialog.setWidth("min(480px, calc(100vw - 32px))");

        TextField scoreField = new TextField("Nota (0 a 20 · vacío = Pendiente)");
        scoreField.setPlaceholder("Ej. 16.5 o vacío para Pendiente");
        scoreField.setWidthFull();
        if (entry.score() != null) scoreField.setValue(entry.score().toPlainString());

        Checkbox published = new Checkbox("Marcar como publicada (DEMO)", entry.published());

        Div form = new Div(text("p", "", "Evaluación: " + entry.evaluation()), scoreField, published);
        form.setClassName("wb-form");
        dialog.add(form);

        Button cancel = new Button("Cancelar", e -> dialog.close());
        Button save = new Button("Guardar nota DEMO", e -> {
            try {
                String raw = scoreField.getValue() == null ? "" : scoreField.getValue().strip();
                BigDecimal parsed = raw.isEmpty() ? null : new BigDecimal(raw);
                state.updateDemoGrade(role, entry.id(), parsed, Boolean.TRUE.equals(published.getValue()));
                dialog.close();
                render();
            } catch (NumberFormatException ex) {
                PreviewDialogs.info("Formato inválido", "Ingresa un número válido entre 0 y 20, o deja vacío para Pendiente.");
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Validación de nota", ex.getMessage());
            }
        });
        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void showGrades(DemoCatalog.Course course) {
        var table = node("table", "rose-table", row(true, List.of("Evaluación demo", "Nota", "Estado")));
        if (!course.id().equals("ia")) {
            table.add(row(false, List.of("Práctica de unidad", "18", "Publicada · ejemplo")),
                    row(false, List.of("Proyecto", "16.8", "Publicada · ejemplo")));
        } else {
            table.add(row(false, List.of("Evaluación", "—", "Pendiente")));
        }
        PreviewDialogs.show(course.name(), node("div", "rose-table-wrap", table));
    }

    public static com.vaadin.flow.component.HtmlContainer row(boolean header, List<String> values) {
        var row = node("tr", "");
        values.forEach(value -> row.add(text(header ? "th" : "td", "", value)));
        return row;
    }
}
