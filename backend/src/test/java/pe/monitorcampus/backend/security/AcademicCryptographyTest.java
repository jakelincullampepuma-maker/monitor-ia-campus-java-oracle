package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPrivateKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.AcademicAuthenticationRequired;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

class AcademicCryptographyTest {
    final MutableClock clock = new MutableClock();
    final Rs256AcademicTokens tokens = tokens(clock);

    @Test void realBcryptPreservesUnicodeAndSpacesAndRejectsChangedInput() {
        char[] random = password();
        char[] exact = (" " + new String(random) + "\u00e9 ").toCharArray();
        String encoded = hash(exact);
        var verifier = new BCryptAcademicPasswordVerifier();
        try (var input = PasswordInput.copyOf(exact)) {
            assertTrue(input.matches(verifier, encoded), "Exact UTF-8 input must verify");
            char[] changed = exact.clone(); changed[0] = '_';
            try (var other = PasswordInput.copyOf(changed)) {
                assertFalse(other.matches(verifier, encoded), "Whitespace must not be normalized");
            } finally { Arrays.fill(changed, '\0'); }
            assertFalse(input.toString().contains(new String(random)));
        } finally { Arrays.fill(random, '\0'); Arrays.fill(exact, '\0'); }
    }

    @Test void bcryptByteBoundaryAndMalformedUnicodeAreRejectedWithoutTruncation() {
        char[] boundary = "\u00e9".repeat(36).toCharArray(); // exactly 72 UTF-8 bytes
        try (var input = PasswordInput.copyOf(boundary)) {
            assertTrue(input.matches(new BCryptAcademicPasswordVerifier(), hash(boundary)));
        } finally { Arrays.fill(boundary, '\0'); }
        for (char[] invalid : List.of("\u00e9".repeat(37).toCharArray(), new char[0],
            new char[]{'\uD800'}, new char[]{'\uDC00'}, new char[]{'x',0,'y'}, new char[73]))
            assertThrows(InvalidAcademicLogin.class, () -> PasswordInput.copyOf(invalid));
        var closed = PasswordInput.copyOf(password()); closed.close();
        assertThrows(IllegalStateException.class, () -> closed.matches((p,h) -> true, "unused"));
    }

    @Test void unsupportedOrMalformedStoredHashFailsClosedWithoutRetainingIt() {
        var failure = assertThrows(AcademicIdentityUnavailable.class,
            () -> new BCryptAcademicPasswordVerifier().matches("not-a-credential", "PRIVATE_SENTINEL"));
        assertNull(failure.getCause());
        assertFalse(failure.toString().contains("PRIVATE_SENTINEL"));
    }

    @Test void genuineRs256RoundTripAndExactExpiration() {
        var issued = tokens.issue(71, 2);
        var verified = tokens.verify(issued.value());
        assertEquals(71, verified.userId()); assertEquals(2, verified.credentialVersion());
        assertEquals(300, issued.expiresIn()); assertEquals(NOW.plusSeconds(300), verified.expiresAt());
        clock.now = NOW.plusSeconds(299); assertDoesNotThrow(() -> tokens.verify(issued.value()));
        clock.now = NOW.plusSeconds(300); reject(issued.value());
        assertFalse(issued.toString().contains(issued.value()));
    }

    @Test void tamperingMalformedAndWrongSignatureCannotVerify() throws Exception {
        String compact = tokens.issue(71, 1).value();
        String[] segments = compact.split("\\.");
        byte[] signature = Base64.getUrlDecoder().decode(segments[2]); signature[0] ^= 1;
        reject(segments[0] + "." + segments[1] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature));
        Map<String,Object> altered = claims(); altered.put("sub", "72");
        reject(segments[0] + "." + new Payload(altered).toBase64URL() + "." + segments[2]);
        var other = keys();
        var jwt = new JWSObject(header(JWSAlgorithm.RS256), new Payload(claims()));
        jwt.sign(new RSASSASigner((RSAPrivateKey) other.getPrivate())); reject(jwt.serialize());
        for (String invalid : List.of("", "Bearer invalid", "x.y.z", "x".repeat(8193))) reject(invalid);
        reject(null);
    }

    @Test void unsafeAlgorithmAndUnexpectedHeaderAreRejectedEvenWithValidRsaSignature() throws Exception {
        reject(signed(claims(), header(JWSAlgorithm.RS512)));
        var header = new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
            .keyID("offline-ephemeral").jwkURL(java.net.URI.create("https://untrusted.example.invalid/keys")).build();
        reject(signed(claims(), header));
        reject(signed(claims(), new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("offline-ephemeral").build()));
        reject(signed(claims(), new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt")).keyID("unknown").build()));
        String payload = new Payload(claims()).toBase64URL().toString();
        for (String algorithm : List.of("none","HS256")) {
            String encodedHeader = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"alg\":\"" + algorithm + "\",\"typ\":\"at+jwt\",\"kid\":\"offline-ephemeral\"}").getBytes(StandardCharsets.UTF_8));
            reject(encodedHeader + "." + payload + ".AA");
        }
    }

    @Test void signedWrongClaimsAndTemporalBoundsFailClosed() throws Exception {
        for (var change : Map.<String,List<Object>>of(
            "iss", List.of("https://wrong.example.invalid"), "aud", List.of("wrong", List.of(POLICY.audience())),
            "sub", List.of("0","071","2147483648",71), "cred_ver", List.of(0,-1,1.5,2147483648L,"1"),
            "token_use", List.of("refresh"), "jti", List.of("not-uuid"),
            "iat", List.of(NOW.plusSeconds(1).getEpochSecond(), NOW.getEpochSecond()+0.5),
            "nbf", List.of(NOW.plusSeconds(1).getEpochSecond()),
            "exp", List.of(NOW.getEpochSecond(),NOW.plusSeconds(301).getEpochSecond())).entrySet()) {
            for (Object value : change.getValue()) {
                var claims = claims(); claims.put(change.getKey(), value); reject(signed(claims, header(JWSAlgorithm.RS256)));
            }
        }
        for (String field : claims().keySet()) {
            var claims = claims(); claims.remove(field); reject(signed(claims, header(JWSAlgorithm.RS256)));
        }
        var extra = claims(); extra.put("rol", "admin"); reject(signed(extra, header(JWSAlgorithm.RS256)));
    }

    private void reject(String compact) { assertThrows(AcademicAuthenticationRequired.class, () -> tokens.verify(compact)); }
    private static JWSHeader header(JWSAlgorithm algorithm) {
        return new JWSHeader.Builder(algorithm).type(new JOSEObjectType("at+jwt")).keyID("offline-ephemeral").build();
    }
    private static Map<String,Object> claims() {
        return new HashMap<>(Map.of("iss", POLICY.issuer(), "aud", POLICY.audience(), "sub", "71",
            "iat", NOW.getEpochSecond(), "nbf", NOW.getEpochSecond(), "exp", NOW.plusSeconds(300).getEpochSecond(),
            "jti", UUID.randomUUID().toString(), "cred_ver", 1L, "token_use", "access"));
    }
    private static String signed(Map<String,Object> claims, JWSHeader header) throws Exception {
        var jwt = new JWSObject(header, new Payload(claims));
        jwt.sign(new RSASSASigner((RSAPrivateKey) KEYS.getPrivate())); return jwt.serialize();
    }
}
