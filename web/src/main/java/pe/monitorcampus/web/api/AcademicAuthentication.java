package pe.monitorcampus.web.api;

import pe.monitorcampus.contracts.LoginRequest;

/** Future server-side client. Not wired to the visual login or to demo roles. */
public interface AcademicAuthentication {
    record Access(String accessToken, String tokenType, int expiresIn, String rol) {
        @Override public String toString() { return "AcademicAccess[REDACTED]"; }
    }
    Access login(LoginRequest request);
    static AcademicAuthentication unavailable() {
        return request -> { throw new AcademicBackend.Unavailable(); };
    }
}
