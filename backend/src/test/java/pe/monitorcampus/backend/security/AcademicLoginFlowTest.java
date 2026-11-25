package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.*;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;

class AcademicLoginFlowTest {
    static final String SOURCE = "offline-source-opaque";
    static final char[] PASSWORD = password();
    static final String HASH = hash(PASSWORD);
    static final String DUMMY_HASH;
    static {
        char[] dummy = password();
        try { DUMMY_HASH = hash(dummy); } finally { Arrays.fill(dummy, '\0'); }
    }
    final MutableClock clock = new MutableClock();
    final Rs256AcademicTokens tokens = tokens(clock);
    CredentialStateQueries.State initial = new CredentialStateQueries.State(71, 1, true, null);
    CredentialStateQueries.State current = initial;
    CourseAccess.Actor actor = new CourseAccess.Actor(71, CampusRole.estudiante, true);
    boolean known = true;
    RuntimeException failure;
    int attempts, checks, issues, stateReads;
    LoginAttemptGate.Decision decision = new LoginAttemptGate.Decision(true, 0);
    final PasswordVerification bcrypt = new BCryptAcademicPasswordVerifier();

    LoginAcademic login() {
        return new LoginAcademic(identifier -> {
            if (failure != null) throw failure;
            return known && identifier.equals("offline-academic") ? Optional.of(new AcademicCredentials.Credential(initial, HASH)) : Optional.empty();
        }, id -> { stateReads++; return Optional.ofNullable(current); }, id -> Optional.ofNullable(actor),
            (password, hash) -> { checks++; return bcrypt.matches(password, hash); },
            (id, version) -> { issues++; return tokens.issue(id, version); },
            (identifier, source) -> { attempts++; return decision; }, clock, DUMMY_HASH);
    }

    @AfterAll static void clearEphemeralPassword() { Arrays.fill(PASSWORD, '\0'); }

    @Test void actualPasswordLoginSignsOnlyTheExactAcademicIdentityAndCurrentVersion() {
        var result = login().execute("offline-academic", PASSWORD, false, SOURCE);
        var verified = tokens.verify(result.token().value());
        assertEquals(71, verified.userId()); assertEquals(1, verified.credentialVersion());
        assertEquals(CampusRole.estudiante, result.role());
        assertEquals(1, attempts); assertEquals(1, checks); assertEquals(1, issues); assertEquals(1, stateReads);
        assertEquals(71, new AuthenticateAcademicToken(tokens, id -> Optional.of(current), id -> Optional.of(actor), clock)
            .authenticate(result.token().value()));
    }

    @Test void unknownAndIncorrectCredentialsHaveIdenticalErrorsAndBothRunRealBcrypt() {
        var service = login();
        char[] wrong = password();
        try {
            var incorrect = assertThrows(AcademicAuthenticationRequired.class,
                () -> service.execute("offline-academic", wrong, false, SOURCE));
            known = false;
            var missing = assertThrows(AcademicAuthenticationRequired.class,
                () -> service.execute("offline-academic", PASSWORD, false, SOURCE));
            assertEquals(incorrect.getMessage(), missing.getMessage()); assertNull(missing.getCause());
            assertEquals(2, checks); assertEquals(2, attempts); assertEquals(0, issues);
        } finally { Arrays.fill(wrong, '\0'); }
    }

    @Test void disabledBlockedChangedVersionMissingAndMismatchedStateCannotIssue() {
        var service = login();
        for (var state : List.of(new CredentialStateQueries.State(71,1,false,null),
            new CredentialStateQueries.State(71,1,true,NOW.plusSeconds(1)),
            new CredentialStateQueries.State(71,2,true,null), new CredentialStateQueries.State(72,1,true,null))) {
            current = state;
            assertThrows(AcademicAuthenticationRequired.class, () -> service.execute("offline-academic", PASSWORD, false, SOURCE));
        }
        current = null;
        assertThrows(AcademicAuthenticationRequired.class, () -> service.execute("offline-academic", PASSWORD, false, SOURCE));
        assertEquals(0, issues);
    }

    @Test void inactiveUnknownAndNonAcademicRolesAndMismatchedIdentityCannotLogin() {
        var service = login();
        for (var row : List.of(new CourseAccess.Actor(71,CampusRole.estudiante,false),
            new CourseAccess.Actor(71,CampusRole.admin,true), new CourseAccess.Actor(71,null,true),
            new CourseAccess.Actor(72,CampusRole.profesor,true))) {
            actor = row;
            assertThrows(AcademicAuthenticationRequired.class, () -> service.execute("offline-academic", PASSWORD, false, SOURCE));
        }
        actor = null;
        assertThrows(AcademicAuthenticationRequired.class, () -> service.execute("offline-academic", PASSWORD, false, SOURCE));
        assertEquals(0, issues);
    }

    @Test void invalidInputAndRateRestrictionStopBeforePasswordWorkAndTokenIssuance() {
        var service = login();
        assertThrows(InvalidAcademicLogin.class, () -> service.execute("offline-academic", PASSWORD, true, SOURCE));
        assertThrows(InvalidAcademicLogin.class, () -> service.execute("x", PASSWORD, false, SOURCE));
        for (String value : List.of("a".repeat(73), "\u00e9".repeat(37), "\uD83D\uDE00".repeat(19),
            "\u00e9".repeat(36) + "a", "\uD83D\uDE00".repeat(18) + "a")) {
            char[] invalid = value.toCharArray();
            try { assertThrows(InvalidAcademicLogin.class, () -> service.execute("offline-academic", invalid, false, SOURCE)); }
            finally { Arrays.fill(invalid, '\0'); }
        }
        assertEquals(0, attempts);
        assertEquals(0, checks, "UTF-8 validation must precede every password verifier invocation");
        decision = new LoginAttemptGate.Decision(false, 30);
        var limited = assertThrows(LoginThrottled.class, () -> service.execute("offline-academic", PASSWORD, false, SOURCE));
        assertEquals(30, limited.retryAfterSeconds()); assertEquals(0, checks); assertEquals(0, issues);
    }

