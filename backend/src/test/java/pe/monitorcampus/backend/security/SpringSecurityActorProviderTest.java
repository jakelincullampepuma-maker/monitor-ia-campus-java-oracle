package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Tokens below are unit fixtures only. No authentication source is registered in the backend. */
class SpringSecurityActorProviderTest {
    private final SpringSecurityActorProvider provider = new SpringSecurityActorProvider();

    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test void emptyContextHasNoAcademicIdentity() {
        SecurityContextHolder.clearContext();
        assertTrue(provider.authenticatedUserId().isEmpty());
    }

    @Test void anonymousTokenCannotSupplyAnAcademicIdentity() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
            "unit-fixture", new AcademicPrincipal(71), List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        assertTrue(provider.authenticatedUserId().isEmpty());
    }

    @Test void unverifiedTokenCannotSupplyAnAcademicIdentity() {
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.unauthenticated(new AcademicPrincipal(71), null));
        assertTrue(provider.authenticatedUserId().isEmpty());
    }

    @Test void authenticatedNamesAndAuthoritiesCannotSubstituteForMappedIdentity() {
        for (var principal : List.of("71", "CAMPUS_APP", 71L)) {
            SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_ESTUDIANTE"))));
            assertTrue(provider.authenticatedUserId().isEmpty());
        }
    }

    @Test void mappedIdentityIsReadFromCurrentContextWithoutCachingOrUsingRoles() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            new AcademicPrincipal(71), null, List.of()));
        assertEquals(71, provider.authenticatedUserId().orElseThrow());
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            new AcademicPrincipal(72), null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        assertEquals(72, provider.authenticatedUserId().orElseThrow());
        SecurityContextHolder.clearContext();
        assertTrue(provider.authenticatedUserId().isEmpty());
    }

    @Test void invalidAcademicIdsCannotBecomePrincipals() {
        for (long id : new long[]{Long.MIN_VALUE, -1, 0})
            assertThrows(IllegalArgumentException.class, () -> new AcademicPrincipal(id));
    }
}
