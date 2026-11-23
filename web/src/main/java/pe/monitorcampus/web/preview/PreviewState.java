package pe.monitorcampus.web.preview;

import com.vaadin.flow.spring.annotation.UIScope;
import org.springframework.stereotype.Component;
import java.util.*;

/** Per browser UI, bounded and ephemeral. Never an academic database or identity. */
@Component @UIScope
public class PreviewState {
    public record Task(String id, String title, String courseId, String deadline) {}
    public static final List<String> PERSONAL_STATES = List.of("Por hacer","En progreso","En revisión","Completado");
    private final Map<String,String> personal = new HashMap<>();
    private final Set<Integer> readNotifications = new HashSet<>();
    public List<Task> tasks(PreviewRole role) {
        var courses = DemoCatalog.courses(role).stream().map(DemoCatalog.Course::id).toList();
        return List.of(new Task("a1","Proyecto de patrones de diseño","java","18 jun · 23:59"),
                new Task("a2","Sistema de biblioteca","java","20 jun · 18:00"),
                new Task("a3","Laboratorio de consultas SQL","oracle","18 jun · 18:00"),
                new Task("a4","Diseño responsive","web","20 jun · 15:00"))
                .stream().filter(t -> courses.contains(t.courseId)).toList();
    }
    public String personalState(Task task) { return personal.getOrDefault(task.id, PERSONAL_STATES.getFirst()); }
    public void movePersonal(PreviewRole role, String taskId, String state) {
        if (role != PreviewRole.STUDENT || !PERSONAL_STATES.contains(state) ||
                tasks(role).stream().noneMatch(t -> t.id.equals(taskId))) throw new IllegalArgumentException("Acción demo no permitida");
        personal.put(taskId,state);
    }
    public boolean isRead(int id) { return readNotifications.contains(id); }
    public void markRead(int id) { if(id>=0 && id<3) readNotifications.add(id); }
}
