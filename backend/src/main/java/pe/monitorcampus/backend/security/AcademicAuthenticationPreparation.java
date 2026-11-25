package pe.monitorcampus.backend.security;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;
import javax.crypto.SecretKey;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.auth.*;

/** Explicit composition only. No activation property, Spring annotation, endpoint or database connection. */
public final class AcademicAuthenticationPreparation {
    private AcademicAuthenticationPreparation() { }
    public static Components prepare(JwtSigningConfiguration configuration, Path protectedRepository,
        AcademicCredentials credentials, CredentialStateQueries states, AcademicActorQueries actors,
        SharedLoginBudgetBackend backend, SecretKey pseudonymKey, String namespace,
        WindowedLoginAttemptGate.Limits limits, String comparisonHash, Clock clock) {
        try {
            return prepare(configuration,new PrivateJwtKeyFile(protectedRepository,configuration.externalKeyFile()),
                credentials,states,actors,backend,pseudonymKey,namespace,limits,comparisonHash,clock);
        } catch (RuntimeException invalid) { throw new AcademicAuthConfigurationException(); }
    }
    public static Components prepare(JwtSigningConfiguration configuration, ExternalJwtKeySource externalKeys,
        AcademicCredentials credentials, CredentialStateQueries states, AcademicActorQueries actors,
        SharedLoginBudgetBackend backend, SecretKey pseudonymKey, String namespace,
        WindowedLoginAttemptGate.Limits limits, String comparisonHash, Clock clock) {
        try {
            Objects.requireNonNull(configuration); Objects.requireNonNull(credentials); Objects.requireNonNull(states);
            Objects.requireNonNull(actors); Objects.requireNonNull(backend); Objects.requireNonNull(limits);
            var store = new SharedLoginAttemptStore(backend,pseudonymKey,namespace,clock);
            var tokens = new ExternalJwtKeyLoader().load(configuration,externalKeys,clock);
            var attempts = new WindowedLoginAttemptGate(store,clock,limits);
            var login = new LoginAcademic(credentials,states,actors,new BCryptAcademicPasswordVerifier(),tokens,attempts,clock,comparisonHash);
            return new Components(tokens,new AuthenticateAcademicToken(tokens,states,actors,clock),
                new AcademicLoginHttpHandler(new AcademicLoginFacade(login)));
        } catch (RuntimeException unavailable) { throw new AcademicAuthConfigurationException(); }
    }
    public record Components(Rs256AcademicTokens tokens, AuthenticateAcademicToken authentication, AcademicLoginHttpHandler loginHttp) {
        @Override public String toString() { return "PreparedAcademicAuthentication[disabled,redacted]"; }
    }
}
