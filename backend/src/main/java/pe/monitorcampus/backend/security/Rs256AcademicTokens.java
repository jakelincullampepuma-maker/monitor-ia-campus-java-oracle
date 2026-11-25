package pe.monitorcampus.backend.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.math.BigDecimal;
import java.net.URI;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.auth.AcademicTokenIssuer;
import pe.monitorcampus.application.auth.AcademicTokenVerifier;
import pe.monitorcampus.application.identity.AcademicIdentityPolicy;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;
import pe.monitorcampus.application.identity.ExternalSubject;

/** Real Nimbus signing/verification, with explicit externally supplied keys. No bean or key loader. */
public final class Rs256AcademicTokens implements AcademicTokenIssuer, AcademicTokenVerifier {
    private static final Set<String> CLAIMS = Set.of("iss","aud","sub","iat","nbf","exp","jti","cred_ver","token_use");
    private static final Set<String> HEADERS = Set.of("alg","typ","kid");
    private final AcademicIdentityPolicy policy;
    private final Clock clock;
    private final String signingKeyId;
    private final RSAPrivateKey signingKey;
    private final Map<String, RSAPublicKey> publicKeys;

    public Rs256AcademicTokens(AcademicIdentityPolicy policy, Clock clock, String signingKeyId,
                              RSAPrivateKey signingKey, Map<String, RSAPublicKey> publicKeys) {
        this.policy = Objects.requireNonNull(policy);
        this.clock = Objects.requireNonNull(clock);
        this.signingKey = Objects.requireNonNull(signingKey);
        this.publicKeys = Map.copyOf(publicKeys);
        this.signingKeyId = signingKeyId;
        URI issuer = URI.create(policy.issuer());
        if (!"https".equals(issuer.getScheme()) || issuer.getHost() == null || issuer.getUserInfo() != null
            || issuer.getQuery() != null || issuer.getFragment() != null
            || !policy.maximumLifetime().equals(Duration.ofSeconds(300))
            || signingKeyId == null || !signingKeyId.matches("[A-Za-z0-9_-]{1,64}")
            || signingKey.getModulus().bitLength() < 3072 || !this.publicKeys.containsKey(signingKeyId)
            || !signingKey.getModulus().equals(this.publicKeys.get(signingKeyId).getModulus()))
            throw new IllegalArgumentException("Invalid explicit academic JWT configuration");
        this.publicKeys.forEach((id, key) -> {
            if (!id.matches("[A-Za-z0-9_-]{1,64}") || key.getModulus().bitLength() < 3072)
                throw new IllegalArgumentException("Invalid verification key configuration");
        });
    }

    @Override public Issued issue(long userId, long credentialVersion) {
        // Use the same bounded subject/version model as verified requests.
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiry = now.plusSeconds(300);
        new Verified(userId, credentialVersion, now, expiry);
        try {
            var header = new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(signingKeyId).build();
            var claims = new JWTClaimsSet.Builder().issuer(policy.issuer()).audience(policy.audience())
                .subject(Long.toString(userId)).issueTime(Date.from(now)).notBeforeTime(Date.from(now))
                .expirationTime(Date.from(expiry)).jwtID(UUID.randomUUID().toString())
                .claim("cred_ver", credentialVersion).claim("token_use", "access").build();
            var token = new SignedJWT(header, claims);
            token.sign(new RSASSASigner(signingKey));
            return new Issued(token.serialize(), 300);
        } catch (JOSEException | RuntimeException failure) {
            throw new AcademicIdentityUnavailable();
        }
    }

    @Override public Verified verify(String compact) {
        if (compact == null || compact.isEmpty() || compact.length() > 8192
            || !compact.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))
            throw new AcademicAuthenticationRequired();
        try {
            var jwt = SignedJWT.parse(compact);
            var header = jwt.getHeader();
            var key = publicKeys.get(header.getKeyID());
            if (!header.toJSONObject().keySet().equals(HEADERS) || !JWSAlgorithm.RS256.equals(header.getAlgorithm())
                || !new JOSEObjectType("at+jwt").equals(header.getType()) || key == null
                || !jwt.verify(new RSASSAVerifier(key))) throw new AcademicAuthenticationRequired();
            var raw = jwt.getPayload().toJSONObject();
            if (raw == null || !raw.keySet().equals(CLAIMS)
                || !(raw.get("sub") instanceof String subject) || !subject.matches("[1-9][0-9]{0,9}")
                || !(raw.get("iss") instanceof String issuer) || !(raw.get("aud") instanceof String audience)
                || !"access".equals(raw.get("token_use")) || !(raw.get("jti") instanceof String tokenId)
                || !UUID.fromString(tokenId).toString().equals(tokenId)) throw new AcademicAuthenticationRequired();
            Instant issued = Instant.ofEpochSecond(integer(raw.get("iat")));
            Instant notBefore = Instant.ofEpochSecond(integer(raw.get("nbf")));
            Instant expiry = Instant.ofEpochSecond(integer(raw.get("exp")));
            if (!issued.equals(notBefore) || !Duration.between(issued, expiry).equals(policy.maximumLifetime())
                || !policy.accepts(new ExternalSubject(issuer, subject), audience, issued, notBefore, expiry, clock.instant()))
                throw new AcademicAuthenticationRequired();
            return new Verified(Long.parseLong(subject), integer(raw.get("cred_ver")), issued, expiry);
        } catch (JOSEException | ParseException | RuntimeException invalid) {
            throw new AcademicAuthenticationRequired();
        }
    }

    private static long integer(Object value) {
        if (!(value instanceof Number number)) throw new AcademicAuthenticationRequired();
        long result = new BigDecimal(number.toString()).longValueExact();
        if (result < 0) throw new AcademicAuthenticationRequired();
        return result;
    }

    @Override public String toString() { return "Rs256AcademicTokens[configured,redacted]"; }
}
