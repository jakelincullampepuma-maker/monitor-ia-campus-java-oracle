package pe.monitorcampus.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.auth.AuthenticateAcademicToken;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

/**
 * Explicit, unregistered adapter. No component/bean or production filter-chain installation.
 * Only real signature + live account/version verification can construct the trusted principal.
 */
public final class VerifiedAcademicContextFilter extends OncePerRequestFilter {
    private final AuthenticateAcademicToken authentication;
    private final RequestMatcher academicRequests;

    public VerifiedAcademicContextFilter(AuthenticateAcademicToken authentication, RequestMatcher academicRequests) {
        this.authentication = Objects.requireNonNull(authentication);
        this.academicRequests = Objects.requireNonNull(academicRequests);
    }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.equals("/api/v1/status") || path.equals("/api/v1/auth/login") || !academicRequests.matches(request);
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        // Do not reuse any pre-existing authentication supplied by another unapproved mechanism.
        SecurityContextHolder.clearContext();
        try {
            var headers = Collections.list(request.getHeaders("Authorization"));
            if (!headers.isEmpty()) {
                if (headers.size() != 1 || !headers.getFirst().regionMatches(true, 0, "Bearer ", 0, 7)
                    || headers.getFirst().length() > 8199) throw new AcademicAuthenticationRequired();
                long id = authentication.authenticate(headers.getFirst().substring(7));
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(new AcademicPrincipal(id), null, List.of()));
                SecurityContextHolder.setContext(context);
            }
            chain.doFilter(request, response);
        } catch (AcademicAuthenticationRequired rejected) {
            error(response, 401, "Identidad academica autenticada requerida.");
        } catch (AcademicIdentityUnavailable unavailable) {
            error(response, 503, "Servicio de identidad temporalmente no disponible.");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static void error(HttpServletResponse response, int status, String detail) throws IOException {
        response.setStatus(status); response.setContentType("application/json"); response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"detail\":\"" + detail + "\"}");
    }
}
