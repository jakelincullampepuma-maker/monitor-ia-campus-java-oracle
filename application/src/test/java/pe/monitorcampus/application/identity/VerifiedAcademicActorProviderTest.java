package pe.monitorcampus.application.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.*;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

/** Metadata and registries are synthetic test doubles, never credentials or a production login. */
class VerifiedAcademicActorProviderTest {
    private static final Instant NOW = Instant.parse("2026-11-21T12:00:00Z");
    private static final ExternalSubject SUBJECT = new ExternalSubject("https://identity.example.invalid", "synthetic-subject-A");
    private static final String AUDIENCE = "synthetic-campus-api";

    @Test void verifiedSessionResolvesOnlyAnExactEnabledLinkToTheCurrentAcademicActor() {
        var fixture = new Fixture();
        assertEquals(71, fixture.provider().authenticatedUserId().orElseThrow());
        assertEquals(1, fixture.stateCalls);
        assertEquals(1, fixture.linkCalls);
        assertEquals(1, fixture.actorCalls);
    }

    @Test void missingOrUnverifiedSessionCannotReachAnyRegistry() {
        var fixture = new Fixture(); fixture.session = Optional.empty();
        assertThrows(AcademicAuthenticationRequired.class, () -> fixture.provider().authenticatedUserId());
        assertEquals(0, fixture.stateCalls + fixture.linkCalls + fixture.actorCalls);
    }

    @Test void issuerAudienceExpiryFutureTimesAndLifetimeAreCheckedBeforeRegistryReads() {
        var otherIssuer = new ExternalSubject("https://other.example.invalid", SUBJECT.subject());
        for (var session : List.of(
            session(otherIssuer, AUDIENCE, NOW.minusSeconds(60), NOW.minusSeconds(60), NOW.plusSeconds(60)),
            session(SUBJECT, "other-audience", NOW.minusSeconds(60), NOW.minusSeconds(60), NOW.plusSeconds(60)),
            session(SUBJECT, AUDIENCE, NOW.minusSeconds(60), NOW.minusSeconds(60), NOW),
            session(SUBJECT, AUDIENCE, NOW.minusSeconds(60), NOW.plusSeconds(1), NOW.plusSeconds(60)),
            session(SUBJECT, AUDIENCE, NOW.plusSeconds(1), NOW, NOW.plusSeconds(60)),
            session(SUBJECT, AUDIENCE, NOW.minusSeconds(1800), NOW.minusSeconds(1800), NOW.plusSeconds(1)))) {
            var fixture = new Fixture(); fixture.session = Optional.of(session);
            assertThrows(AcademicAuthenticationRequired.class, () -> fixture.provider().authenticatedUserId());
            assertEquals(0, fixture.stateCalls + fixture.linkCalls + fixture.actorCalls);
        }
        var fixture = new Fixture();
        fixture.session = Optional.of(session(SUBJECT, AUDIENCE, NOW, NOW, NOW.plusSeconds(1800)));
        assertEquals(71, fixture.provider().authenticatedUserId().orElseThrow());
    }

    @Test void revokedMissingOrCrossIdentitySessionStateIsDeniedBeforeLinkResolution() {
        for (var state : List.of(Optional.<SessionStateQueries.State>empty(),
            Optional.of(new SessionStateQueries.State(SUBJECT, "synthetic-session", false)),
            Optional.of(new SessionStateQueries.State(SUBJECT, "other-session", true)),
            Optional.of(new SessionStateQueries.State(new ExternalSubject(SUBJECT.issuer(), "other-subject"), "synthetic-session", true)))) {
            var fixture = new Fixture(); fixture.state = state;
            assertThrows(AcademicAuthenticationRequired.class, () -> fixture.provider().authenticatedUserId());
            assertEquals(0, fixture.linkCalls + fixture.actorCalls);
        }
    }

    @Test void missingDisabledOrMismatchedLinksCannotAutoProvisionAnAcademicUser() {
        for (var link : List.of(Optional.<AcademicIdentityLinks.Link>empty(),
            Optional.of(new AcademicIdentityLinks.Link(SUBJECT, 71, false)),
            Optional.of(new AcademicIdentityLinks.Link(new ExternalSubject(SUBJECT.issuer(), "other-subject"), 71, true)))) {
            var fixture = new Fixture(); fixture.link = link;
            assertThrows(CourseAccess.Denied.class, () -> fixture.provider().authenticatedUserId());
            assertEquals(0, fixture.actorCalls);
        }
    }

    @Test void missingInactiveUnknownOrMismatchedAcademicActorsAreDenied() {
        for (var actor : List.of(Optional.<CourseAccess.Actor>empty(),
            Optional.of(new CourseAccess.Actor(71, CampusRole.estudiante, false)),
            Optional.of(new CourseAccess.Actor(71, null, true)),
            Optional.of(new CourseAccess.Actor(72, CampusRole.estudiante, true)))) {
            var fixture = new Fixture(); fixture.actor = actor;
            assertThrows(CourseAccess.Denied.class, () -> fixture.provider().authenticatedUserId());
        }
    }

