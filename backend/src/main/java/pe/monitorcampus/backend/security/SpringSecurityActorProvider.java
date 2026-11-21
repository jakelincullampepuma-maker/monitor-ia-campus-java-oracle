package pe.monitorcampus.backend.security;

import java.util.OptionalLong;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import pe.monitorcampus.application.AuthenticatedActorProvider;

/**
 * Projects an already verified Spring Security identity into the application port.
 * Deliberately not a component or bean: registration requires a reviewed authentication source
 * that validates identity and maps its subject to an existing academic user first.
 * Roles and account state remain the responsibility of the academic repository and domain.
 */
public final class SpringSecurityActorProvider implements AuthenticatedActorProvider {
    @Override
    public OptionalLong authenticatedUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || authentication instanceof AnonymousAuthenticationToken
            || !(authentication.getPrincipal() instanceof AcademicPrincipal principal)) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(principal.userId());
    }
}
