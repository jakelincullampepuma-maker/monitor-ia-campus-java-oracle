package pe.monitorcampus.oracleadapter;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.security.KeyStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OracleAuthPreparationTest {
    @TempDir Path temporary;
    final String url="jdbc:oracle:thin:@tcps://db.example.invalid:2484/FREEPDB1";
    final String secret="offline-only";

    @Test void authPoolIsDistinctReadOnlyTcpsAndLazyWithoutConnecting() throws Exception {
        Path file=truststore();
        var config=OracleAuthPreparationConfiguration.poolConfig(url,"CAMPUS_AUTH",secret,file.toString(),secret,"PKCS12");
        assertEquals("campus-oracle-auth-readonly",config.getPoolName()); assertTrue(config.isReadOnly());
        assertEquals("true",config.getDataSourceProperties().getProperty("oracle.net.ssl_server_dn_match"));
        assertEquals("5000",config.getDataSourceProperties().getProperty("oracle.net.CONNECT_TIMEOUT"));
        assertFalse(config.getDataSourceProperties().containsKey("javax.net.ssl.keyStore"));
        assertNull(config.getConnectionInitSql());
        try (var pool=new OracleAuthPreparationConfiguration().campusAuthDataSource(url,"CAMPUS_AUTH",secret,file.toString(),secret,"PKCS12")) {
            assertFalse(pool.isRunning()); assertNull(pool.getHikariPoolMXBean());
            new JdbcAcademicAuthQueries(pool); assertFalse(pool.isRunning());
        }
    }

    @Test void missingSecretsOtherAccountsAndInvalidTransportFailBeforeOpeningAnyPool() {
        var config=new OracleAuthPreparationConfiguration();
        for (String user:new String[]{"CAMPUS_APP","MONITOR_AUTH_OWNER","MONITOR_IA_V2","SYS","",null})
            assertThrows(IllegalArgumentException.class,() -> config.campusAuthDataSource(url,user,secret,"",secret,"PKCS12"));
        for (String secretValue:new String[]{null,""," "})
            assertThrows(IllegalArgumentException.class,() -> config.campusAuthDataSource(url,"CAMPUS_AUTH",secretValue,"",secret,"PKCS12"));
        var failure=assertThrows(IllegalArgumentException.class,() -> config.campusAuthDataSource(url+"?ssl_server_dn_match=false","CAMPUS_AUTH",secret,"",secret,"PKCS12"));
        assertNull(failure.getCause()); assertFalse(failure.getMessage().contains("ssl_server"));
    }

    private Path truststore() throws Exception {
        var store=KeyStore.getInstance("PKCS12"); store.load(null,secret.toCharArray());
        var roots=KeyStore.getInstance(Path.of(System.getProperty("java.home"),"lib/security/cacerts").toFile(),"changeit".toCharArray());
        store.setCertificateEntry("public-test-anchor",roots.getCertificate(roots.aliases().nextElement()));
        Path file=temporary.resolve("ephemeral-test.p12");
        try (var output=Files.newOutputStream(file)) { store.store(output,secret.toCharArray()); }
        return file;
    }
}
