package pe.monitorcampus.application.auth;

public final class LoginThrottled extends RuntimeException {
    private final int retryAfterSeconds;
    public LoginThrottled(int retryAfterSeconds) {
        super("Login temporarily restricted");
        if (retryAfterSeconds < 1 || retryAfterSeconds > 3600) throw new IllegalArgumentException("Invalid retry interval");
        this.retryAfterSeconds = retryAfterSeconds;
    }
    public int retryAfterSeconds() { return retryAfterSeconds; }
}
