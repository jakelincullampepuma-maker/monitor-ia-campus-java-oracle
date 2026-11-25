package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.preview.PreviewState;
import pe.monitorcampus.web.preview.PreviewState.DemoUser;

import java.util.List;
import java.util.Locale;

import static pe.monitorcampus.web.ui.Elements.*;

public class PeoplePanel extends Div {

    private final PreviewRole role;
    private final PreviewState state;
    private final Div content = new Div();

    private String query = "";
    private String roleFilter = "Todos";
    private String statusFilter = "Todos";

    private final ComboBox<String> roleSelector = new ComboBox<>();
    private final ComboBox<String> statusSelector = new ComboBox<>();

    public PeoplePanel(PreviewRole role, PreviewState state) {
        this.role = role;
        this.state = state;

        setClassName("page wb-page");

        TextField search = new TextField();
        search.setPlaceholder("Buscar por nombre o correo...");
        search.setClearButtonVisible(true);
        search.setWidthFull();
        search.addValueChangeListener(event -> {
            query = event.getValue() == null ? "" : event.getValue();
            render();
        });

        var toolbar = node("div", "rose-toolbar", search);

        if (role == PreviewRole.ADMIN) {
            roleSelector.addClassName("people-filter-select");
            roleSelector.setPlaceholder("Todos los roles");
            roleSelector.setItems("Todos", "Estudiante", "Docente", "Administrador");
            roleSelector.setValue("Todos");
            roleSelector.addValueChangeListener(event -> {
                roleFilter = event.getValue() == null ? "Todos" : event.getValue();
                render();
            });

            statusSelector.addClassName("people-filter-select");
            statusSelector.setPlaceholder("Todos los estados");
            statusSelector.setItems("Todos", "Activo", "Inactivo");
            statusSelector.setValue("Todos");
            statusSelector.addValueChangeListener(event -> {
                statusFilter = event.getValue() == null ? "Todos" : event.getValue();
                render();
            });

            toolbar.add(roleSelector, statusSelector,
                    button("＋ Nuevo usuario", "primary", this::openCreateDialog));
        }

        String title = role == PreviewRole.ADMIN ? "Usuarios" : "Estudiantes";
        String eyebrow = role == PreviewRole.ADMIN
                ? "GESTIÓN INSTITUCIONAL"
                : "CURSO ASIGNADO · DEV-204";

        add(heading(eyebrow, title,
                "Directorio de demostración. Los registros son sintéticos y temporales."),
                toolbar, content);

        render();
    }

    private void render() {
        content.removeAll();

        List<DemoUser> users = state.people(role).stream()
                .filter(user -> {
                    String normalized = query.toLowerCase(Locale.ROOT);
                    return (user.name() + " " + user.email())
                            .toLowerCase(Locale.ROOT).contains(normalized);
                })
                .filter(user -> roleFilter.equals("Todos")
                        || user.role().equals(roleFilter))
                .filter(user -> statusFilter.equals("Todos")
                        || (user.active() ? "Activo" : "Inactivo").equals(statusFilter))
                .toList();

        content.add(node("div", "wb-toolbar",
                text("span", "eyebrow",
                        "REGISTROS DEMO: " + users.size())));

        if (users.isEmpty()) {
            content.add(empty("Sin coincidencias",
                    "Prueba con otro nombre, correo, rol o estado."));
            return;
        }

        var table = node("table", "rose-table",
                text("caption", "",
                        role == PreviewRole.ADMIN
                                ? "Usuarios sintéticos · Gestión temporal"
                                : "Estudiantes sintéticos · Solo lectura"),
                RecordsPanel.row(true, role == PreviewRole.ADMIN
                        ? List.of("Nombre", "Correo DEMO", "Rol", "Curso", "Estado", "Acciones")
                        : List.of("Estudiante", "Correo DEMO", "Estado", "Curso", "Detalle")));

        for (DemoUser user : users) {
            String course = courseName(user.courseId());
            String status = user.active() ? "Activo" : "Inactivo";

            var row = RecordsPanel.row(false, role == PreviewRole.ADMIN
                    ? List.of(user.name(), user.email(), user.role(), course, status)
                    : List.of(user.name(), user.email(), status, course));

            if (role == PreviewRole.ADMIN) {
                row.add(node("td", "",
                        button("Editar", "text-button",
                                () -> openEditDialog(user)),
                        button(user.active() ? "Desactivar" : "Activar",
                                "text-button",
                                () -> toggleActive(user))));
            } else {
                row.add(node("td", "",
                        button("Ver perfil", "text-button",
                                () -> PreviewDialogs.info(
                                        user.name(),
                                        "Perfil sintético del curso DEV-204. "
                                                + "No se muestra información personal real "
                                                + "ni se modifican matrículas o permisos."
                                ))));
            }

            table.add(row);
        }

        content.add(node("div", "rose-table-wrap", table));

        if (role == PreviewRole.ADMIN) {
            content.add(notice(
                    "Modo DEMO: puedes administrar registros ficticios. "
                            + "Los cambios se pierden al finalizar la sesión y "
                            + "no crean cuentas reales."
            ));
        } else {
            content.add(notice(
                    "Vista de consulta docente. No permite crear usuarios, "
                            + "cambiar roles ni modificar matrículas."
            ));
        }
    }

