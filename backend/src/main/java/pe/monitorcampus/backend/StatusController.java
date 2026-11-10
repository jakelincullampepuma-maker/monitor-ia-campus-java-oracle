package pe.monitorcampus.backend;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.monitorcampus.contracts.ApiStatus;
@RestController
public class StatusController {
    @GetMapping("/api/v1/status")
    public ApiStatus status() { return new ApiStatus("monitor-ia-campus-java-oracle","PREPARATION",false,false,false); }
}
