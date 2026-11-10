package pe.monitorcampus.contracts;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class ContractSafetyTest {
    @Test void diagnosticTextNeverContainsCredentials() {
        var request = new LoginRequest("usuario-sintetico", "runtime-test-value", false);
        assertFalse(request.toString().contains(request.getPassword()));
        assertFalse(request.toString().contains(request.getIdentificador()));
    }
    @Test void roleNamesKeepWireCompatibility() {
        assertArrayEquals(new String[]{"admin","profesor","estudiante"},
            java.util.Arrays.stream(CampusRole.values()).map(Enum::name).toArray(String[]::new));
    }
}
