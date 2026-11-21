package pe.monitorcampus.contracts;

import static org.junit.jupiter.api.Assertions.*;
import java.beans.Introspector;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MyCoursesContractTest {
    @Test void courseSummaryHasOnlyTheFourAuthorizedWireProperties() throws Exception {
        var properties = Arrays.stream(Introspector.getBeanInfo(CourseSummaryV1.class, Object.class).getPropertyDescriptors())
            .map(property -> property.getName()).collect(Collectors.toSet());
        assertEquals(Set.of("id", "codigo", "nombre", "activo"), properties);
        var course = new CourseSummaryV1(1, "OFFLINE", "Offline", false);
        assertFalse(course.isActivo());
        assertThrows(IllegalArgumentException.class, () -> new CourseSummaryV1(0, "OFFLINE", "Offline", true));
        assertThrows(NullPointerException.class, () -> new CourseSummaryV1(1, null, "Offline", true));
    }

    @Test void pageCopiesItemsAndDoesNotInventTotalsOrNextCursor() {
        var source = new ArrayList<>(List.of(new CourseSummaryV1(1, "OFFLINE", "Offline", true)));
        var page = new MyCoursesPageV1(source, 20, null);
        source.clear();
        assertEquals(1, page.getItems().size());
        assertFalse(page.isHasNext());
        assertNull(page.getNextAfterId());
        assertThrows(UnsupportedOperationException.class, () -> page.getItems().clear());
        assertTrue(new MyCoursesPageV1(page.getItems(), 1, 1L).isHasNext());
        assertThrows(IllegalArgumentException.class, () -> new MyCoursesPageV1(page.getItems(), 0, null));
        assertThrows(IllegalArgumentException.class, () -> new MyCoursesPageV1(List.of(), 20, 1L));
        assertThrows(IllegalArgumentException.class, () -> new MyCoursesPageV1(page.getItems(), 20, 2L));
        assertThrows(IllegalArgumentException.class, () -> new MyCoursesPageV1(page.getItems(), 20, 1L));
    }
}
