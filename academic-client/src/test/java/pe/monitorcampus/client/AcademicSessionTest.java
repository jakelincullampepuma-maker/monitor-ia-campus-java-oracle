package pe.monitorcampus.client;

import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AcademicSessionTest {
    @Test void expiryAndInvalidResponsesClearSessionWithoutRefreshOrRoleAuthority(){
        var clock=new Clock(){Instant now=Instant.parse("2026-11-26T12:00:00Z");public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId zone){return this;}public Instant instant(){return now;}};
        var session=new AcademicSession(clock);
        session.install("synthetic-fixture-only","bearer",300,"estudiante");assertTrue(session.active());
        clock.now=clock.now.plusSeconds(300);assertFalse(session.active());assertThrows(AcademicFailure.class,session::bearer);
        assertThrows(AcademicFailure.class,()->session.install("synthetic-fixture-only","bearer",301,"estudiante"));
        assertThrows(AcademicFailure.class,()->session.install("synthetic-fixture-only","bearer",300,"admin"));
        assertFalse(session.active());assertFalse(session.toString().contains("synthetic-fixture-only"));
    }
    @Test void httpsIsMandatoryOutsideExplicitLocalTestMode(){
        assertThrows(IllegalArgumentException.class,()->new UrlConnectionAcademicTransport("http://example.invalid/"));
        assertThrows(IllegalArgumentException.class,()->new UrlConnectionAcademicTransport("http://127.0.0.1/"));
        assertThrows(IllegalArgumentException.class,()->new UrlConnectionAcademicTransport("https://user:secret@example.invalid/"));
        assertThrows(IllegalArgumentException.class,()->new UrlConnectionAcademicTransport("https://example.invalid/api/"));
        assertDoesNotThrow(()->new UrlConnectionAcademicTransport("http://127.0.0.1/",UrlConnectionAcademicTransport.Mode.LOCAL_TEST_ONLY));
    }
    @Test void logoutDuringHttpCannotRestoreLoginOrReleaseAnOldUsersRecords(){
        var session=new AcademicSession();
        var login=new AcademicApiClient((method,path,bearer,body)->{
            session.clear();return new AcademicTransport.Response(200,"{\"access_token\":\"fixture\",\"token_type\":\"bearer\",\"expires_in\":300,\"rol\":\"estudiante\"}",null);
        },session);
        assertEquals(401,assertThrows(AcademicFailure.class,()->login.login("synthetic.student","synthetic")).status());
        assertFalse(session.active());
        session.install("fixture","bearer",300,"estudiante");
        var reads=new AcademicApiClient((method,path,bearer,body)->{
            session.clear();return new AcademicTransport.Response(200,"{\"items\":[],\"limit\":20,\"hasNext\":false,\"nextAfterId\":null}",null);
        },session);
        assertEquals(401,assertThrows(AcademicFailure.class,()->reads.courses(0,20,null)).status());
    }
    @Test void stale401CannotInvalidateANewerLogin(){
        var session=new AcademicSession();session.install("first-fixture","bearer",300,"estudiante");
        var reads=new AcademicApiClient((method,path,bearer,body)->{
            session.install("second-fixture","bearer",300,"estudiante");return new AcademicTransport.Response(401,"",null);
        },session);
        assertEquals(401,assertThrows(AcademicFailure.class,()->reads.courses(0,20,null)).status());
        assertTrue(session.active());assertTrue("second-fixture".equals(session.bearer()));
    }
}
