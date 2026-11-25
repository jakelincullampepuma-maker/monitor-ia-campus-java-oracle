package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import pe.monitorcampus.web.preview.DemoCalendar;
import pe.monitorcampus.web.preview.DemoCatalog;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.preview.PreviewState;
import static pe.monitorcampus.web.ui.Elements.*;

public class CalendarPanel extends Div {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private YearMonth month = YearMonth.of(2026, 11);
    private LocalDate weekAnchor = LocalDate.of(2026, 11, 25);
    private String mode = "Mes";
    private final PreviewRole role;
    private final String courseScope;
    private final PreviewState state;
    private final com.vaadin.flow.component.HtmlContainer body = node("div", "");

    public CalendarPanel(PreviewRole role) {
        this(role, null, new PreviewState());
    }

    public CalendarPanel(PreviewRole role, String courseScope) {
        this(role, courseScope, new PreviewState());
    }

    public CalendarPanel(PreviewRole role, String courseScope, PreviewState state) {
        this.role = role;
        this.courseScope = courseScope;
        this.state = state;
        setClassName("page wb-page");

        add(heading("ORGANIZA TU SEMANA",
                role == PreviewRole.TEACHER ? "Sesiones" : "Calendario",
                "Agenda DEMO con vistas mensual, semanal y agenda. Las sesiones programadas aquí aparecen en el flujo de asistencia DEMO."));

        var tabs = node("nav", "rose-tabs");
        for (var view : new String[]{"Mes", "Semana", "Agenda"}) {
            var btn = button(view, view.equals(mode) ? "active" : "", () -> {});
            btn.addClickListener(e -> {
                tabs.getChildren().forEach(c -> c.getElement().getClassList().remove("active"));
                btn.addClassName("active");
                mode = view;
                render();
            });
            tabs.add(btn);
        }

        var toolbar = node("div", "rose-toolbar",
                button("← Anterior", "secondary", () -> {
                    if (mode.equals("Semana")) weekAnchor = weekAnchor.minusWeeks(1);
                    else month = month.minusMonths(1);
                    render();
                }),
                button("Noviembre 2026", "secondary", () -> {
                    month = YearMonth.of(2026, 11);
                    weekAnchor = LocalDate.of(2026, 11, 25);
                    render();
                }),
                button("Junio 2025 (fixtures)", "secondary", () -> {
                    month = YearMonth.of(2025, 6);
                    weekAnchor = LocalDate.of(2025, 6, 17);
                    render();
                }),
                button("Siguiente →", "secondary", () -> {
                    if (mode.equals("Semana")) weekAnchor = weekAnchor.plusWeeks(1);
                    else month = month.plusMonths(1);
                    render();
                }));

        if (role == PreviewRole.TEACHER) {
            toolbar.add(button("＋ Programar sesión DEMO", "primary", () -> {
                var helper = new RecordsPanel(role, true, courseScope, state);
                helper.openSessionDialog(null, this::render);
            }));
        }

        add(tabs, toolbar, body);
        render();
    }

    private void render() {
        body.removeAll();
        if (mode.equals("Semana")) {
            renderWeek();
        } else if (mode.equals("Agenda")) {
            renderAgenda();
        } else {
            renderMonth();
        }
    }

