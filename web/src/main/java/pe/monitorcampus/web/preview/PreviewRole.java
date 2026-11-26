package pe.monitorcampus.web.preview;

import java.util.Arrays;
import java.util.Optional;

/** Presentation selection only. Never an authenticated principal or an API role. */
public enum PreviewRole {
    STUDENT("student", "Estudiante", "Alex", "AR"),
    TEACHER("teacher", "Docente", "María", "MT"),
    ADMIN("admin", "Administrador", "Carlos", "CM");
    private final String path, label, name, initials;
    PreviewRole(String path, String label, String name, String initials) {
        this.path=path; this.label=label; this.name=name; this.initials=initials;
    }
    public String path() { return path; }
    public String label() { return label; }
    public String displayName() { return name + " · ejemplo"; }
    public String initials() { return initials; }
    public static Optional<PreviewRole> parse(String value) {
        return Arrays.stream(values()).filter(role -> role.path.equals(value)).findFirst();
    }
}
