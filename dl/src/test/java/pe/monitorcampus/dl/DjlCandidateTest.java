package pe.monitorcampus.dl;

import ai.djl.Model;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.application.ModelAvailability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DjlCandidateTest {
    @Test
    void constructionAndAvailabilityDoNotInteractWithTheModel() {
        var nameReads = new AtomicInteger();
        Model simulated = (Model) Proxy.newProxyInstance(Model.class.getClassLoader(), new Class<?>[] {Model.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("getName")) {
                        nameReads.incrementAndGet();
                        return "synthetic-candidate";
                    }
                    throw new AssertionError("Unexpected model call: " + method.getName());
                });

        var candidate = new DjlCandidate(simulated);
        assertEquals(new ModelAvailability("dl", ModelAvailability.State.EXPERIMENTAL, false), candidate.availability());
        assertEquals(0, nameReads.get());
        assertEquals("synthetic-candidate", candidate.description());
        assertEquals(1, nameReads.get());
    }

    @Test
    void constructorRejectsNullModel() {
        assertThrows(NullPointerException.class, () -> new DjlCandidate(null));
    }
}
