package pe.monitorcampus.web;

import org.junit.jupiter.api.Test;
import pe.monitorcampus.web.api.AcademicBackend;
import pe.monitorcampus.web.preview.*;
import pe.monitorcampus.web.views.LoginView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Input;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

class PreviewSafetyTest {
    @Test void previewIsExplicitAndDoesNotCreateIdentity() {
        assertFalse(new PreviewPolicy(false).enabled());
        assertTrue(new PreviewPolicy(true).enabled());
        assertTrue(PreviewRole.parse("profesor").isEmpty());
        assertTrue(PreviewRole.parse("../admin").isEmpty());
        assertTrue(PreviewRole.parse("ADMIN").isEmpty());
    }
    @Test void roleCannotNavigateToOtherRoleModules() {
        assertFalse(PreviewNavigation.allowed(PreviewRole.STUDENT,"usuarios"));
        assertFalse(PreviewNavigation.allowed(PreviewRole.STUDENT,"auditoria"));
        assertFalse(PreviewNavigation.allowed(PreviewRole.TEACHER,"usuarios"));
        assertTrue(PreviewNavigation.allowed(PreviewRole.TEACHER,"estudiantes"));
        assertTrue(PreviewNavigation.allowed(PreviewRole.STUDENT,"notas"));
    }
    @Test void teacherFixtureCannotOpenAnotherTeachersCourseByUrl() {
        assertEquals(1,DemoCatalog.courses(PreviewRole.TEACHER).size());
        assertTrue(DemoCatalog.course(PreviewRole.TEACHER,"java").isPresent());
        assertTrue(DemoCatalog.course(PreviewRole.TEACHER,"oracle").isEmpty());
        assertTrue(DemoCatalog.search(PreviewRole.TEACHER,"Oracle",true).isEmpty());
        assertTrue(DemoCatalog.course(PreviewRole.STUDENT,"unknown").isEmpty());
    }
    @Test void filtersSupportCaseAndEmptyResultsWithoutFixtureFallback() {
        assertEquals(1,DemoCatalog.search(PreviewRole.STUDENT,"dEv-204",true).size());
        assertTrue(DemoCatalog.search(PreviewRole.STUDENT,"no existe",true).isEmpty());
        assertTrue(DemoCatalog.search(PreviewRole.STUDENT,"",false).isEmpty());
        assertThrows(UnsupportedOperationException.class,()->DemoCatalog.courses(PreviewRole.STUDENT).clear());
    }
    @Test void personalKanbanIsIsolatedBetweenBrowserUisAndDoesNotModifyOfficialTask() {
        var first=new PreviewState();var other=new PreviewState();
        var task=first.tasks(PreviewRole.STUDENT).getFirst();
        first.movePersonal(PreviewRole.STUDENT,task.id(),"Completado");
        assertEquals("Completado",first.personalState(task));
        assertEquals("Por hacer",other.personalState(task));
        assertEquals(task,first.tasks(PreviewRole.STUDENT).getFirst());
    }
    @Test void kanbanRejectsUnknownTasksStatesAndNonStudentWrites() {
        var state=new PreviewState();
        assertThrows(IllegalArgumentException.class,()->state.movePersonal(PreviewRole.STUDENT,"unknown","Completado"));
        assertThrows(IllegalArgumentException.class,()->state.movePersonal(PreviewRole.STUDENT,"a1","Publicado"));
        assertThrows(IllegalArgumentException.class,()->state.movePersonal(PreviewRole.TEACHER,"a1","Completado"));
    }
    @Test void teacherActivitiesStayWithinAssignedCourse() {
        assertTrue(new PreviewState().tasks(PreviewRole.TEACHER).stream().allMatch(t->t.courseId().equals("java")));
    }
    @Test void academicDemoRecordsKeepUnpublishedAndAbsentStatesDistinct() {
        assertNull(DemoRecords.average("ia"));
        assertEquals(new java.math.BigDecimal("15.8"),DemoRecords.average("oracle"));
        assertTrue(DemoRecords.attendance(PreviewRole.TEACHER,null).stream().allMatch(a->a.courseId().equals("java")));
        assertTrue(DemoRecords.attendance(PreviewRole.STUDENT,"ia").isEmpty());
        assertEquals("Ausente",DemoRecords.attendance(PreviewRole.STUDENT,"web").getFirst().state());
    }
    @Test void calendarCannotExposeAnotherCourseThroughMonthOrDetailNavigation() {
        var june=java.time.YearMonth.of(2025,6);
        assertEquals(1,DemoCalendar.events(PreviewRole.TEACHER,null,june).size());
        assertTrue(DemoCalendar.events(PreviewRole.TEACHER,"oracle",june).isEmpty());
        assertTrue(DemoCalendar.events(PreviewRole.STUDENT,"ia",june).isEmpty());
        assertTrue(DemoCalendar.events(PreviewRole.STUDENT,null,june.plusMonths(1)).isEmpty());
    }
    @Test void notificationReadStateIsBoundedAndDoesNotLeakAcrossUis() {
        var state=new PreviewState();state.markRead(0);state.markRead(999);
        assertTrue(state.isRead(0));assertFalse(state.isRead(999));assertFalse(new PreviewState().isRead(0));
    }
    @Test void visualLoginNeverCollectsOrPrefillsCredentials() {
        var login=new LoginView(new PreviewPolicy(true));
        var fields=descendants(login).filter(Input.class::isInstance).map(Input.class::cast).toList();
        assertEquals(2,fields.size());
        assertTrue(fields.stream().allMatch(f->!f.isEnabled()&&f.getValue().isEmpty()));
        String text=login.getElement().getTextRecursively();
        assertTrue(text.contains("SIN AUTENTICACIÓN"));
    }
    @Test void defaultLoginHasNoPreviewButtons() {
        String text=new LoginView(new PreviewPolicy(false)).getElement().getTextRecursively();
        assertFalse(text.contains("Explorar ·"));assertTrue(text.contains("Vista previa desactivada"));
    }
    @Test void realApiIsUnavailableInsteadOfReturningDemoData() {
        assertThrows(AcademicBackend.Unavailable.class,()->AcademicBackend.unavailable().myCourses(new AcademicBackend.PageRequest(20,null,null)));
    }
    @Test void realCourseProjectionDoesNotContainUnapprovedDemoAttributes() {
        var names=Stream.of(AcademicBackend.Course.class.getRecordComponents()).map(java.lang.reflect.RecordComponent::getName).toList();
        assertEquals(java.util.List.of("id","codigo","nombre","activo"),names);
    }
    @Test void pageRequestRejectsInvalidLimitsAndCursors() {
        assertThrows(IllegalArgumentException.class,()->new AcademicBackend.PageRequest(0,null,null));
        assertThrows(IllegalArgumentException.class,()->new AcademicBackend.PageRequest(101,null,null));
        assertThrows(IllegalArgumentException.class,()->new AcademicBackend.PageRequest(20,-1L,null));
        assertDoesNotThrow(()->new AcademicBackend.PageRequest(100,0L,true));
    }
    @Test void attendanceFifteenMinuteRuleAndSessionCloseWorkCorrectly() {
        var start = java.time.LocalTime.of(7, 0);
        assertEquals("PRESENTE", PreviewState.computeAttendanceStatus(start, java.time.LocalTime.of(7, 0), false));
        assertEquals("PRESENTE", PreviewState.computeAttendanceStatus(start, java.time.LocalTime.of(7, 8), false));
        assertEquals("PRESENTE", PreviewState.computeAttendanceStatus(start, java.time.LocalTime.of(7, 15), false));
        assertEquals("TARDANZA", PreviewState.computeAttendanceStatus(start, java.time.LocalTime.of(7, 16), false));
        assertEquals("Sesión abierta", PreviewState.computeAttendanceStatus(start, null, false));
        assertEquals("AUSENTE", PreviewState.computeAttendanceStatus(start, null, true));

        var state = new PreviewState();
        var session = state.saveSession(PreviewRole.TEACHER, null, "java", "Desarrollo de Software",
                java.time.LocalDate.of(2026, 11, 25), start, 90, "LAB-04");
        assertEquals("Sesión abierta", state.studentSessionStatus(session));
        var late = state.registerStudentAttendance(PreviewRole.STUDENT, session.id(), java.time.LocalTime.of(7, 16));
        assertEquals("TARDANZA", late.status());
        assertThrows(IllegalArgumentException.class, () ->
                state.saveSession(PreviewRole.STUDENT, null, "java", "No autorizado",
                        java.time.LocalDate.of(2026, 11, 25), start, 90, "LAB-04"));
    }
    @Test void demoGradebookValidatesRangeAndKeepsPendingDistinctFromZero() {
        var state = new PreviewState();
        var pending = state.updateDemoGrade(PreviewRole.TEACHER, 3, null, false);
        assertNull(pending.score());
        var zero = state.updateDemoGrade(PreviewRole.TEACHER, 3, java.math.BigDecimal.ZERO, true);
        assertEquals(java.math.BigDecimal.ZERO, zero.score());
        assertThrows(IllegalArgumentException.class, () ->
                state.updateDemoGrade(PreviewRole.TEACHER, 3, new java.math.BigDecimal("20.5"), true));
        assertThrows(IllegalArgumentException.class, () ->
                state.updateDemoGrade(PreviewRole.TEACHER, 3, new java.math.BigDecimal("-0.1"), true));
        assertThrows(IllegalArgumentException.class, () ->
                state.updateDemoGrade(PreviewRole.STUDENT, 3, java.math.BigDecimal.TEN, true));
    }
    @Test void demoRoleIsolationAppliesToEmoScanEnrollmentsAndAdminCourses() {
        var state = new PreviewState();
        assertThrows(IllegalArgumentException.class, () -> state.setEmoScanConsent(PreviewRole.TEACHER, true));
        assertThrows(IllegalArgumentException.class, () -> state.setEmoScanConsent(PreviewRole.ADMIN, true));
        state.setEmoScanConsent(PreviewRole.STUDENT, true);
        assertTrue(state.profilePrefs().consentEmoScan());

        assertTrue(state.enrollments(PreviewRole.STUDENT).isEmpty());
        assertTrue(state.enrollments(PreviewRole.TEACHER).isEmpty());
        assertThrows(IllegalArgumentException.class, () ->
                state.createEnrollment(PreviewRole.TEACHER, "Est", "e@demo.invalid", "java", "2026-II"));
        assertThrows(IllegalArgumentException.class, () ->
                state.saveAdminCourse(PreviewRole.STUDENT, null, "SW-101", "Curso", "Doc", "Lun", "Desc"));
    }
    private static Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component),component.getChildren().flatMap(PreviewSafetyTest::descendants));
    }
}
