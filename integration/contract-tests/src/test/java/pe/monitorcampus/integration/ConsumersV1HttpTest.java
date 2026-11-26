package pe.monitorcampus.integration;

import org.junit.jupiter.api.*;
import pe.monitorcampus.web.api.*;
import pe.monitorcampus.android.data.*;
import pe.monitorcampus.client.*;
import pe.monitorcampus.contracts.LoginRequest;
import static org.junit.jupiter.api.Assertions.*;

/** Actual v1 clients exchange HTTP with the explicitly synthetic test-source server. No Oracle/JWT authority. */
class ConsumersV1HttpTest {
    DemoAcademicServer server;
    @BeforeEach void start()throws Exception{server=new DemoAcademicServer();}
    @AfterEach void stop(){server.close();}
    RemoteCampusDataSource android(){return new RemoteCampusDataSource(server.origin(),server.client());}

    @Test void webAndAndroidBothLoginWithoutTransformingInputsAndConsumeCoursePages(){
        var web=server.webClient();var android=android();String input="  sintético😀  ";
        web.login(new LoginRequest("synthetic.student",input,false));assertTrue(input.equals(server.lastPassword));
        var first=web.myCourses(new AcademicBackend.PageRequest(1,0L,null));
        assertEquals(11,first.items().get(0).id());assertTrue(first.hasNext());
        var last=web.myCourses(new AcademicBackend.PageRequest(1,first.nextAfterId(),null));
        assertEquals(12,last.items().get(0).id());assertFalse(last.hasNext());assertNull(last.nextAfterId());
        var user=android.autenticar("synthetic.student",input);assertTrue(input.equals(server.lastPassword));
        assertFalse(user.isModoDemo());assertTrue(user.isBackendPruebas());assertTrue(android.backendPruebas());
        assertNull(user.getToken());assertNull(user.getId());assertNull(user.getNombreCompleto());
        var page=android.cursos(0,1,null);assertEquals(11,page.items().get(0).id());assertTrue(page.hasNext());
        assertEquals(12,android.cursos(page.nextAfterId(),1,null).items().get(0).id());
        assertEquals(0,android.cursos(12,20,null).items().size());
        assertEquals(1,android.cursos(0,20,true).items().size());
        assertTrue(server.paths.stream().allMatch(path->path.startsWith("/api/v1/")));
    }
    @Test void ownRecordsPreserveNullAndBothLateStatesWithoutAggregates(){
        var web=server.webClient();web.login(new LoginRequest("synthetic.student","synthetic",false));
        var android=android();android.autenticar("synthetic.student","synthetic");
        var grades=web.ownGrades(11,new AcademicBackend.PageRequest(1,0L,null));assertNull(grades.items().get(0).nota());
        assertEquals(3,web.ownGrades(11,new AcademicBackend.PageRequest(1,grades.nextAfterId(),null)).items().get(0).id());
        assertNull(android.notas(11,0,20).items().get(0).nota());
        assertEquals("TARDE",android.asistencias(11,0,20).items().get(0).estado().name());
        assertEquals("TARDANZA",web.ownAttendance(11,new AcademicBackend.PageRequest(20,0L,null)).items().get(1).estado().name());
    }
    @Test void teacherCallsUseDestinationNotActorAndBothClientsPropagateDeniedCrossAccess(){
        var web=server.webClient();web.login(new LoginRequest("synthetic.teacher","synthetic",false));
        var android=android();android.autenticar("synthetic.teacher","synthetic");
        assertEquals(2,web.assignedStudentGrades(11,71,new AcademicBackend.PageRequest(20,0L,null)).items().size());
        assertEquals(2,android.asistenciasDocente(11,71,0,20).items().size());
        assertEquals(403,assertThrows(AcademicFailure.class,()->android.notasDocente(11,72,0,20)).status());
        assertEquals(403,assertThrows(AcademicFailure.class,()->web.ownGrades(11,new AcademicBackend.PageRequest(20,0L,null))).status());
        assertEquals(403,assertThrows(AcademicFailure.class,()->web.assignedStudentAttendance(12,71,new AcademicBackend.PageRequest(20,0L,null))).status());
        int before=server.paths.size();
        assertEquals(400,assertThrows(AcademicFailure.class,()->web.ownGrades(11,new AcademicBackend.PageRequest(20,0L,true))).status());
        assertEquals(before,server.paths.size());
    }
    @Test void failedRealCallsNeverTurnIntoDemoAnd429RetainsRetryAfter(){
        var repository=new CampusRepository();repository.setRemoteDataSource(android());
        try {
            repository.login("synthetic.student","synthetic");
            server.nextStatus=503;server.nextBody="{\"detail\":\"PRIVATE_SENTINEL SQL secret\"}";
            var failure=assertThrows(AcademicFailure.class,()->repository.cursos(0,20,null));
            assertEquals(503,failure.status());assertFalse(failure.getMessage().contains("PRIVATE_SENTINEL"));
            assertFalse(repository.isModoDemoActivo());assertFalse(repository.isUltimoLlamadoFueFallback());
            server.nextStatus=429;var rate=assertThrows(AcademicFailure.class,()->repository.cursos(0,20,null));
            assertEquals(3,rate.retryAfterSeconds());
            server.nextStatus=401;assertEquals(401,assertThrows(AcademicFailure.class,()->repository.cursos(0,20,null)).status());
            assertFalse(repository.sesionRealActiva());
        }catch(Exception unexpected){throw new AssertionError(unexpected);}finally{repository.shutdown();}
    }
    @Test void invalidPasswordIsRejectedBeforeAnyHttpAndDemoRequiresExplicitSelection()throws Exception{
        var android=android();
        for(String invalid:new String[]{"a".repeat(73),"é".repeat(37),"😀".repeat(19),"\uD800","x\0"})
            assertEquals(400,assertThrows(AcademicFailure.class,()->android.autenticar("synthetic.student",invalid)).status());
        assertTrue(server.paths.isEmpty());
        for(String valid:new String[]{"a".repeat(72),"é".repeat(36),"😀".repeat(18)})android.autenticar("synthetic.student",valid);
        var repository=new CampusRepository();
        try{
            assertThrows(AcademicFailure.class,()->repository.getCursos(null));assertFalse(repository.isModoDemoActivo());
            repository.setForzarModoDemo(true);assertFalse(repository.getCursos(null).isEmpty());assertTrue(repository.isModoDemoActivo());
        }finally{repository.shutdown();}
    }
    @Test void strictResponseValidationRejectsUnexpectedFieldsDuplicatesAndBrokenPage(){
        var api=server.client();api.login("synthetic.student","synthetic");
        for(String malformed:new String[]{"{\"items\":[],\"limit\":20,\"hasNext\":true,\"nextAfterId\":1}",
            "{\"items\":[],\"limit\":20,\"hasNext\":false,\"nextAfterId\":null,\"secret\":1}",
            "{\"items\":[],\"limit\":20,\"limit\":20,\"hasNext\":false,\"nextAfterId\":null}"}){
            server.nextBody=malformed;assertEquals(502,assertThrows(AcademicFailure.class,()->api.courses(0,20,null)).status());
        }
    }
    @Test void unavailableServerAndWrongPasswordDoNotLeaveAuthenticatedSession(){
        var android=android();assertEquals(401,assertThrows(AcademicFailure.class,()->android.autenticar("synthetic.student","wrong")).status());
        assertFalse(android.sesionActiva());android.autenticar("synthetic.student","synthetic");server.close();
        assertEquals(503,assertThrows(AcademicFailure.class,()->android.cursos(0,20,null)).status());
    }
    @Test void readTimeoutAndRedirectAreNotRetriedOrReplacedByDemo(){
        var android=android();android.autenticar("synthetic.student","synthetic");
        int before=server.paths.size();server.nextStatus=302;
        assertEquals(502,assertThrows(AcademicFailure.class,()->android.cursos(0,20,null)).status());
        assertEquals(before+1,server.paths.size());
        server.nextDelayMillis=5500;
        assertEquals(503,assertThrows(AcademicFailure.class,()->android.cursos(0,20,null)).status());
        assertEquals(before+2,server.paths.size());
    }
}
