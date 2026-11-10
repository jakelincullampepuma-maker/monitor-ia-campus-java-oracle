package pe.monitorcampus.oracleadapter;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
@Configuration(proxyBeanMethods=false)
@Profile("oracle")
public class OracleConfiguration {
    @Bean(destroyMethod="close")
    public DataSource oracleDataSource(@Value("${ORACLE_JDBC_URL}") String url,
        @Value("${ORACLE_DB_USER}") String user, @Value("${ORACLE_DB_PASSWORD}") String password) {
        requireSecureUrl(url);
        if (user.isBlank() || password.isBlank()) throw new IllegalArgumentException("Oracle credentials must be supplied privately");
        var config = new HikariConfig();
        config.setJdbcUrl(url); config.setUsername(user); config.setPassword(password);
        config.setMaximumPoolSize(3); config.setMinimumIdle(0); config.setConnectionTimeout(10000);
        config.setInitializationFailTimeout(1000);
        config.addDataSourceProperty("oracle.net.ssl_server_dn_match", "true");
        return new HikariDataSource(config);
    }
    public static void requireSecureUrl(String url) {
        if (url == null || !url.startsWith("jdbc:oracle:thin:@tcps://"))
            throw new IllegalArgumentException("Oracle requires TCPS and server identity verification");
        final java.net.URI endpoint;
        try { endpoint = java.net.URI.create(url.substring("jdbc:oracle:thin:@".length())); }
        catch (IllegalArgumentException error) { throw new IllegalArgumentException("Invalid Oracle endpoint format"); }
        if (endpoint.getHost() == null || endpoint.getUserInfo() != null || endpoint.getQuery() != null || endpoint.getFragment() != null)
            throw new IllegalArgumentException("Configure Oracle with a TCPS origin/service, without inline credentials or query overrides");
    }
}
