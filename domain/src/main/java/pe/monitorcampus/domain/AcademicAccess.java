package pe.monitorcampus.domain;
import pe.monitorcampus.contracts.CampusRole;
public final class AcademicAccess {
    private AcademicAccess() { }
    public static boolean mayReadGrade(CampusRole role, long actorUserId, long studentUserId, boolean assignedToCourse) {
        if (actorUserId <= 0 || studentUserId <= 0 || role == null) return false;
        return switch (role) {
            case admin -> true;
            case profesor -> assignedToCourse;
            case estudiante -> actorUserId == studentUserId && assignedToCourse;
        };
    }
    public static boolean mayWriteGrade(CampusRole role, boolean assignedToCourse) {
        return role == CampusRole.admin || role == CampusRole.profesor && assignedToCourse;
    }

    /** Internal read preparation: the same ownership/assignment rule as grades. No HTTP activation. */
    public static boolean mayReadAttendance(CampusRole role, long actorUserId, long studentUserId, boolean assignedToCourse) {
        return mayReadGrade(role, actorUserId, studentUserId, assignedToCourse);
    }

    public static final class Denied extends RuntimeException {
        public Denied() { super("Academic record access denied"); }
    }
}
