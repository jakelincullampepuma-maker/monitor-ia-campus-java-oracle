package pe.monitorcampus.application.auth;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.contracts.CampusRole;

/** Live version/account checks on every signed request. A JWT is not a stored session. */
public final class AuthenticateAcademicToken {
    private final AcademicTokenVerifier tokens;
    private final CredentialStateQueries states;
    private final AcademicActorQueries actors;
    private final Clock clock;

    public AuthenticateAcademicToken(AcademicTokenVerifier tokens, CredentialStateQueries states,
                                    AcademicActorQueries actors, Clock clock) {
        this.tokens = Objects.requireNonNull(tokens); this.states = Objects.requireNonNull(states);
        this.actors = Objects.requireNonNull(actors); this.clock = Objects.requireNonNull(clock);
    }

    public long authenticate(String compact) {
        AcademicTokenVerifier.Verified token;
        try { token = Objects.requireNonNull(tokens.verify(compact)); }
        catch (AcademicAuthenticationRequired invalid) { throw invalid; }
        catch (RuntimeException unavailable) { throw new AcademicIdentityUnavailable(); }
        if (!token.validAt(clock.instant())) throw new AcademicAuthenticationRequired();
        var state = dependency(() -> states.findByUserId(token.userId())).orElseThrow(AcademicAuthenticationRequired::new);
        if (state.userId() != token.userId() || state.version() != token.credentialVersion() || !state.usableAt(clock.instant()))
            throw new AcademicAuthenticationRequired();
        var actor = dependency(() -> actors.findByUserId(token.userId())).orElseThrow(AcademicAuthenticationRequired::new);
        if (actor.userId() != token.userId() || !actor.active()
            || (actor.role() != CampusRole.estudiante && actor.role() != CampusRole.profesor)
            || !state.usableAt(clock.instant()) || !token.validAt(clock.instant()))
            throw new AcademicAuthenticationRequired();
        return actor.userId();
    }

    private static <T> T dependency(Supplier<T> operation) {
        try { return Objects.requireNonNull(operation.get()); }
        catch (RuntimeException unavailable) { throw new AcademicIdentityUnavailable(); }
    }
}
