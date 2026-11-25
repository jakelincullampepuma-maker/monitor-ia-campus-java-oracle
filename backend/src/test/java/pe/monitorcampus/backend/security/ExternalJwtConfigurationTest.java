package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.*;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

/** Private material is generated in memory only. Filesystem tests use non-secret marker files. */
class ExternalJwtConfigurationTest {
    @TempDir Path temporary;
    final MutableClock clock = new MutableClock();

    static RSAKey key(boolean privatePart) {
        var builder = new RSAKey.Builder((RSAPublicKey)KEYS.getPublic()).keyID("offline-ephemeral")
            .algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE);
        if (privatePart) builder.privateKey((RSAPrivateKey)KEYS.getPrivate());
        return builder.build();
    }
    static ExternalJwtKeySource ephemeralSource() {
        return source(() -> new JsonMapper().writeValueAsBytes(new JWKSet(key(true)).toJSONObject(false)));
    }
    static ExternalJwtKeySource source(java.util.function.Supplier<byte[]> bytes) {
        return () -> new ByteArrayInputStream(bytes.get()) {
            @Override public void close() { Arrays.fill(buf,(byte)0); }
        };
    }
    JwtSigningConfiguration configuration() {
        return new JwtSigningConfiguration(POLICY,"offline-ephemeral",temporary.resolve("not-created.json").toAbsolutePath());
    }
    @Test void externalSourceLoadsActualKeyAndSignsWithTheExistingVerifierWithoutFiles() {
        var loaded = new ExternalJwtKeyLoader().load(configuration(),ephemeralSource(),clock);
        var token = loaded.issue(71,1);
        assertEquals(71,loaded.verify(token.value()).userId());
        assertFalse(Files.exists(configuration().externalKeyFile()),"No ephemeral private key may be written");
        assertEquals("JwtSigningConfiguration[redacted]",configuration().toString());
    }
    @Test void incompleteRelativeOrUnexpectedConfigurationFailsWithASanitizedError() {
        Map<String,String> valid = new HashMap<>(Map.of("issuer",POLICY.issuer(),"audience",POLICY.audience(),
            "lifetime-seconds","300","key-id","offline-ephemeral","key-file",temporary.resolve("not-created.json").toAbsolutePath().toString()));
        assertDoesNotThrow(() -> JwtSigningConfiguration.from(valid));
        for (String field : List.copyOf(valid.keySet())) {
            var missing = new HashMap<>(valid); missing.remove(field); rejectConfig(missing);
        }
        for (var change : Map.of("issuer","http://identity.example.invalid","lifetime-seconds","600","key-id","unexpected key",
            "key-file","relative.json","audience","wrong-api").entrySet()) {
            var invalid = new HashMap<>(valid); invalid.put(change.getKey(),change.getValue()); rejectConfig(invalid);
        }
        var extra = new HashMap<>(valid); extra.put("private-key","PRIVATE_SENTINEL"); rejectConfig(extra);
    }
    @Test void missingOversizedMalformedDuplicateOrPublicOnlyKeysCannotPrepareSigning() {
        var loader = new ExternalJwtKeyLoader();
        var sources = List.<ExternalJwtKeySource>of(
            () -> { throw new java.io.IOException("PRIVATE_SENTINEL"); },
            source(() -> new byte[65537]),
            source(() -> "{\"keys\":[],\"keys\":[]}".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
            source(() -> "{\"keys\":[],\"other\":\"PRIVATE_SENTINEL\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
            source(() -> new JsonMapper().writeValueAsBytes(new JWKSet(key(false)).toJSONObject(false))),
            source(() -> new JsonMapper().writeValueAsBytes(new JWKSet(List.of(key(true),key(true))).toJSONObject(false)))
        );
        for (var source : sources) {
            var failure = assertThrows(AcademicAuthConfigurationException.class,() -> loader.load(configuration(),source,clock));
            assertNull(failure.getCause()); assertFalse(failure.toString().contains("PRIVATE_SENTINEL"));
        }
    }
    @Test void unsupportedKeyMetadataMismatchedPrivateExponentAndWeakRsaAreRejected() throws Exception {
        var loader = new ExternalJwtKeyLoader();
        for (String field : List.of("alg","use","d","kid")) {
            var fields = new HashMap<>(key(true).toJSONObject());
            fields.put(field, switch(field) {
                case "alg" -> "HS256"; case "use" -> "enc"; case "kid" -> "other";
                default -> com.nimbusds.jose.util.Base64URL.encode(new byte[384]).toString();
            });
            var source = source(() -> new JsonMapper().writeValueAsBytes(Map.of("keys",List.of(fields))));
            assertThrows(AcademicAuthConfigurationException.class,() -> loader.load(configuration(),source,clock));
        }
        var generator = java.security.KeyPairGenerator.getInstance("RSA"); generator.initialize(2048);
        var weak = generator.generateKeyPair();
        var key = new RSAKey.Builder((RSAPublicKey)weak.getPublic()).privateKey((RSAPrivateKey)weak.getPrivate())
            .keyID("offline-ephemeral").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).build();
        assertThrows(AcademicAuthConfigurationException.class,() -> loader.load(configuration(),
            source(() -> new JsonMapper().writeValueAsBytes(new JWKSet(key).toJSONObject(false))),clock));
    }
    @Test void fileSourceRejectsRepositoryFilesMissingFilesAndBroadPermissionsWithoutPrintingPaths() throws Exception {
        Path repository = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        var inside = new PrivateJwtKeyFile(repository,repository.resolve("not-created.json"));
        assertThrows(AcademicAuthConfigurationException.class,inside::open);
        assertThrows(AcademicAuthConfigurationException.class,() -> new PrivateJwtKeyFile(repository,temporary.resolve("missing.json")).open());
        Path marker = temporary.resolve("non-secret-marker.json"); Files.writeString(marker,"{}");
        if (Files.getFileAttributeView(marker,PosixFileAttributeView.class)!=null) {
            Files.setPosixFilePermissions(marker,Set.of(PosixFilePermission.OWNER_READ,PosixFilePermission.OTHERS_READ));
        } else {
            var acl = Files.getFileAttributeView(marker,AclFileAttributeView.class);
            var entries = new ArrayList<>(acl.getAcl());
            entries.add(AclEntry.newBuilder().setType(AclEntryType.ALLOW)
                .setPrincipal(marker.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName("Everyone"))
                .setPermissions(AclEntryPermission.READ_DATA).build());
            acl.setAcl(entries);
        }
        var failure = assertThrows(AcademicAuthConfigurationException.class,() -> new PrivateJwtKeyFile(repository,marker).open());
        assertNull(failure.getCause()); assertFalse(failure.toString().contains(marker.toString()));
    }
    @Test void ownerOnlyExternalFileCanBeReadWithoutChangingItsPermissionsOrContent() throws Exception {
        Path marker = temporary.resolve("non-secret-private-marker.json"); Files.writeString(marker,"{}");
        if (Files.getFileAttributeView(marker,PosixFileAttributeView.class)!=null) {
            Files.setPosixFilePermissions(marker,Set.of(PosixFilePermission.OWNER_READ,PosixFilePermission.OWNER_WRITE));
        } else {
            var acl = Files.getFileAttributeView(marker,AclFileAttributeView.class);
            acl.setAcl(List.of(AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(acl.getOwner())
                .setPermissions(EnumSet.allOf(AclEntryPermission.class)).build()));
        }
        var source = new PrivateJwtKeyFile(Path.of(System.getProperty("user.dir")).toAbsolutePath(),marker);
        try (var input = source.open()) { assertEquals(2,input.readAllBytes().length); }
        assertEquals("{}",Files.readString(marker));
    }
    private static void rejectConfig(Map<String,String> values) {
        var error = assertThrows(AcademicAuthConfigurationException.class,() -> JwtSigningConfiguration.from(values));
        assertNull(error.getCause()); assertFalse(error.toString().contains("PRIVATE_SENTINEL"));
    }
}
