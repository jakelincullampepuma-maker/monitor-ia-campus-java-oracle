package pe.monitorcampus.backend;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import pe.monitorcampus.oracleadapter.OracleConfiguration;
@SpringBootApplication
@Import(OracleConfiguration.class)
public class BackendApplication {
    public static void main(String[] args) { SpringApplication.run(BackendApplication.class,args); }
}
