package pe.monitorcampus.backend.security;

import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.backend.security.AuthTestSupport.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.auth.*;
import pe.monitorcampus.application.identity.AcademicIdentityUnavailable;

class SharedLoginAttemptStoreTest {
    final MutableClock clock = new MutableClock();
    static SecretKeySpec ephemeralKey() {
        byte[] bytes = new byte[32]; new java.security.SecureRandom().nextBytes(bytes);
        try { return new SecretKeySpec(bytes,"HmacSHA256"); } finally { Arrays.fill(bytes,(byte)0); }
    }
    WindowedLoginAttemptGate gate(SharedLoginBudgetBackend backend) {
        return new WindowedLoginAttemptGate(new SharedLoginAttemptStore(backend,ephemeralKey(),"offline",clock),clock,
            new WindowedLoginAttemptGate.Limits(1,1,1,Duration.ofSeconds(60)));
    }
    @Test void backendReceivesOnlyOpaqueStableBudgetKeysAndExactExpiry() {
        List<List<SharedLoginBudgetBackend.Counter>> captured = new ArrayList<>();
        var key = ephemeralKey();
        var store = new SharedLoginAttemptStore((counters,expiry) -> {
            captured.add(counters); assertEquals(NOW.plusSeconds(60),expiry);
            return new SharedLoginBudgetBackend.Reservation(true,expiry);
        },key,"offline",clock);
        var gate = new WindowedLoginAttemptGate(store,clock,new WindowedLoginAttemptGate.Limits(3,2,1,Duration.ofSeconds(60)));
        assertTrue(gate.reserve("offline-academic","offline-source-opaque").allowed());
        assertTrue(gate.reserve("offline-academic","offline-source-opaque").allowed());
        assertTrue(captured.get(0).equals(captured.get(1)),"Same input and key must address the same shared counters");
        assertEquals(3,captured.getFirst().stream().map(SharedLoginBudgetBackend.Counter::key).distinct().count());
        for (var counter : captured.getFirst()) {
            assertFalse(counter.key().contains("academic")); assertFalse(counter.key().contains("source"));
            assertEquals("LoginCounter[redacted]",counter.toString());
        }
    }
    @Test void backendMissingUnavailableMalformedOrCompletingAfterExpiryFailsClosed() {
        assertThrows(AcademicAuthConfigurationException.class,() -> new SharedLoginAttemptStore(null,ephemeralKey(),"offline",clock));
        assertThrows(AcademicIdentityUnavailable.class,() -> gate((counters,end) -> {
            throw new IllegalStateException("PRIVATE_SENTINEL");
        }).reserve("offline-academic","offline-source-opaque"));
        assertThrows(AcademicIdentityUnavailable.class,() -> gate((counters,end) ->
            new SharedLoginBudgetBackend.Reservation(true,end.plusSeconds(1))).reserve("offline-academic","offline-source-opaque"));
        assertThrows(AcademicIdentityUnavailable.class,() -> gate((counters,end) -> {
            clock.now=end; return new SharedLoginBudgetBackend.Reservation(true,end);
        }).reserve("offline-academic","offline-source-opaque"));
        clock.now=NOW;
        var slowPort = new WindowedLoginAttemptGate((buckets,end) -> { clock.now=end; return true; },clock,
            new WindowedLoginAttemptGate.Limits(1,1,1,Duration.ofSeconds(60)));
        assertThrows(AcademicIdentityUnavailable.class,() -> slowPort.reserve("offline-academic","offline-source-opaque"));
    }
    @Test void sharedAtomicContractAllowsOnlyOneConcurrentReservationAcrossTwoAdapterInstances() throws Exception {
        Map<String,Integer> counters = new HashMap<>();
        SharedLoginBudgetBackend memoryBackend = (requested,end) -> {
            synchronized(counters) {
                if (requested.stream().anyMatch(counter -> counters.getOrDefault(counter.key(),0)>=counter.maximum()))
                    return new SharedLoginBudgetBackend.Reservation(false,end);
                requested.forEach(counter -> counters.merge(counter.key(),1,Integer::sum));
                return new SharedLoginBudgetBackend.Reservation(true,end);
            }
        }; // Exclusively a test double. A shared service with real atomicity/expiry remains mandatory.
        var key = ephemeralKey();
        var limits = new WindowedLoginAttemptGate.Limits(1,1,1,Duration.ofSeconds(60));
        var first = new WindowedLoginAttemptGate(new SharedLoginAttemptStore(memoryBackend,key,"offline",clock),clock,limits);
        var second = new WindowedLoginAttemptGate(new SharedLoginAttemptStore(memoryBackend,key,"offline",clock),clock,limits);
        try (var threads = Executors.newFixedThreadPool(8)) {
            List<Callable<Boolean>> requests = new ArrayList<>();
            for (int i=0;i<16;i++) { var gate=i%2==0?first:second; requests.add(() -> gate.reserve("offline-academic","offline-source-opaque").allowed()); }
            int allowed=0;
            for (var result : threads.invokeAll(requests)) if (result.get()) allowed++;
            assertEquals(1,allowed);
            assertTrue(counters.values().stream().allMatch(count -> count==1),"A denied reservation cannot partially consume budgets");
        }
    }
}
