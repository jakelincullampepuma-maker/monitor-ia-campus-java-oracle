package pe.monitorcampus.application.auth;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.contracts.CampusRole;

/** Internal login only: no controller, bean, default account, credential writes or fallback source. */
public final class LoginAcademic {
    private final AcademicCredentials credentials;
    private final CredentialStateQueries states;
    private final AcademicActorQueries actors;
    private final PasswordVerification passwords;
    private final AcademicTokenIssuer tokens;
    private final LoginAttemptGate attempts;
    private final Clock clock;
    private final String unknownUserBcryptHash;

    public LoginAcademic(AcademicCredentials credentials, CredentialStateQueries states,
        AcademicActorQueries actors, PasswordVerification passwords, AcademicTokenIssuer tokens,
        LoginAttemptGate attempts, Clock clock, String unknownUserBcryptHash) {
        this.credentials = Objects.requireNonNull(credentials); this.states = Objects.requireNonNull(states);
        this.actors = Objects.requireNonNull(actors); this.passwords = Objects.requireNonNull(passwords);
        this.tokens = Objects.requireNonNull(tokens); this.attempts = Objects.requireNonNull(attempts);
        this.clock = Objects.requireNonNull(clock);
        // Explicit equal-cost verification target, not an account or a usable login credential.
        if (unknownUserBcryptHash == null || !unknownUserBcryptHash.matches("\\$2b\\$(12|13|14)\\$[./A-Za-z0-9]{53}"))
            throw new IllegalArgumentException("Explicit BCrypt verification target required");
        this.unknownUserBcryptHash = unknownUserBcryptHash;
    }

    public Result execute(String identifier, char[] password, boolean remember, String trustedSourceKey) {
        if (identifier == null || identifier.length() > 100 || identifier.codePointCount(0,identifier.length()) < 3
            || identifier.codePointCount(0,identifier.length()) > 50 || remember
            || identifier.codePoints().anyMatch(point -> Character.isISOControl(point) || (point >= 0xD800 && point <= 0xDFFF))
            || trustedSourceKey == null || !trustedSourceKey.matches("[A-Za-z0-9_-]{16,128}"))
            throw new InvalidAcademicLogin();
        try (var input = PasswordInput.copyOf(password)) {
            var decision = dependency(() -> attempts.reserve(identifier, trustedSourceKey));
            if (!decision.allowed()) throw new LoginThrottled(decision.retryAfterSeconds());
            var candidate = dependency(() -> credentials.findByIdentifier(identifier));
            String encoded = candidate.map(AcademicCredentials.Credential::bcryptHash).orElse(unknownUserBcryptHash);
            boolean matches = dependency(() -> input.matches(passwords, encoded));
            if (candidate.isEmpty() || !matches) throw new AcademicAuthenticationRequired();
            var credential = candidate.orElseThrow();
            var initial = credential.state();
            var state = dependency(() -> states.findByUserId(initial.userId())).orElseThrow(AcademicAuthenticationRequired::new);
            if (!initial.usableAt(clock.instant()) || state.userId() != initial.userId()
                || state.version() != initial.version() || !state.usableAt(clock.instant()))
                throw new AcademicAuthenticationRequired();
            var actor = dependency(() -> actors.findByUserId(state.userId())).orElseThrow(AcademicAuthenticationRequired::new);
            if (actor.userId() != state.userId() || !actor.active()
                || (actor.role() != CampusRole.estudiante && actor.role() != CampusRole.profesor))
                throw new AcademicAuthenticationRequired();
            // Recheck time after dependency calls; a blocked credential never issues a token.
            if (!state.usableAt(clock.instant())) throw new AcademicAuthenticationRequired();
            return new Result(dependency(() -> tokens.issue(state.userId(), state.version())), actor.role());
        }
    }

    private static <T> T dependency(Supplier<T> operation) {
        try { return Objects.requireNonNull(operation.get()); }
        catch (RuntimeException unavailable) { throw new AcademicIdentityUnavailable(); }
    }

    public record Result(AcademicTokenIssuer.Issued token, CampusRole role) {
        public Result { Objects.requireNonNull(token); Objects.requireNonNull(role); }
        @Override public String toString() { return "AcademicLoginResult[redacted]"; }
    }
    @Override public String toString() { return "LoginAcademic[redacted]"; }
}
