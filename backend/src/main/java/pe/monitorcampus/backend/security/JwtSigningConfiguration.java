package pe.monitorcampus.backend.security;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import pe.monitorcampus.application.identity.AcademicIdentityPolicy;

/** Explicit configuration only, without Spring registration, defaults, environment reads or secret values. */
public record JwtSigningConfiguration(AcademicIdentityPolicy policy, String signingKeyId, Path externalKeyFile) {
    private static final Set<String> NAMES = Set.of("issuer","audience","lifetime-seconds","key-id","key-file");
    public JwtSigningConfiguration {
        try {
            var issuer = java.net.URI.create(policy.issuer());
            if (!"https".equals(issuer.getScheme()) || issuer.getHost() == null || issuer.getUserInfo() != null
                || issuer.getQuery() != null || issuer.getFragment() != null
                || !policy.maximumLifetime().equals(Duration.ofSeconds(300))
                || !"monitor-campus-academic-api".equals(policy.audience())
                || signingKeyId == null || !signingKeyId.matches("[A-Za-z0-9_-]{1,64}")
                || externalKeyFile == null || !externalKeyFile.isAbsolute())
                throw new AcademicAuthConfigurationException();
        } catch (RuntimeException invalid) { throw new AcademicAuthConfigurationException(); }
    }
    public static JwtSigningConfiguration from(Map<String,String> values) {
        try {
            if (!values.keySet().equals(NAMES) || !"300".equals(values.get("lifetime-seconds")))
                throw new AcademicAuthConfigurationException();
            return new JwtSigningConfiguration(new AcademicIdentityPolicy(values.get("issuer"),values.get("audience"),
                Duration.ofSeconds(300)),values.get("key-id"),Path.of(values.get("key-file")));
        } catch (RuntimeException invalid) { throw new AcademicAuthConfigurationException(); }
    }
    @Override public String toString() { return "JwtSigningConfiguration[redacted]"; }
}
