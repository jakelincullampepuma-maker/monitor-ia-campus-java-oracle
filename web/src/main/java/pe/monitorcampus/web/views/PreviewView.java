package pe.monitorcampus.web.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.*;
import pe.monitorcampus.web.preview.*;
import static pe.monitorcampus.web.ui.Elements.*;

@Route("preview/:role/:section")
@PageTitle("Monitor IA Campus · Demostración Java")
public class PreviewView extends Div implements BeforeEnterObserver {

    private final PreviewPolicy policy;
    private final PreviewState state;

    public PreviewView(PreviewPolicy policy, PreviewState state) {
        this.policy = policy;
        this.state = state;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();

        if (!policy.enabled()) {
            event.rerouteTo(LoginView.class);
            return;
        }

        var role = PreviewRole.parse(
                event.getRouteParameters().get("role").orElse("")
        );

        var section = event.getRouteParameters()
                .get("section").orElse("");

        if (role.isEmpty() || !PreviewNavigation.allowed(role.get(), section)) {
            add(empty("Vista previa no disponible",
                    "El rol o módulo solicitado no forma parte de la demostración."));
            return;
        }

        add(new PreviewShell(role.get(), section, page(role.get(), section)));
    }

    private Component page(PreviewRole role, String section) {
        return switch (section) {
            case "inicio" -> new DashboardPanel(role, state);
            case "cursos" -> new CoursesPanel(role, state);
            case "matriculas" -> CoursesPanel.enrollments(role, state);
            case "notas" -> new RecordsPanel(role, false, null, state);
            case "asistencia" -> new RecordsPanel(role, true, null, state);
            case "kanban", "actividades" -> new KanbanPanel(role, state, null);
            case "calendario" -> new CalendarPanel(role, null, state);
            case "estudiantes", "usuarios" -> new PeoplePanel(role, state);
            case "evaluaciones", "anuncios" ->
                    new ResourcesPanel(role, section.equals("anuncios"), null, state);
            case "perfil", "configuracion" ->
                    new ProfilePanel(role, section.equals("configuracion"), state);
            case "notificaciones" -> new NotificationsPanel(state);
            case "ayuda" -> new HelpPanel();
            case "indicadores", "asistente", "emoscan", "recomendaciones", "laboratorio" ->
                    new IntelligencePanel(role, section, state);
            case "auditoria" -> empty("Auditoría",
                    "La auditoría real debe producirla el servidor; "
                            + "no se presenta un registro ficticio como evidencia.");
            default -> throw new IllegalArgumentException("Módulo no reconocido");
        };
    }
}