    private void renderMonth() {
        body.add(text("h2", "rose-calendar-head",
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")))));
        var grid = node("section", "rose-calendar");
        grid.getElement().setAttribute("aria-label", "Calendario mensual de demostración");
        for (var day : new String[]{"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"}) {
            grid.add(text("div", "rose-day-heading", day));
        }
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 0; i < offset; i++) grid.add(node("div", ""));

        var scheduled = state.sessions(role, courseScope);
        for (int number = 1; number <= month.lengthOfMonth(); number++) {
            var date = month.atDay(number);
            var cell = node("div", "", text("span", "", String.valueOf(number)));
            for (var event : DemoCalendar.events(role, courseScope, month)) {
                if (event.date().equals(date)) {
                    cell.add(button(event.title(), "", () -> PreviewDialogs.info("Sesión demo", event.detail())));
                }
            }
            for (var s : scheduled) {
                if (s.date().equals(date)) {
                    String label = s.startTime().format(TIME_FMT) + " · " + s.courseId().toUpperCase(Locale.ROOT);
                    cell.add(button(label, "", () -> PreviewDialogs.info(s.topic(),
                            "Fecha: " + s.date().format(DATE_FMT) + " · Inicio: " + s.startTime().format(TIME_FMT)
                                    + " · " + s.room() + " · " + (s.closed() ? "Cerrada" : "Abierta")
                                    + ". Registra asistencia DEMO desde la vista Asistencia.")));
                }
            }
            grid.add(cell);
        }
        body.add(grid);
    }

    private void renderWeek() {
        LocalDate monday = weekAnchor.with(DayOfWeek.MONDAY);
        LocalDate sunday = monday.plusDays(6);
        body.add(text("h2", "rose-calendar-head",
                "Semana del " + monday.format(DATE_FMT) + " al " + sunday.format(DATE_FMT)));

        var grid = node("section", "rose-calendar");
        String[] names = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};
        for (int i = 0; i < 7; i++) {
            LocalDate day = monday.plusDays(i);
            grid.add(text("div", "rose-day-heading", names[i] + " " + day.getDayOfMonth()));
        }
        var scheduled = state.sessions(role, courseScope);
        for (int i = 0; i < 7; i++) {
            LocalDate day = monday.plusDays(i);
            var cell = node("div", "");
            for (var event : DemoCalendar.events(role, courseScope, YearMonth.from(day))) {
                if (event.date().equals(day)) {
                    cell.add(button(event.title(), "", () -> PreviewDialogs.info("Sesión demo", event.detail())));
                }
            }
            for (var s : scheduled) {
                if (s.date().equals(day)) {
                    cell.add(button(s.startTime().format(TIME_FMT) + " · " + s.topic(), "",
                            () -> PreviewDialogs.info(s.topic(),
                                    s.date().format(DATE_FMT) + " · " + s.startTime().format(TIME_FMT) + " · " + s.room())));
                }
            }
            grid.add(cell);
        }
        body.add(grid);
    }

    private void renderAgenda() {
        var agenda = node("section", "agenda-view");
        var scheduled = state.sessions(role, courseScope);
        for (var s : scheduled) {
            String courseName = DemoCatalog.course(role, s.courseId())
                    .map(c -> c.code() + " · " + c.name()).orElse(s.courseId());
            agenda.add(button("", "", () -> PreviewDialogs.info(s.topic(),
                    courseName + " · " + s.date().format(DATE_FMT) + " · " + s.startTime().format(TIME_FMT)
                            + " · " + s.room() + " · " + (s.closed() ? "Sesión cerrada" : "Sesión abierta"))));
            var last = agenda.getChildren().reduce((a, b) -> b).orElseThrow();
            last.getElement().setText("");
            var dateBadge = node("div", "agenda-date",
                    text("b", "", String.valueOf(s.date().getDayOfMonth())),
                    text("small", "", s.date().format(DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("es"))).toUpperCase(Locale.ROOT)));
            var copy = node("div", "",
                    text("b", "", s.topic()),
                    text("small", "", courseName + " · " + s.startTime().format(TIME_FMT) + " · " + s.room()));
            ((com.vaadin.flow.component.HasComponents) last).add(dateBadge, copy);
        }
        for (var ev : DemoCalendar.events(role, courseScope, YearMonth.of(2025, 6))) {
            var item = button("", "", () -> PreviewDialogs.info(ev.title(), ev.detail()));
            item.add(node("div", "agenda-date delivery",
                    text("b", "", String.valueOf(ev.date().getDayOfMonth())),
                    text("small", "", "JUN")),
                    node("div", "", text("b", "", ev.title()), text("small", "", ev.detail())));
            agenda.add(item);
        }
        if (agenda.getChildren().findAny().isEmpty()) {
            body.add(empty("Agenda sin eventos", "No existen sesiones programadas en el ámbito seleccionado."));
        } else {
            body.add(agenda);
        }
    }
}
