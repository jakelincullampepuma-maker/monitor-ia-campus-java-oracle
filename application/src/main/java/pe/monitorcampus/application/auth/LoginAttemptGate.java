package pe.monitorcampus.application.auth;

/** Required atomic reservation before every login, including successful and unknown identifiers.
 * The trusted HTTP adapter supplies the source key; it is never an academic identity.
 * A production implementation needs bounded shared storage and trusted proxy configuration.
 */
@FunctionalInterface
public interface LoginAttemptGate {
    Decision reserve(String identifier, String trustedSourceKey);

    record Decision(boolean allowed, int retryAfterSeconds) {
        public Decision {
            if (allowed ? retryAfterSeconds != 0 : retryAfterSeconds < 1 || retryAfterSeconds > 3600)
                throw new IllegalArgumentException("Invalid login attempt decision");
        }
    }
}
