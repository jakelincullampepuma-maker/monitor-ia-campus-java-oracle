package pe.monitorcampus.client;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/** Per-client/per-web-session memory only. No persistence, refresh, global singleton or token logging. */
public final class AcademicSession {
    private final Clock clock;
    private String token;
    private String role;
    private Instant expires;
    private long generation;
    private boolean demo;
    public AcademicSession() { this(Clock.systemUTC()); }
    public AcademicSession(Clock clock) { this.clock = Objects.requireNonNull(clock); }
    synchronized void install(String token, String type, int seconds, String role) {
        clear();
        if (token == null || token.isEmpty() || token.length() > 8192
            || token.chars().anyMatch(c -> c <= 32 || c >= 127) || !"bearer".equals(type)
            || seconds < 1 || seconds > 300 || !("estudiante".equals(role) || "profesor".equals(role)))
            throw new AcademicFailure(502);
        this.token = token; this.role = role; this.expires = clock.instant().plusSeconds(seconds);
    }
    synchronized long beginLogin() { clear();return generation; }
    synchronized void installIfCurrent(long attempt,String token,String type,int seconds,String role,boolean demo) {
        if(attempt!=generation)throw new AcademicFailure(401);
        install(token,type,seconds,role);
        this.demo=demo;
    }
    record RequestCredential(String token,long generation) {
        @Override public String toString(){return "RequestCredential[redacted]";}
    }
    synchronized RequestCredential credential(){return new RequestCredential(bearer(),generation);}
    synchronized boolean current(RequestCredential credential){return active() && generation==credential.generation() && token.equals(credential.token());}
    synchronized void clearIfCurrent(RequestCredential credential){if(current(credential))clear();}
    public synchronized String bearer() {
        if (token == null || !clock.instant().isBefore(expires)) { clear(); throw new AcademicFailure(401); }
        return token;
    }
    public synchronized String roleForDisplay() { bearer(); return role; }
    public synchronized boolean isDemoSource(){bearer();return demo;}
    public synchronized int remainingSeconds() { bearer();return (int)Math.max(1,java.time.Duration.between(clock.instant(),expires).getSeconds()); }
    public synchronized boolean active() { try { bearer(); return true; } catch (AcademicFailure missing) { return false; } }
    public synchronized void clear() { generation++;token = null; role = null; expires = null;demo=false; }
    @Override public String toString() { return "AcademicSession[redacted]"; }
}
