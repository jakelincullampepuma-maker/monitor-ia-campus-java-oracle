package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.CourseAccess;
import tools.jackson.databind.json.JsonMapper;

class AcademicAuthenticationPreparationTest {
    static final char[] PASSWORD = password();
    static final String HASH = hash(PASSWORD);
    final MutableClock clock = new MutableClock();
    final CredentialStateQueries.State state = new CredentialStateQueries.State(71,1,true,null);
    final JwtSigningConfiguration configuration = new JwtSigningConfiguration(POLICY,"offline-ephemeral",
        Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().resolve("not-created-jwt.json"));
    CredentialStateQueries.State current = state;
    boolean inactive, unavailable;
    final AcademicCredentials credentials = identifier -> Optional.of(new AcademicCredentials.Credential(state,HASH));
    final CredentialStateQueries states = id -> {
        if (unavailable) throw new IllegalStateException("PRIVATE_SENTINEL");
        return Optional.of(current);
    };
    final AcademicActorQueries actors = id -> Optional.of(new CourseAccess.Actor(71,CampusRole.estudiante,!inactive));
    @AfterAll static void erase() { Arrays.fill(PASSWORD,'\0'); }

    @Test void missingSharedStorageOrIdentityPortsStopsPreparationBeforeLoadingKeys() {
        var loads = new AtomicInteger();
        ExternalJwtKeySource keys = () -> { loads.incrementAndGet(); return ExternalJwtConfigurationTest.ephemeralSource().open(); };
        assertThrows(AcademicAuthConfigurationException.class,() -> prepare(keys,null,states));
        assertThrows(AcademicAuthConfigurationException.class,() -> prepare(keys,
            (counters,end) -> new SharedLoginBudgetBackend.Reservation(true,end),null));
        assertEquals(0,loads.get());
    }
    @Test void explicitOfflineCompositionRunsStrictLoginAndRevalidatesLiveStateWithoutRegisteringRoutes() {
        // This test backend is deliberately not installed in the application.
        var components = prepare(ExternalJwtConfigurationTest.ephemeralSource(),
            (counters,end) -> new SharedLoginBudgetBackend.Reservation(true,end),states);
        var request = new MockHttpServletRequest("POST","/api/v1/auth/login");
        request.setSecure(true); request.setContentType("application/json");
        byte[] body = new JsonMapper().writeValueAsBytes(Map.of("identificador","offline-academic","password",new String(PASSWORD)));
        try { request.setContent(body);
            var result = components.loginHttp().handle(request,"offline-source-opaque");
            assertEquals(200,result.getStatusCode().value());
            String token = (String)((Map<?,?>)result.getBody()).get("access_token");
            assertEquals(71,components.authentication().authenticate(token));
            current = new CredentialStateQueries.State(71,2,true,null);
            assertThrows(pe.monitorcampus.application.AcademicAuthenticationRequired.class,() -> components.authentication().authenticate(token));
            current = state; inactive = true;
            assertThrows(pe.monitorcampus.application.AcademicAuthenticationRequired.class,() -> components.authentication().authenticate(token));
            inactive = false; unavailable = true;
            var failure = assertThrows(AcademicIdentityUnavailable.class,() -> components.authentication().authenticate(token));
            assertNull(failure.getCause()); assertFalse(failure.toString().contains("PRIVATE_SENTINEL"));
        } finally { Arrays.fill(body,(byte)0); }
        assertEquals("PreparedAcademicAuthentication[disabled,redacted]",components.toString());
    }
    AcademicAuthenticationPreparation.Components prepare(ExternalJwtKeySource keys, SharedLoginBudgetBackend backend, CredentialStateQueries states) {
        return AcademicAuthenticationPreparation.prepare(configuration,keys,credentials,states,actors,backend,
            SharedLoginAttemptStoreTest.ephemeralKey(),"offline",new WindowedLoginAttemptGate.Limits(10,5,3,Duration.ofSeconds(60)),HASH,clock);
    }
}