    @Test void storageFailuresBecomeSanitizedUnavailableWithoutRetrying() {
        failure = new IllegalStateException("PRIVATE_SENTINEL");
        var exception = assertThrows(AcademicIdentityUnavailable.class,
            () -> login().execute("offline-academic", PASSWORD, false, SOURCE));
        assertNull(exception.getCause()); assertFalse(exception.toString().contains("PRIVATE_SENTINEL"));
        assertEquals(1, attempts); assertEquals(0, issues);
    }

    @Test void proposedLoginRepresentationKeepsExactFieldsNoStoreAndSanitizedErrorStatuses() {
        var facade = new AcademicLoginFacade(login());
        var success = facade.execute("offline-academic", PASSWORD, false, SOURCE);
        assertEquals(200, success.getStatusCode().value());
        assertEquals("no-store", success.getHeaders().getFirst("Cache-Control"));
        assertEquals("no-cache", success.getHeaders().getFirst("Pragma"));
        var body = (Map<?,?>) success.getBody();
        assertTrue(body.keySet().equals(java.util.Set.of("access_token","token_type","expires_in","rol")));
        assertEquals("bearer", body.get("token_type")); assertEquals("estudiante", body.get("rol"));
        assertEquals(71, tokens.verify((String) body.get("access_token")).userId());
        assertEquals(400, facade.execute("x",PASSWORD,false,SOURCE).getStatusCode().value());
        known = false;
        var rejected = facade.execute("offline-academic",PASSWORD,false,SOURCE);
        assertEquals(401, rejected.getStatusCode().value()); assertEquals(1, ((Map<?,?>)rejected.getBody()).size());
        decision = new LoginAttemptGate.Decision(false,30);
        var throttled = facade.execute("offline-academic",PASSWORD,false,SOURCE);
        assertEquals(429, throttled.getStatusCode().value()); assertEquals("30", throttled.getHeaders().getFirst("Retry-After"));
        decision = new LoginAttemptGate.Decision(true,0); failure = new IllegalStateException("PRIVATE_SENTINEL");
        var unavailable = facade.execute("offline-academic",PASSWORD,false,SOURCE);
        assertEquals(503, unavailable.getStatusCode().value());
        assertFalse(unavailable.getBody().toString().contains("PRIVATE_SENTINEL"));
    }

    @Test void versionRevocationBlockAndExpiryAreCheckedOnEveryRequestWithoutCaching() {
        String token = tokens.issue(71, 1).value();
        var authentication = new AuthenticateAcademicToken(tokens, id -> Optional.ofNullable(current),
            id -> Optional.ofNullable(actor), clock);
        assertEquals(71, authentication.authenticate(token));
        current = new CredentialStateQueries.State(71,2,true,null);
        assertThrows(AcademicAuthenticationRequired.class, () -> authentication.authenticate(token));
        current = new CredentialStateQueries.State(71,1,true,NOW.plusSeconds(1));
        assertThrows(AcademicAuthenticationRequired.class, () -> authentication.authenticate(token));
        current = initial; clock.now = NOW.plusSeconds(300);
        assertThrows(AcademicAuthenticationRequired.class, () -> authentication.authenticate(token));
    }

    @Test void tokenExpiringDuringLiveAccountReadIsRejectedAndStorageFailureIsSanitized() {
        String token = tokens.issue(71,1).value();
        var slow = new AuthenticateAcademicToken(tokens, id -> {
            clock.now = NOW.plusSeconds(300); return Optional.of(initial);
        }, id -> Optional.of(actor), clock);
        assertThrows(AcademicAuthenticationRequired.class, () -> slow.authenticate(token));
        clock.now = NOW;
        var unavailable = new AuthenticateAcademicToken(tokens, id -> { throw new IllegalStateException("PRIVATE_SENTINEL"); },
            id -> Optional.of(actor), clock);
        var exception = assertThrows(AcademicIdentityUnavailable.class, () -> unavailable.authenticate(token));
        assertNull(exception.getCause());
    }

    @Test void atomicBudgetsApplyToIdentifierSourceAndGlobalAcrossIdentifiersAndWindows() {
        Map<WindowedLoginAttemptGate.Bucket,Integer> counters = new HashMap<>();
        // This synchronized in-memory store exists exclusively in tests, never as a production fallback.
        WindowedLoginAttemptGate.AtomicStore store = (buckets, expiry) -> {
            synchronized (counters) {
                if (buckets.stream().anyMatch(bucket -> counters.getOrDefault(bucket,0) >= bucket.maximum())) return false;
                buckets.forEach(bucket -> counters.merge(bucket,1,Integer::sum)); return true;
            }
        };
        var gate = new WindowedLoginAttemptGate(store, clock,
            new WindowedLoginAttemptGate.Limits(4,2,1,Duration.ofSeconds(60)));
        assertTrue(gate.reserve("first",SOURCE).allowed());
        assertFalse(gate.reserve("first","other-offline-source").allowed()); // identifier budget
        assertTrue(gate.reserve("second",SOURCE).allowed());
        assertFalse(gate.reserve("third",SOURCE).allowed()); // source budget
        assertTrue(gate.reserve("third","other-offline-source").allowed());
        assertTrue(gate.reserve("fourth","other-offline-source").allowed());
        assertFalse(gate.reserve("fifth","third-offline-source").allowed()); // global budget
        clock.now = NOW.plusSeconds(60);
        assertTrue(gate.reserve("first",SOURCE).allowed());
    }
}
