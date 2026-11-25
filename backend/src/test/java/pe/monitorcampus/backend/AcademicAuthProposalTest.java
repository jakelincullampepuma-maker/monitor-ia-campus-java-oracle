package pe.monitorcampus.backend;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Offline contract consistency, not a password verifier, issuer or Oracle syntax test. */
class AcademicAuthProposalTest {
    @Test void versionedLoginSpecializesLegacyFieldsWithoutPromisingPersistentRememberMe() {
        var legacy = document("api/schemas/LoginRequest.schema.json");
        var request = document("api/proposals/schemas/AcademicLoginRequestV1.schema.json");
        assertEquals(Set.of("identificador", "password", "recordarme"), legacy.getAsJsonObject("properties").keySet());
        assertFalse(legacy.get("additionalProperties").getAsBoolean());
        assertEquals("../../schemas/LoginRequest.schema.json", request.getAsJsonArray("allOf").get(0).getAsJsonObject().get("$ref").getAsString());
        var refinements = request.getAsJsonArray("allOf").get(1).getAsJsonObject().getAsJsonObject("properties");
        assertEquals(50, refinements.getAsJsonObject("identificador").get("maxLength").getAsInt());
        assertEquals(72, refinements.getAsJsonObject("password").get("x-max-utf8-bytes").getAsInt());
        assertEquals("NONE", refinements.getAsJsonObject("password").get("x-transformations").getAsString());
        assertFalse(refinements.getAsJsonObject("recordarme").get("const").getAsBoolean());
        var basePassword = legacy.getAsJsonObject("properties").getAsJsonObject("password");
        assertEquals(72, basePassword.get("maxLength").getAsInt());
        assertEquals(72, basePassword.get("x-max-utf8-bytes").getAsInt());
        assertEquals("NONE", basePassword.get("x-transformations").getAsString());
        var openapiPassword = document("api/openapi.json").getAsJsonObject("components").getAsJsonObject("schemas")
            .getAsJsonObject("LoginRequest").getAsJsonObject("properties").getAsJsonObject("password");
        assertEquals(basePassword, openapiPassword, "Shared schema and bundled OpenAPI must promise the same input");
    }

    @Test void loginResponseIsSeparateFromLegacyProfileShapeAndReturnsNoRefreshCredential() {
        var legacy = document("api/schemas/TokenResponse.schema.json");
        var proposed = document("api/proposals/schemas/AcademicTokenResponseV1.schema.json");
        assertTrue(legacy.getAsJsonObject("properties").has("nombre"));
        assertEquals(Set.of("access_token", "token_type", "expires_in", "rol"), proposed.getAsJsonObject("properties").keySet());
        assertFalse(proposed.get("additionalProperties").getAsBoolean());
        assertEquals(300, proposed.getAsJsonObject("properties").getAsJsonObject("expires_in").get("maximum").getAsInt());
        var login = document("api/proposals/auth-v1.openapi.json").getAsJsonObject("paths")
            .getAsJsonObject("/api/v1/auth/login").getAsJsonObject("post");
        assertEquals("PROPOSED_NOT_IMPLEMENTED", login.get("x-implementation-status").getAsString());
        assertTrue(login.getAsJsonArray("security").isEmpty());
        assertFalse(login.get("x-database-writes").getAsBoolean());
        assertTrue(login.getAsJsonObject("responses").has("429"));
        assertEquals("no-store", login.getAsJsonObject("responses").getAsJsonObject("200")
            .getAsJsonObject("headers").getAsJsonObject("Cache-Control").getAsJsonObject("schema").get("const").getAsString());
    }

    @Test void jwtProposalSeparatesCurrentCredentialStateFromNonexistentPersistentSessions() {
        var spec = document("api/proposals/auth-v1.openapi.json");
        var policy = spec.getAsJsonObject("x-jwt-policy-proposal");
        assertFalse(policy.get("persistentSessions").getAsBoolean());
        assertFalse(policy.get("refreshToken").getAsBoolean());
        assertTrue(policy.get("credentialVersionCheckedOnEveryRequest").getAsBoolean());
        var schemas = spec.getAsJsonObject("components").getAsJsonObject("schemas");
        var claims = schemas.getAsJsonObject("AcademicAccessTokenClaimsV1").getAsJsonObject("properties");
        assertEquals(Set.of("iss", "aud", "sub", "iat", "nbf", "exp", "jti", "cred_ver", "token_use"), claims.keySet());
        assertEquals("string", claims.getAsJsonObject("sub").get("type").getAsString());
        var header = schemas.getAsJsonObject("AcademicAccessTokenHeaderV1").getAsJsonObject("properties");
        assertEquals(Set.of("alg", "typ", "kid"), header.keySet());
        assertEquals("RS256", header.getAsJsonObject("alg").get("const").getAsString());
        assertEquals("at+jwt", header.getAsJsonObject("typ").get("const").getAsString());
    }

    private static JsonObject document(String relative) {
        try {
            Path root = Path.of("").toAbsolutePath();
            while (root != null && !Files.isDirectory(root.resolve("api/proposals"))) root = root.getParent();
            if (root == null) throw new IllegalStateException("Repository API proposals not found");
            return JsonParser.parseString(Files.readString(root.resolve(relative))).getAsJsonObject();
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Cannot read offline auth proposal");
        }
    }
}
