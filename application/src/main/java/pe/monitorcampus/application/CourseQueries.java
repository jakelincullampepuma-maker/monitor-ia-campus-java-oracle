package pe.monitorcampus.application;
import java.util.List;
public interface CourseQueries {
    record Course(long id, String codigo, String nombre, boolean activo) { }
    // The authenticated actor comes from the server; never trust a role in a request DTO.
    List<Course> visibleTo(long authenticatedUserId);
}
