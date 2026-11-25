package pe.monitorcampus.application;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.contracts.CampusRole;
import pe.monitorcampus.domain.*;

class AcademicWritePreparationTest {
    CampusRole role=CampusRole.profesor;
    boolean active=true,assigned=true,enrolled=true,related=true;
    int targetReads;
    final AcademicWritePreparation preparation=new AcademicWritePreparation(new AcademicReadAuthorizer(
        () -> OptionalLong.of(73),id -> Optional.of(new CourseAccess.Actor(73,role,active)),
        (actor,course,student) -> Optional.of(new AcademicRecordAccessQueries.Context(actor,course,student,enrolled,assigned))),
        new AcademicWriteTargetQueries() {
            @Override public boolean evaluationBelongsToCourse(long evaluation,long course) { targetReads++; return related && evaluation==21 && course==10; }
            @Override public boolean sessionBelongsToCourse(long session,long course) { targetReads++; return related && session==31 && course==10; }
        });
    final AcademicWritePreparation.GradeChange grade=new AcademicWritePreparation.GradeChange(10,71,21,new BigDecimal("15.50"));

    @Test void teacherPlanDerivesActorFromTrustedIdentityAndPreservesExactGradeAndBothLateStates() {
        var plan=preparation.prepareGrade(grade);
        assertEquals(73,plan.actorUserId()); assertSame(grade,plan.change()); assertEquals(new BigDecimal("15.50"),plan.change().nota());
        for (var state:AttendanceStatus.values()) {
            var change=new AcademicWritePreparation.AttendanceChange(10,71,31,state);
            assertEquals(state,preparation.prepareAttendance(change).change().estado());
        }
        assertFalse(plan.toString().contains("15.50"));
    }
    @Test void studentsAdminsInactiveTeachersAndMissingEnrollmentOrAssignmentCannotPrepareAChange() {
        for (CampusRole denied:new CampusRole[]{CampusRole.estudiante,CampusRole.admin,null}) {
            role=denied; assertThrows(AcademicAccess.Denied.class,() -> preparation.prepareGrade(grade));
        }
        role=CampusRole.profesor; active=false; assertThrows(AcademicAccess.Denied.class,() -> preparation.prepareGrade(grade));
        active=true; assigned=false; assertThrows(AcademicAccess.Denied.class,() -> preparation.prepareGrade(grade));
        assigned=true; enrolled=false; assertThrows(AcademicAccess.Denied.class,() -> preparation.prepareGrade(grade));
        assertEquals(0,targetReads);
    }
    @Test void evaluationAndSessionFromAnotherCourseCannotBecomeAuthorizedTargets() {
        related=false;
        assertThrows(AcademicAccess.Denied.class,() -> preparation.prepareGrade(grade));
        assertThrows(AcademicAccess.Denied.class,() -> preparation.prepareAttendance(new AcademicWritePreparation.AttendanceChange(10,71,31,AttendanceStatus.PRESENTE)));
    }
    @Test void invalidValuesAreRejectedWithoutRoundingAndNullIsOnlyAProposedNullableValue() {
        for (String invalid:new String[]{"-0.01","20.01","1.001"})
            assertThrows(IllegalArgumentException.class,() -> new AcademicWritePreparation.GradeChange(10,71,21,new BigDecimal(invalid)));
        assertThrows(IllegalArgumentException.class,() -> new AcademicWritePreparation.GradeChange(0,71,21,BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,() -> new AcademicWritePreparation.AttendanceChange(10,0,31,AttendanceStatus.PRESENTE));
        assertNull(new AcademicWritePreparation.GradeChange(10,71,21,null).nota());
    }
}
