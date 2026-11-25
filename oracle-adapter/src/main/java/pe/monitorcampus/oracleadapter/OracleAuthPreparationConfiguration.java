package pe.monitorcampus.oracleadapter;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Opt-in infrastructure preparation, not authentication activation or a claim that the views exist. */
@Configuration(proxyBeanMethods = false)
@Profile("oracle-auth-preparation")
public class OracleAuthPreparationConfiguration {
    @Bean(name = "campusAuthDataSource",destroyMethod = "close")
    public HikariDataSource campusAuthDataSource(@Value("${ORACLE_AUTH_JDBC_URL}") String url,
        @Value("${ORACLE_AUTH_DB_USER}") String user,@Value("${ORACLE_AUTH_DB_PASSWORD}") String password,
        @Value("${ORACLE_AUTH_TRUSTSTORE_PATH}") String truststore,
        @Value("${ORACLE_AUTH_TRUSTSTORE_PASSWORD}") String truststorePassword,
        @Value("${ORACLE_AUTH_TRUSTSTORE_TYPE:PKCS12}") String truststoreType) {
        HikariConfig config = poolConfig(url,user,password,truststore,truststorePassword,truststoreType);
        // The no-argument constructor plus configuration copy does not start the pool or contact Oracle.
        var pool = new HikariDataSource();
        config.copyStateTo(pool);
        return pool;
    }

    @Bean
    public JdbcAcademicAuthQueries campusAuthQueries(@Qualifier("campusAuthDataSource") DataSource source) {
        return new JdbcAcademicAuthQueries(source);
    }

    static HikariConfig poolConfig(String url,String user,String password,String truststore,String truststorePassword,String type) {
        if (!"CAMPUS_AUTH".equals(user)) throw new IllegalArgumentException("Use the separately approved authentication account");
        try {
            var config = OracleConfiguration.poolConfig(url,user,password,truststore,truststorePassword,type);
            config.setPoolName("campus-oracle-auth-readonly");
            config.setConnectionInitSql(null);
            return config;
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("Invalid private Oracle authentication configuration");
        }
    }
}