    private void openCreateDialog() {
        openUserDialog(null);
    }

    private void openEditDialog(DemoUser user) {
        openUserDialog(user);
    }

    private void openUserDialog(DemoUser existing) {
        boolean editing = existing != null;

        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Editar usuario DEMO" : "Nuevo usuario DEMO");
        dialog.setWidth("min(560px, calc(100vw - 32px))");

        TextField name = new TextField("Nombre");
        name.setPlaceholder("Ej. Estudiante de demostración");
        name.setMaxLength(80);
        name.setRequiredIndicatorVisible(true);
        name.setWidthFull();

        TextField email = new TextField("Correo DEMO");
        email.setPlaceholder("usuario@demo.invalid");
        email.setMaxLength(120);
        email.setRequiredIndicatorVisible(true);
        email.setWidthFull();

        ComboBox<String> userRole = new ComboBox<>("Rol visual");
        userRole.setItems(PreviewState.USER_ROLES);
        userRole.setRequiredIndicatorVisible(true);
        userRole.setWidthFull();

        ComboBox<String> course = new ComboBox<>("Curso DEMO");
        course.setItems("java", "oracle", "web", "ia");
        course.setItemLabelGenerator(this::courseName);
        course.setRequiredIndicatorVisible(true);
        course.setWidthFull();

        if (editing) {
            name.setValue(existing.name());
            email.setValue(existing.email());
            userRole.setValue(existing.role());
            course.setValue(existing.courseId());
        } else {
            userRole.setValue("Estudiante");
            course.setValue("java");
        }

        Div form = new Div(name, email, userRole, course);
        form.setClassName("wb-form wb-form-grid");

        dialog.add(form);

        Button cancel = new Button("Cancelar", event -> dialog.close());
        Button save = new Button(editing ? "Guardar cambios" : "Crear usuario DEMO",
                event -> {
                    try {
                        if (name.isEmpty() || email.isEmpty()
                                || userRole.isEmpty() || course.isEmpty()) {
                            PreviewDialogs.info("Campos obligatorios",
                                    "Completa todos los campos antes de continuar.");
                            return;
                        }

                        if (editing) {
                            state.updateDemoUser(role, existing.id(),
                                    name.getValue(), email.getValue(),
                                    userRole.getValue(), course.getValue());
                        } else {
                            state.createDemoUser(role,
                                    name.getValue(), email.getValue(),
                                    userRole.getValue(), course.getValue());
                        }

                        dialog.close();
                        render();
                    } catch (IllegalArgumentException exception) {
                        PreviewDialogs.info("No se pudo guardar",
                                exception.getMessage());
                    }
                });

        save.addClassName("primary");
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void toggleActive(DemoUser user) {
        String action = user.active() ? "desactivar" : "activar";

        Dialog confirm = new Dialog();
        confirm.setHeaderTitle("Confirmar acción DEMO");
        confirm.add(text("p", "",
                "¿Deseas " + action + " el registro de " + user.name() + "?"));

        Button cancel = new Button("Cancelar", event -> confirm.close());
        Button accept = new Button("Confirmar", event -> {
            state.setDemoUserActive(role, user.id(), !user.active());
            confirm.close();
            render();
        });

        confirm.getFooter().add(cancel, accept);
        confirm.open();
    }

    private String courseName(String id) {
        return switch (id) {
            case "java" -> "DEV-204 · Programación Java";
            case "oracle" -> "DB-310 · Base de Datos Oracle";
            case "web" -> "WEB-201 · Desarrollo Web";
            case "ia" -> "IA-420 · Inteligencia Artificial";
            default -> "Curso DEMO";
        };
    }
}