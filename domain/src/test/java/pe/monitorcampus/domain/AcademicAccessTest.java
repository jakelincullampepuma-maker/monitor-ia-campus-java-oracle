package pe.monitorcampus.domain;
import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.contracts.CampusRole.*;
import org.junit.jupiter.api.Test;
class AcademicAccessTest {
    @Test void studentCannotReadOtherIdentityEvenWithinSameCourse() { assertFalse(AcademicAccess.mayReadGrade(estudiante,10,11,true)); }
    @Test void studentNeedsOwnIdentityAndEnrollment() { assertTrue(AcademicAccess.mayReadGrade(estudiante,10,10,true)); assertFalse(AcademicAccess.mayReadGrade(estudiante,10,10,false)); }
    @Test void unrelatedTeacherIsDenied() { assertFalse(AcademicAccess.mayReadGrade(profesor,10,11,false)); assertFalse(AcademicAccess.mayWriteGrade(profesor,false)); }
    @Test void studentCannotWriteGrades() { assertFalse(AcademicAccess.mayWriteGrade(estudiante,true)); }
    @Test void authorizedStaffCanWrite() { assertTrue(AcademicAccess.mayWriteGrade(admin,false)); assertTrue(AcademicAccess.mayWriteGrade(profesor,true)); }
    @Test void missingIdentityFailsClosed() { assertFalse(AcademicAccess.mayReadGrade(null,0,0,true)); }
    @Test void attendanceRequiresOwnershipForStudentsAndAssignmentForProfessors() {
        assertTrue(AcademicAccess.mayReadAttendance(estudiante,10,10,true));
        assertFalse(AcademicAccess.mayReadAttendance(estudiante,10,11,true));
        assertFalse(AcademicAccess.mayReadAttendance(estudiante,10,10,false));
        assertTrue(AcademicAccess.mayReadAttendance(profesor,10,11,true));
        assertFalse(AcademicAccess.mayReadAttendance(profesor,10,11,false));
    }
    @Test void attendanceKeepsTheExistingAdministrativeRuleAndRejectsMissingIdentity() {
        assertTrue(AcademicAccess.mayReadAttendance(admin,10,11,false));
        assertFalse(AcademicAccess.mayReadAttendance(null,10,11,true));
        assertFalse(AcademicAccess.mayReadAttendance(admin,0,11,true));
    }
}
