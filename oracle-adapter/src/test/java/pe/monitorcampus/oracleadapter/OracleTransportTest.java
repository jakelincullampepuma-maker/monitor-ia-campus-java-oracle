package pe.monitorcampus.oracleadapter;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class OracleTransportTest {
    @Test void plaintextIsRejectedBeforeConnecting() { assertThrows(IllegalArgumentException.class,()->OracleConfiguration.requireSecureUrl("jdbc:oracle:thin:@localhost:1521/X")); }
    @Test void identityVerificationCannotBeDisabled() { assertThrows(IllegalArgumentException.class,()->OracleConfiguration.requireSecureUrl("jdbc:oracle:thin:@tcps://db.example.invalid:2484/X?ssl_server_dn_match=false")); }
    @Test void tcpsShapeCanBeConfiguredWithoutContactingServer() { assertDoesNotThrow(()->OracleConfiguration.requireSecureUrl("jdbc:oracle:thin:@tcps://db.example.invalid:2484/X")); }
}
