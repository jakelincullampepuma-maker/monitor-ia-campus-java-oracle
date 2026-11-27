package pe.monitorcampus.web.api;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.PasswordField;
import org.junit.jupiter.api.Test;
import pe.monitorcampus.web.views.AcademicWorkspace;
import pe.monitorcampus.client.AcademicFailure;
import static org.junit.jupiter.api.Assertions.*;

class AcademicWorkspaceHttpTest {
    @Test void loginCoursesNotesAndAttendanceScreensExchangeHttpWithoutExposingToken()throws Exception{
        try(var server=new DemoAcademicServer()){
            var rotations=new AtomicInteger();var session=new WebAcademicSession(server.webClient(),rotations::incrementAndGet);
            var workspace=new AcademicWorkspace(session,true);
            ((TextField)find(workspace,"academic-identifier")).setValue("synthetic.student");
            var password=(PasswordField)find(workspace,"academic-password");password.setValue("synthetic");
            ((Button)find(workspace,"academic-login")).click();
            assertEquals(1,rotations.get());assertEquals("",password.getValue());
            assertTrue(workspace.getElement().getOuterHTML().contains("Curso sintetico A"));
            assertTrue(workspace.getElement().getOuterHTML().contains("DEMO"));
            workspace.grades(11);assertTrue(workspace.getElement().getOuterHTML().contains("Sin nota"));
            workspace.attendance(11);assertTrue(workspace.getElement().getOuterHTML().contains("TARDANZA"));
            assertFalse(workspace.getElement().getOuterHTML().contains("access_token"));
            server.nextStatus=503;server.nextBody="{\"detail\":\"PRIVATE_SENTINEL\"}";
            workspace.courses(0);assertFalse(workspace.getElement().getOuterHTML().contains("PRIVATE_SENTINEL"));
            assertFalse(workspace.getElement().getOuterHTML().contains("Curso sintetico A"));
        }
    }
    @Test void webSessionsAreIsolatedLoseTokensOnPassivationAndFailClosedWhenRotationFails()throws Exception{
        try(var server=new DemoAcademicServer()){
            var first=new WebAcademicSession(server.webClient(),()->{});var other=new WebAcademicSession(server.webClient(),()->{});
            first.login(new pe.monitorcampus.contracts.LoginRequest("synthetic.student","synthetic",false));
            assertFalse(other.client().active());
            var bytes=new ByteArrayOutputStream();try(var output=new ObjectOutputStream(bytes)){output.writeObject(first);}
            var restored=(WebAcademicSession)new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
            assertThrows(AcademicFailure.class,restored::client);
            var restoredScreen=new AcademicWorkspace(restored,true);
            ((TextField)find(restoredScreen,"academic-identifier")).setValue("synthetic.student");
            ((PasswordField)find(restoredScreen,"academic-password")).setValue("synthetic");
            assertDoesNotThrow(()->((Button)find(restoredScreen,"academic-login")).click());
            assertFalse(((Button)find(restoredScreen,"academic-courses")).isEnabled());
            assertEquals("",((PasswordField)find(restoredScreen,"academic-password")).getValue());
            assertFalse(new String(bytes.toByteArray(),StandardCharsets.ISO_8859_1).contains("access_token"));
            var failed=new WebAcademicSession(server.webClient(),()->{throw new IllegalStateException();});
            assertThrows(AcademicFailure.class,()->failed.login(new pe.monitorcampus.contracts.LoginRequest("synthetic.student","synthetic",false)));
            assertFalse(failed.client().active());first.logout();assertFalse(first.client().active());
        }
    }
    @Test void demoResponsesCannotBeDisplayedAsRealAndTeacherDestinationsAreRecheckedByServer()throws Exception{
        try(var server=new DemoAcademicServer()){
            var session=new WebAcademicSession(server.webClient(),()->{});
            var unlabeled=new AcademicWorkspace(session,false);
            ((TextField)find(unlabeled,"academic-identifier")).setValue("synthetic.student");
            ((PasswordField)find(unlabeled,"academic-password")).setValue("synthetic");
            ((Button)find(unlabeled,"academic-login")).click();assertFalse(session.client().active());
            assertFalse(unlabeled.getElement().getOuterHTML().contains("Curso sintetico A"));
            var teacher=new AcademicWorkspace(new WebAcademicSession(server.webClient(),()->{}),true);
            ((TextField)find(teacher,"academic-identifier")).setValue("synthetic.teacher");
            ((PasswordField)find(teacher,"academic-password")).setValue("synthetic");
            ((Button)find(teacher,"academic-login")).click();teacher.studentGrades(11,71);
            assertTrue(teacher.getElement().getOuterHTML().contains("Sin nota"));
            teacher.studentGrades(11,72);assertFalse(teacher.getElement().getOuterHTML().contains("Sin nota"));
        }
    }
    @Test void logoutRemovesRecordsAndRestoresTheLoginControls()throws Exception{
        try(var server=new DemoAcademicServer()){
            var session=new WebAcademicSession(server.webClient(),()->{});
            var workspace=new AcademicWorkspace(session,true);
            ((TextField)find(workspace,"academic-identifier")).setValue("synthetic.teacher");
            ((PasswordField)find(workspace,"academic-password")).setValue("synthetic");
            ((Button)find(workspace,"academic-login")).click();
            var target=(TextField)find(workspace,"academic-student-target");target.setValue("71");
            workspace.studentGrades(11,71);
            assertTrue(workspace.getElement().getOuterHTML().contains("Sin nota"));
            ((Button)find(workspace,"academic-logout")).click();
            assertFalse(session.client().active());assertEquals("",target.getValue());assertFalse(target.isVisible());
            assertEquals("",((TextField)find(workspace,"academic-identifier")).getValue());
            assertFalse(((Button)find(workspace,"academic-courses")).isEnabled());
            assertFalse(((Button)find(workspace,"academic-more")).isEnabled());
            assertFalse(workspace.getElement().getOuterHTML().contains("Sin nota"));
            assertTrue(find(workspace,"academic-login").getParent().orElseThrow().getParent().orElseThrow().isVisible());
        }
    }
    private static Component find(Component root,String id){return children(root).filter(c->c.getId().orElse("").equals(id)).findFirst().orElseThrow();}
    private static Stream<Component> children(Component root){return Stream.concat(Stream.of(root),root.getChildren().flatMap(AcademicWorkspaceHttpTest::children));}
}
