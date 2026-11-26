package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import pe.monitorcampus.web.preview.*;
import static pe.monitorcampus.web.ui.Elements.*;

public class CourseDetailPanel extends Div {

    public CourseDetailPanel(
            PreviewRole role,
            DemoCatalog.Course course,
            PreviewState state
    ) {
        setClassName("page course-page fade-up");

        add(button("← Volver a mis cursos", "back-link",
                        () -> PreviewShell.navigate(role, "cursos")),
                node("section", "course-hero",
                        photo(course.photo(), "Curso " + course.name()),
                        node("div", "hero-overlay"),
                        node("div", "hero-content",
                                text("span", "", course.code()),
                                text("h1", "", course.name()),
                                text("p", "", "Docente: " + course.teacher()
                                        + " · Periodo 2025-I · Datos demo"))));

        var body = node("div", "");

        Runnable home = () -> {
            body.removeAll();
            body.add(node("section", "course-layout",
                    node("div", "course-main",
                            node("div", "welcome-card",
                                    text("span", "eyebrow", "BIENVENIDO AL CURSO"),
                                    text("h2", "", "Aprende a construir software sólido y escalable"),
                                    text("p", "", course.description())),
                            unit("01", "Introducción y entorno",
                                    "Recorrido de demostración"),
                            unit("02", "Conceptos y práctica",
                                    "Los materiales reales requieren contrato"),
                            unit("03", "Proyecto y evaluación",
                                    "Sin carga de archivos ni entregas reales")),
                    node("aside", "class-panel",
                            text("span", "eyebrow", "TU PRÓXIMA CLASE · EJEMPLO"),
                            text("h2", "", course.name()),
                            text("p", "", course.schedule()),
                            button("Ver asistencia →", "primary", () -> {
                                body.removeAll();
                                body.add(new RecordsPanel(role, true, course.id(), state));
                            }),
                            text("p", "class-note",
                                    "Flujo DEMO: sin cámara real ni biometría."))));
        };

        var tabs = node("nav", "rose-tabs");

        tab(tabs, "Inicio", true, home);
        tab(tabs, "Contenido", false, () -> {
            body.removeAll();
            body.add(unit("01", "Contenido de ejemplo", course.description()));
        });
        tab(tabs, "Materiales", false, () -> {
            body.removeAll();
            body.add(empty("Materiales pendientes",
                    "Los materiales y las descargas todavía no están disponibles."));
        });

        if (role != PreviewRole.ADMIN) {
            tab(tabs, "Actividades", false, () -> {
                body.removeAll();
                body.add(new KanbanPanel(role, state, course.id()));
            });

            tab(tabs, "Calificaciones", false, () -> {
                body.removeAll();
                body.add(new RecordsPanel(role, false, course.id(), state));
            });
        }

        tab(tabs, "Asistencia", false, () -> {
            body.removeAll();
            body.add(new RecordsPanel(role, true, course.id(), state));
        });

        tab(tabs, role == PreviewRole.TEACHER ? "Sesiones" : "Calendario",
                false, () -> {
                    body.removeAll();
                    body.add(new CalendarPanel(role, course.id(), state));
                });

        if (role == PreviewRole.TEACHER) {
            tab(tabs, "Estudiantes", false, () -> {
                body.removeAll();
                body.add(new PeoplePanel(role, state));
            });
        }

        tab(tabs, "Evaluaciones", false, () -> {
            body.removeAll();
            body.add(new ResourcesPanel(role, false, course.id(), state));
        });

        tab(tabs, "Anuncios", false, () -> {
            body.removeAll();
            body.add(new ResourcesPanel(role, true, course.id(), state));
        });

        add(tabs, body);
        home.run();
    }

    private void tab(
            com.vaadin.flow.component.HtmlContainer tabs,
            String title,
            boolean selected,
            Runnable action
    ) {
        var tabButton = button(title, selected ? "active" : "", () -> {});
        tabButton.addClickListener(event -> {
            tabs.getChildren().forEach(component ->
                    component.getElement().getClassList().remove("active"));
            tabButton.addClassName("active");
            action.run();
        });
        tabs.add(tabButton);
    }

    private com.vaadin.flow.component.Component unit(
            String number,
            String title,
            String description
    ) {
        return node("details", "panel rose-unit",
                node("summary", "",
                        text("b", "", number + " · " + title)),
                text("p", "", description));
    }
}