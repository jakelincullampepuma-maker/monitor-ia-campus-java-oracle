package pe.monitorcampus.oracleadapter;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.Locale;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import pe.monitorcampus.application.CourseQueries;
import pe.monitorcampus.application.AcademicRecordAccessQueries;
@Configuration(proxyBeanMethods=false)
@Profile("oracle")
public class OracleConfiguration {
    @Bean
    public CourseQueries courseQueries(@Qualifier("oracleDataSource") DataSource oracleDataSource) {
        return new JdbcCourseQueries(oracleDataSource);
    }
    @Bean
    public AcademicRecordAccessQueries academicRecordAccessQueries(@Qualifier("oracleDataSource") DataSource oracleDataSource) {
        return new JdbcAcademicRecordAccessQueries(oracleDataSource);
    }
    @Bean(destroyMethod="close")
    public DataSource oracleDataSource(@Value("${ORACLE_JDBC_URL}") String url,
        @Value("${ORACLE_DB_USER}") String user, @Value("${ORACLE_DB_PASSWORD}") String password,
        @Value("${ORACLE_TRUSTSTORE_PATH}") String truststore,
        @Value("${ORACLE_TRUSTSTORE_PASSWORD}") String truststorePassword,
        @Value("${ORACLE_TRUSTSTORE_TYPE:PKCS12}") String truststoreType) {
        return new HikariDataSource(poolConfig(url, user, password, truststore, truststorePassword, truststoreType));
    }

    // Build and validate without contacting Oracle, also used by offline tests.
    static HikariConfig poolConfig(String url, String user, String password,
        String truststore, String truststorePassword, String truststoreType) {
        requireSecureUrl(url);
        if (user == null || password == null || user.isBlank() || password.isBlank()) throw new IllegalArgumentException("Oracle credentials must be supplied privately");
        if (!user.matches("[A-Za-z][A-Za-z0-9_]{0,127}"))
            throw new IllegalArgumentException("Use a simple dedicated Oracle runtime username without quoting or privilege suffixes");
        if (user.equalsIgnoreCase("MONITOR_IA_V2") || user.equalsIgnoreCase("SYS") || user.equalsIgnoreCase("SYSTEM"))
            throw new IllegalArgumentException("Use a dedicated runtime account, never the schema owner or DBA");
        String type = truststoreType == null ? "" : truststoreType.toUpperCase(Locale.ROOT);
        String truststorePath = validateTruststore(truststore, truststorePassword, type);
        var config = new HikariConfig();
        config.setJdbcUrl(url); config.setUsername(user); config.setPassword(password);
        config.setPoolName("campus-oracle-readonly");
        config.setMaximumPoolSize(3); config.setMinimumIdle(0); config.setConnectionTimeout(10000);
        // Advisory JDBC flag only. Oracle object grants enforce authorization.
        config.setReadOnly(true);
        // Preserve the session time zone supplied at logon: no initialization SQL
        // or replacement time-zone setter. Current course reads have no temporal fields.
        config.setInitializationFailTimeout(1000);
        config.addDataSourceProperty("oracle.net.ssl_server_dn_match", "true");
        config.addDataSourceProperty("javax.net.ssl.trustStore", truststorePath);
        config.addDataSourceProperty("javax.net.ssl.trustStorePassword", truststorePassword);
        config.addDataSourceProperty("javax.net.ssl.trustStoreType", type);
        config.addDataSourceProperty("oracle.net.CONNECT_TIMEOUT", "5000");
        config.addDataSourceProperty("oracle.jdbc.ReadTimeout", "10000");
        return config;
    }

    private static String validateTruststore(String file, String password, String type) {
        if (file == null || file.isBlank() || password == null || password.isBlank()
            || !(type.equals("PKCS12") || type.equals("JKS")))
            throw new IllegalArgumentException("Supply a private PKCS12/JKS truststore path and password");
        char[] secret = password.toCharArray();
        try {
            Path path = Path.of(file);
            if (!path.isAbsolute() || !Files.isRegularFile(path) || !Files.isReadable(path))
                throw new IllegalArgumentException("Oracle truststore must be an absolute readable file");
            var store = KeyStore.getInstance(type);
            try (var input = Files.newInputStream(path)) { store.load(input, secret); }
            boolean trustedCertificate = false;
            var aliases = store.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                if (store.isKeyEntry(alias))
                    throw new IllegalArgumentException("Use a truststore containing certificates only, never private keys");
                trustedCertificate |= store.isCertificateEntry(alias);
            }
            if (!trustedCertificate) throw new IllegalArgumentException("Oracle truststore has no trusted certificates");
            return path.toRealPath().toString();
        } catch (IOException | GeneralSecurityException | java.nio.file.InvalidPathException error) {
            // Do not expose filesystem paths, passwords, or keystore contents in startup errors.
            throw new IllegalArgumentException("Cannot load Oracle truststore; verify its type, password and contents");
        } finally {
            Arrays.fill(secret, '\0');
        }
    }
    public static void requireSecureUrl(String url) {
        if (url == null || !url.startsWith("jdbc:oracle:thin:@tcps://"))
            throw new IllegalArgumentException("Oracle requires TCPS and server identity verification");
        final java.net.URI endpoint;
        try { endpoint = java.net.URI.create(url.substring("jdbc:oracle:thin:@".length())); }
        catch (IllegalArgumentException error) { throw new IllegalArgumentException("Invalid Oracle endpoint format"); }
        if (endpoint.getHost() == null || endpoint.getUserInfo() != null || endpoint.getQuery() != null || endpoint.getFragment() != null)
            throw new IllegalArgumentException("Configure Oracle with a TCPS origin/service, without inline credentials or query overrides");
        if (!"/FREEPDB1".equalsIgnoreCase(endpoint.getPath()) || endpoint.getPort() <= 0 || endpoint.getPort() > 65535)
            throw new IllegalArgumentException("Oracle endpoint must specify a valid port and the FREEPDB1 service");
    }
}
