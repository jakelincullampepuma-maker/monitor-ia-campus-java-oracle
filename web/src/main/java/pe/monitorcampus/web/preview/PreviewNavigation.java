package pe.monitorcampus.web.preview;

import java.util.List;

public final class PreviewNavigation {
    public record Item(String path, String title, String icon) {}
    private PreviewNavigation() {}
    private static Item item(String path, String title, String icon) { return new Item(path,title,icon); }
    public static List<Item> menu(PreviewRole role) {
        return switch (role) {
            case STUDENT -> List.of(item("inicio","Inicio","home"), item("cursos","Mis cursos","courses"),
                    item("kanban","Mi Kanban","document"), item("calendario","Calendario","calendar"),
                    item("actividades","Actividades","document"), item("notas","Mis calificaciones","grade"),
                    item("asistencia","Mi asistencia","attendance"), item("asistente","Asistente IA","spark"),
                    item("emoscan","EmoScan","face"), item("recomendaciones","Recomendaciones IA","spark"),
                    item("notificaciones","Notificaciones","bell"), item("ayuda","Ayuda","help"),
                    item("perfil","Mi perfil","profile"), item("configuracion","Configuración","shield"));
            case TEACHER -> List.of(item("inicio","Inicio","home"),item("cursos","Mis cursos","courses"),
                    item("estudiantes","Estudiantes","users"),item("calendario","Sesiones","calendar"),
                    item("asistencia","Asistencia","attendance"),item("actividades","Actividades","document"),
                    item("evaluaciones","Evaluaciones","grade"),item("notas","Calificaciones","activity"),
                    item("indicadores","Indicadores","activity"),item("laboratorio","Laboratorio IA","spark"),
                    item("anuncios","Anuncios","bell"),
                    item("ayuda","Ayuda","help"),item("perfil","Mi perfil","profile"),
                    item("configuracion","Configuración","shield"));
            case ADMIN -> List.of(item("inicio","Dashboard","home"),item("usuarios","Usuarios","users"),
                    item("cursos","Cursos","courses"),item("matriculas","Matrículas","document"),
                    item("laboratorio","Laboratorio IA","spark"),
                    item("auditoria","Auditoría","shield"),
                    item("perfil","Perfil","profile"),item("ayuda","Ayuda","help"));
        };
    }
    public static boolean allowed(PreviewRole role, String section) {
        return menu(role).stream().anyMatch(item -> item.path.equals(section));
    }
    public static String url(PreviewRole role, String section) { return "preview/"+role.path()+"/"+section; }
}
