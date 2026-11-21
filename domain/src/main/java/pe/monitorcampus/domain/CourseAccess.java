package pe.monitorcampus.domain;

import pe.monitorcampus.contracts.CampusRole;

/** Policy for the student/teacher "my courses" use case, not a login mechanism. */
public final class CourseAccess {
    private CourseAccess() { }

    /** Loaded from the restricted user view, never from a request or an unverified token. */
    public record Actor(long userId, CampusRole role, boolean active) { }

    public static void requireOwnCourses(Actor actor, long authenticatedUserId) {
        if (actor == null || authenticatedUserId <= 0 || actor.userId() != authenticatedUserId
            || !actor.active() || (actor.role() != CampusRole.estudiante && actor.role() != CampusRole.profesor)) {
            throw new Denied();
        }
    }

    public static final class Denied extends RuntimeException {
        public Denied() { super("Academic access denied"); }
    }
}
