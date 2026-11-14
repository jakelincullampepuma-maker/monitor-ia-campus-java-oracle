package pe.monitorcampus.oracleadapter;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
class OracleTransportTest {
    @TempDir Path temporary;
    private static final String URL = "jdbc:oracle:thin:@tcps://db.example.invalid:2484/FREEPDB1";
    private static final String TEST_PASSWORD = "unit-test-only";
    @Test void plaintextIsRejectedBeforeConnecting() { assertThrows(IllegalArgumentException.class,()->OracleConfiguration.requireSecureUrl("jdbc:oracle:thin:@localhost:1521/X")); }
    @Test void identityVerificationCannotBeDisabled() { assertThrows(IllegalArgumentException.class,()->OracleConfiguration.requireSecureUrl(URL + "?ssl_server_dn_match=false")); }
    @Test void tcpsShapeCanBeConfiguredWithoutContactingServer() { assertDoesNotThrow(()->OracleConfiguration.requireSecureUrl("jdbc:oracle:thin:@tcps://db.example.invalid:2484/FREEPDB1")); }
    @Test void otherPdbOrMissingServiceIsRejected() {
        for (var url : new String[]{"jdbc:oracle:thin:@tcps://db.example.invalid:2484/OTHER", "jdbc:oracle:thin:@tcps://db.example.invalid:2484/", "jdbc:oracle:thin:@tcps://db.example.invalid/FREEPDB1"})
            assertThrows(IllegalArgumentException.class, () -> OracleConfiguration.requireSecureUrl(url));
    }
    @Test void inlineCredentialsAndInvalidPortsAreRejected() {
        for (var url : new String[]{"jdbc:oracle:thin:@tcps://name:secret@db.example.invalid:2484/FREEPDB1", "jdbc:oracle:thin:@tcps://db.example.invalid:0/FREEPDB1", "jdbc:oracle:thin:@tcps://db.example.invalid:65536/FREEPDB1"})
            assertThrows(IllegalArgumentException.class, () -> OracleConfiguration.requireSecureUrl(url));
    }
    @Test void ownerAndBlankCredentialsFailBeforeOpeningAnyPool() {
        var configuration = new OracleConfiguration();
        for (var user : new String[]{"MONITOR_IA_V2", "SYS", "system", "\"MONITOR_IA_V2\"", "SYS AS SYSDBA", "", null})
            assertThrows(IllegalArgumentException.class, () -> configuration.oracleDataSource(URL, user, TEST_PASSWORD, "", "", "PKCS12"));
    }

    @Test void trustedStoreConfiguresPoolWithoutOpeningAConnection() throws Exception {
        Path file = truststore(true);
        var config = OracleConfiguration.poolConfig(URL, "CAMPUS_APP", TEST_PASSWORD,
            file.toString(), TEST_PASSWORD, "PKCS12");
        assertEquals("true", config.getDataSourceProperties().getProperty("oracle.net.ssl_server_dn_match"));
        assertEquals(file.toRealPath().toString(), config.getDataSourceProperties().getProperty("javax.net.ssl.trustStore"));
        assertEquals("PKCS12", config.getDataSourceProperties().getProperty("javax.net.ssl.trustStoreType"));
        assertTrue(config.isReadOnly());
        assertEquals(3, config.getMaximumPoolSize());
        assertEquals("10000", config.getDataSourceProperties().getProperty("oracle.jdbc.ReadTimeout"));
    }

    @Test void missingInvalidAndEmptyTruststoresFailBeforeOpeningAPool() throws Exception {
        Path empty = truststore(false);
        for (String file : new String[]{null, "", "relative.p12", temporary.resolve("absent.p12").toString(), empty.toString()})
            assertThrows(IllegalArgumentException.class,
                () -> OracleConfiguration.poolConfig(URL, "CAMPUS_APP", TEST_PASSWORD, file, TEST_PASSWORD, "PKCS12"));
        Path valid = truststore(true);
        assertThrows(IllegalArgumentException.class,
            () -> OracleConfiguration.poolConfig(URL, "CAMPUS_APP", TEST_PASSWORD, valid.toString(), "wrong", "PKCS12"));
        assertThrows(IllegalArgumentException.class,
            () -> OracleConfiguration.poolConfig(URL, "CAMPUS_APP", TEST_PASSWORD, valid.toString(), "", "PKCS12"));
        assertThrows(IllegalArgumentException.class,
            () -> OracleConfiguration.poolConfig(URL, "CAMPUS_APP", TEST_PASSWORD, valid.toString(), TEST_PASSWORD, "SSO"));
    }

    @Test void keyEntriesAreRejected() throws Exception {
        var store = KeyStore.getInstance("PKCS12");
        store.load(null, TEST_PASSWORD.toCharArray());
        store.setEntry("not-a-trust-anchor", new KeyStore.SecretKeyEntry(
            new javax.crypto.spec.SecretKeySpec(new byte[16], "AES")),
            new KeyStore.PasswordProtection(TEST_PASSWORD.toCharArray()));
        Path file = temporary.resolve("private.p12");
        try (var output = Files.newOutputStream(file)) { store.store(output, TEST_PASSWORD.toCharArray()); }
        assertThrows(IllegalArgumentException.class,
            () -> OracleConfiguration.poolConfig(URL, "CAMPUS_APP", TEST_PASSWORD, file.toString(), TEST_PASSWORD, "PKCS12"));
    }

    private Path truststore(boolean withCertificate) throws Exception {
        var store = KeyStore.getInstance("PKCS12");
        store.load(null, TEST_PASSWORD.toCharArray());
        if (withCertificate) {
            // Reuse one public JDK trust anchor; no private certificate or external network.
            var publicRoots = KeyStore.getInstance(Path.of(System.getProperty("java.home"), "lib", "security", "cacerts").toFile(),
                "changeit".toCharArray());
            store.setCertificateEntry("public-test-anchor", publicRoots.getCertificate(publicRoots.aliases().nextElement()));
        }
        Path file = temporary.resolve(withCertificate ? "trusted.p12" : "empty.p12");
        try (var output = Files.newOutputStream(file)) { store.store(output, TEST_PASSWORD.toCharArray()); }
        return file;
    }
}
