package pe.monitorcampus.android;
import static org.junit.Assert.*;
import org.junit.Test;
public class EndpointPolicyTest {
    @Test public void localEmulatorEndpointHasOneApiPrefix() { assertEquals("http://10.0.2.2:8080/api/v1/status",StatusClient.statusUri("http://10.0.2.2:8080/").toString()); }
    @Test public void remotePlaintextIsRejected() { assertThrows(IllegalArgumentException.class,()->StatusClient.statusUri("http://example.invalid/")); }
    @Test public void credentialUrlsAreRejected() { assertThrows(IllegalArgumentException.class,()->StatusClient.statusUri("https://user:placeholder@example.invalid/")); }
    @Test public void arbitraryApiBaseIsRejected() { assertThrows(IllegalArgumentException.class,()->StatusClient.statusUri("https://example.invalid/api/")); }
}
