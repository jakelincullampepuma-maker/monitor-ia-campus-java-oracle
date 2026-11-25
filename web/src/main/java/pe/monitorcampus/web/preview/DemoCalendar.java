package pe.monitorcampus.web.preview;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public final class DemoCalendar {
    public record Event(String courseId,LocalDate date,String title,String detail) {}
    private static final List<Event> EVENTS=List.of(
            new Event("java",LocalDate.of(2025,6,17),"17:00 · Java","17/06/2025 · 17:00–18:30 · LAB-04. Sesión de ejemplo."),
            new Event("oracle",LocalDate.of(2025,6,18),"18:00 · Entrega SQL","18/06/2025 · Actividad sintética. No se reciben entregas."));
    private DemoCalendar() {}
    public static List<Event> events(PreviewRole role,String courseId,YearMonth month){
        return EVENTS.stream().filter(e->YearMonth.from(e.date).equals(month)&&
                (courseId==null||e.courseId.equals(courseId))&&DemoCatalog.course(role,e.courseId).isPresent()).toList();
    }
}
