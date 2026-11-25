package pe.monitorcampus.backend;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import pe.monitorcampus.oracleadapter.OracleConfiguration;
import pe.monitorcampus.oracleadapter.OracleAuthPreparationConfiguration;
@SpringBootApplication
@Import({OracleConfiguration.class,OracleAuthPreparationConfiguration.class})
public class BackendApplication {
    public static void main(String[] args) { SpringApplication.run(BackendApplication.class,args); }
}