    @Test void sessionLinkAndAccountStateAreNeverCachedBetweenRequests() {
        var fixture = new Fixture(); var provider = fixture.provider();
        assertEquals(71, provider.authenticatedUserId().orElseThrow());
        var second = new ExternalSubject(SUBJECT.issuer(), "synthetic-subject-B");
        fixture.session = Optional.of(session(second, AUDIENCE, NOW.minusSeconds(60), NOW, NOW.plusSeconds(60)));
        fixture.state = Optional.of(new SessionStateQueries.State(second, "synthetic-session", true));
        fixture.link = Optional.of(new AcademicIdentityLinks.Link(second, 72, true));
        fixture.actor = Optional.of(new CourseAccess.Actor(72, CampusRole.profesor, true));
        assertEquals(72, provider.authenticatedUserId().orElseThrow());
        fixture.link = Optional.of(new AcademicIdentityLinks.Link(second, 72, false));
        assertThrows(CourseAccess.Denied.class, provider::authenticatedUserId);
        fixture.link = Optional.of(new AcademicIdentityLinks.Link(second, 72, true));
        fixture.state = Optional.of(new SessionStateQueries.State(second, "synthetic-session", false));
        assertThrows(AcademicAuthenticationRequired.class, provider::authenticatedUserId);
    }

    @Test void expirationDuringRegistryResolutionIsRejectedBeforeReturningIdentity() {
        var fixture = new Fixture(); fixture.expireDuringActorRead = true;
        assertThrows(AcademicAuthenticationRequired.class, () -> fixture.provider().authenticatedUserId());
    }

    @Test void dependencyFailuresAreUnavailableWithoutRetainingSensitiveMessagesOrCauses() {
        for (String stage : List.of("source", "state", "link", "actor")) {
            var fixture = new Fixture(); fixture.failureStage = stage;
            var failure = assertThrows(AcademicIdentityUnavailable.class, () -> fixture.provider().authenticatedUserId());
            assertFalse(failure.toString().contains("synthetic-private-sentinel"));
            assertNull(failure.getCause());
        }
        var fixture = new Fixture(); fixture.session = null;
        assertThrows(AcademicIdentityUnavailable.class, () -> fixture.provider().authenticatedUserId());
    }

    @Test void expiredVerifiedMetadataCannotReachTheCourseRepository() {
        var fixture = new Fixture(); fixture.now.set(NOW.plusSeconds(61));
        PagedCourseQueries forbidden = new PagedCourseQueries() {
            public List<Course> visibleTo(long id) { throw new AssertionError("No course read permitted"); }
            public List<Course> visibleTo(long id, CoursePageRequest page) { throw new AssertionError("No course read permitted"); }
        };
        var useCase = new MyCourses(fixture.provider(), id -> { throw new AssertionError("No actor read permitted"); }, forbidden);
        assertThrows(AcademicAuthenticationRequired.class, () -> useCase.execute(new CoursePageRequest(0, 20, null)));
    }

    @Test void keysStayOpaqueAndDiagnosticStringsDoNotExposeSubjectSessionOrUser() {
        var spaced = new ExternalSubject(SUBJECT.issuer(), " subject-A ");
        assertEquals(" subject-A ", spaced.subject());
        assertNotEquals(spaced, new ExternalSubject(SUBJECT.issuer(), "subject-A"));
        assertNotEquals(SUBJECT, new ExternalSubject(SUBJECT.issuer(), "SYNTHETIC-SUBJECT-A"));
        var fixture = new Fixture();
        for (var value : List.of(SUBJECT, fixture.session.orElseThrow(), fixture.state.orElseThrow(), fixture.link.orElseThrow())) {
            assertTrue(value.toString().endsWith("[redacted]"));
            assertFalse(value.toString().contains(SUBJECT.subject()));
            assertFalse(value.toString().contains("synthetic-session"));
        }
        assertThrows(IllegalArgumentException.class, () -> new ExternalSubject(SUBJECT.issuer(), "subject\nA"));
        assertThrows(IllegalArgumentException.class, () -> new AcademicIdentityPolicy(SUBJECT.issuer(), AUDIENCE, Duration.ZERO));
    }

    private static VerifiedSession session(ExternalSubject subject, String audience, Instant issued, Instant nbf, Instant exp) {
        return new VerifiedSession(subject, audience, "synthetic-session", issued, nbf, exp);
    }

    private static final class Fixture {
        final AtomicReference<Instant> now = new AtomicReference<>(NOW);
        Optional<VerifiedSession> session = Optional.of(session(SUBJECT, AUDIENCE, NOW.minusSeconds(60), NOW, NOW.plusSeconds(60)));
        Optional<SessionStateQueries.State> state = Optional.of(new SessionStateQueries.State(SUBJECT, "synthetic-session", true));
        Optional<AcademicIdentityLinks.Link> link = Optional.of(new AcademicIdentityLinks.Link(SUBJECT, 71, true));
        Optional<CourseAccess.Actor> actor = Optional.of(new CourseAccess.Actor(71, CampusRole.estudiante, true));
        int stateCalls, linkCalls, actorCalls;
        String failureStage;
        boolean expireDuringActorRead;

        <T> T result(String stage, T value) {
            if (stage.equals(failureStage)) throw new IllegalStateException("synthetic-private-sentinel");
            return value;
        }
        VerifiedAcademicActorProvider provider() {
            Clock clock = new Clock() {
                public ZoneId getZone() { return ZoneOffset.UTC; }
                public Clock withZone(ZoneId zone) { return this; }
                public Instant instant() { return now.get(); }
            };
            return new VerifiedAcademicActorProvider(() -> result("source", session), (identity, id) -> {
                stateCalls++; assertEquals(session.orElseThrow().identity(), identity); assertEquals("synthetic-session", id);
                return result("state", state);
            }, identity -> {
                linkCalls++; assertEquals(session.orElseThrow().identity(), identity); return result("link", link);
            }, id -> {
                actorCalls++; assertEquals(link.orElseThrow().userId(), id);
                if (expireDuringActorRead) now.set(NOW.plusSeconds(61));
                return result("actor", actor);
            }, new AcademicIdentityPolicy(SUBJECT.issuer(), AUDIENCE, Duration.ofMinutes(30)), clock);
        }
    }
}
