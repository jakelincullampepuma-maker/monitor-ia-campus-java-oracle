package pe.monitorcampus.application;

import java.util.List;
import java.util.Objects;
import pe.monitorcampus.domain.CourseAccess;

/** Pure application use case. No Spring, request-supplied actor, fallback account, or writes. */
public final class MyCourses {
    private final AuthenticatedActorProvider identities;
    private final AcademicActorQueries actors;
    private final PagedCourseQueries courses;

    public MyCourses(AuthenticatedActorProvider identities, AcademicActorQueries actors, PagedCourseQueries courses) {
        this.identities = Objects.requireNonNull(identities);
        this.actors = Objects.requireNonNull(actors);
        this.courses = Objects.requireNonNull(courses);
    }

    public Page execute(CoursePageRequest request) {
        Objects.requireNonNull(request);
        var identity = identities.authenticatedUserId();
        if (identity == null || identity.isEmpty() || identity.getAsLong() <= 0) throw new AuthenticationRequired();
        long actorId = identity.getAsLong();
        var actor = actors.findByUserId(actorId).orElseThrow(CourseAccess.Denied::new);
        CourseAccess.requireOwnCourses(actor, actorId);
        var rows = List.copyOf(courses.visibleTo(actorId, request));
        if (rows.size() > request.fetchLimit()) throw new IllegalStateException("Repository exceeded the bounded page");
        long previousId = request.afterId();
        for (var course : rows) {
            if (course.id() <= previousId || (request.activo() != null && course.activo() != request.activo()))
                throw new IllegalStateException("Repository violated the course page contract");
            previousId = course.id();
        }
        boolean hasNext = rows.size() > request.limit();
        var items = List.copyOf(rows.subList(0, Math.min(rows.size(), request.limit())));
        Long nextAfterId = hasNext ? items.getLast().id() : null;
        return new Page(items, request.limit(), nextAfterId);
    }

    public record Page(List<CourseQueries.Course> items, int limit, Long nextAfterId) {
        public Page { items = List.copyOf(items); }
        public boolean hasNext() { return nextAfterId != null; }
    }

    public static final class AuthenticationRequired extends AcademicAuthenticationRequired { }
}
