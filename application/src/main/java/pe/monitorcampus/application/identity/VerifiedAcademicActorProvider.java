package pe.monitorcampus.application.identity;

import java.time.Clock;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.Supplier;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.AuthenticatedActorProvider;
import pe.monitorcampus.domain.CourseAccess;

/**
 * Provider-independent preparation, deliberately not a bean/filter or an authentication mechanism.
 * A future trusted request adapter must supply a real verified session and live registry ports.
 * Reads current session, link, account and role on every invocation; never caches authorization.
 */
public final class VerifiedAcademicActorProvider implements AuthenticatedActorProvider {
    private final VerifiedSessionSource sessions;
    private final SessionStateQueries states;
    private final AcademicIdentityLinks links;
    private final AcademicActorQueries actors;
    private final AcademicIdentityPolicy policy;
    private final Clock clock;

    public VerifiedAcademicActorProvider(VerifiedSessionSource sessions, SessionStateQueries states,
        AcademicIdentityLinks links, AcademicActorQueries actors, AcademicIdentityPolicy policy, Clock clock) {
        this.sessions = Objects.requireNonNull(sessions);
        this.states = Objects.requireNonNull(states);
        this.links = Objects.requireNonNull(links);
        this.actors = Objects.requireNonNull(actors);
        this.policy = Objects.requireNonNull(policy);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override public OptionalLong authenticatedUserId() {
        var session = dependency(sessions::current).orElseThrow(AcademicAuthenticationRequired::new);
        if (!policy.accepts(session, clock.instant())) throw new AcademicAuthenticationRequired();
        var state = dependency(() -> states.find(session.identity(), session.sessionId()))
            .orElseThrow(AcademicAuthenticationRequired::new);
        if (!state.active() || !state.identity().equals(session.identity()) || !state.sessionId().equals(session.sessionId()))
            throw new AcademicAuthenticationRequired();
        var link = dependency(() -> links.find(session.identity())).orElseThrow(CourseAccess.Denied::new);
        if (!link.enabled() || !link.identity().equals(session.identity())) throw new CourseAccess.Denied();
        var actor = dependency(() -> actors.findByUserId(link.userId())).orElseThrow(CourseAccess.Denied::new);
        if (actor.userId() != link.userId() || !actor.active() || actor.role() == null) throw new CourseAccess.Denied();
        // Slow provider/registry calls must not let an assertion expire before identity is returned.
        if (!policy.accepts(session, clock.instant())) throw new AcademicAuthenticationRequired();
        return OptionalLong.of(actor.userId());
    }

    private static <T> T dependency(Supplier<T> read) {
        try { return Objects.requireNonNull(read.get()); }
        catch (RuntimeException unavailable) { throw new AcademicIdentityUnavailable(); }
    }
}
