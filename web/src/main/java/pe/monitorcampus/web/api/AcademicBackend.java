package pe.monitorcampus.web.api;

import java.util.List;

/** Port for the I1 proposals, not a published or approved shared contract. */
public interface AcademicBackend {
    record Course(long id, String codigo, String nombre, boolean activo) {}
    record PageRequest(int limit, Long afterId, Boolean activo) {
        public PageRequest {
            if (limit < 1 || limit > 100 || (afterId != null && afterId < 0)) throw new IllegalArgumentException("Paginación inválida");
        }
    }
    record CoursePage(List<Course> items, int limit, boolean hasNext, Long nextAfterId) {
        public CoursePage { items = List.copyOf(items); }
    }
    /** Identity must come from the future verified server session, never UI role/ID. */
    CoursePage myCourses(PageRequest request);

    static AcademicBackend unavailable() {
        return request -> { throw new Unavailable(); };
    }
    final class Unavailable extends RuntimeException {
        public Unavailable() { super("Integración académica pendiente de aprobación y autenticación real."); }
    }
}
