package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.PasswordField;
import pe.monitorcampus.web.api.*;
import pe.monitorcampus.client.AcademicFailure;
import pe.monitorcampus.contracts.LoginRequest;

/** Prepared UI component, deliberately NO @Route or bean. Only test applications mount it today. */
@StyleSheet("/academic-workspace.css")
public final class AcademicWorkspace extends Div {
    private final WebAcademicSession session;
    private final boolean testBackend;
    private final TextField identifier=new TextField("Usuario academico");
    private final PasswordField password=new PasswordField("Contraseña");
    private final Paragraph message=new Paragraph();
    private final Div results=new Div();
    private final Div credentials=new Div();
    private final H2 section=new H2("Acceso de prueba");
    private final TextField student=new TextField("USUARIOS.ID del estudiante destino (permiso validado por servidor)");
    private Long cursor;
    private Runnable nextAction=()->{};
    private final Button login=new Button("Ingresar",event->login());
    private final Button coursesButton=new Button("Mis cursos",event->courses(0));
    private final Button logoutButton=new Button("Cerrar sesión",event->logout());
    private final Button more=new Button("Siguiente página",event->nextAction.run());
    public AcademicWorkspace(WebAcademicSession session,boolean testBackend) {
        this.session=session;
        this.testBackend=testBackend;
        setClassName("academic-workspace");
        var heading=new H2("Tu espacio académico");
        var badge=new Span(testBackend?"DEMO HTTP · SOLO DATOS SINTÉTICOS":"Integración académica preparada");
        badge.setClassName("academic-source");badge.setId("academic-source");
        var hero=new Div(badge,heading,new Paragraph(testBackend
            ?"Consulta cursos, notas y asistencia del servidor de fixtures. No uses contraseñas reales. No hay conexión con Oracle."
            :"Consultas sujetas a la identidad y los permisos verificados por el servidor."));
        hero.setClassName("academic-hero");
        identifier.setLabel("Usuario académico");identifier.setAutocomplete(com.vaadin.flow.component.textfield.Autocomplete.OFF);
        password.setAutocomplete(com.vaadin.flow.component.textfield.Autocomplete.OFF);
        credentials.add(new H3("Acceso de prueba"),new Paragraph(testBackend
            ?"Usa synthetic.student o synthetic.teacher y texto de prueba. Este acceso DEMO no es un login productivo."
            :"Introduce tus credenciales únicamente en un entorno autorizado."));
        var form=new Div(identifier,password,login);form.setClassName("academic-form");credentials.add(form);
        credentials.setClassName("academic-card academic-credentials");
        var actions=new Div(coursesButton,logoutButton);actions.setClassName("academic-actions");
        coursesButton.setId("academic-courses");logoutButton.setId("academic-logout");
        coursesButton.setEnabled(false);logoutButton.setEnabled(false);
        message.setId("academic-message");message.getElement().setAttribute("role","status");
        message.getElement().setAttribute("aria-live","polite");
        message.setText("Inicia una sesión de prueba para consultar los datos autorizados.");
        var panel=new Div(section,actions,student,message,results,more);panel.setClassName("academic-card academic-panel");
        add(hero,credentials,panel);
        student.setVisible(false);student.setId("academic-student-target");
        identifier.setId("academic-identifier");password.setId("academic-password");login.setId("academic-login");
        results.setId("academic-results");results.setClassName("academic-results");more.setId("academic-more");more.setEnabled(false);
    }
    private void login() {
        try {
            session.login(new LoginRequest(identifier.getValue(),password.getValue(),false));
            if(session.client().isDemoSource()!=testBackend){session.logout();throw new AcademicFailure(503);}
            student.setVisible("profesor".equals(session.client().roleForDisplay()));
            credentials.setVisible(false);coursesButton.setEnabled(true);logoutButton.setEnabled(true);
            courses(0);
        }
        catch(AcademicFailure failure){failed(failure);}finally{password.clear();}
    }
    public void courses(long after) {
        try {
            var page=session.client().myCourses(new AcademicBackend.PageRequest(20,after,null));
            section.setText("Mis cursos");
            results.removeAll();message.setText(page.items().isEmpty()?"Sin cursos autorizados.":"Cursos autorizados");
            for(var course:page.items()) {
                var row=new Div(new Span(course.codigo()),new H3(course.nombre()),new Paragraph("ID "+course.id()+" · "+(course.activo()?"Activo":"Inactivo")));
                row.setClassName("academic-course");row.setId("academic-course-"+course.id());
                var grades=new Button("Notas",event->selected(course.id(),true));grades.setAriaLabel("Notas de "+course.codigo());
                var attendance=new Button("Asistencia",event->selected(course.id(),false));attendance.setAriaLabel("Asistencia de "+course.codigo());
                var links=new Div(grades,attendance);links.setClassName("academic-actions");row.add(links);results.add(row);
            }
            cursor=page.nextAfterId();more.setEnabled(page.hasNext());
            nextAction=()->courses(cursor==null?0:cursor);
        } catch(AcademicFailure failure){failed(failure);}
    }
    public void grades(long course) {
        readGrades(course,null,0);
    }
    public void attendance(long course) {
        readAttendance(course,null,0);
    }
    public void studentGrades(long course,long student) {
        readGrades(course,student,0);
    }
    public void studentAttendance(long course,long student) {
        readAttendance(course,student,0);
    }
    private void selected(long course,boolean grades){
        try {
            if("profesor".equals(session.client().roleForDisplay())){
                if(!student.getValue().matches("[1-9][0-9]{0,9}"))throw new AcademicFailure(400);
                long target=Long.parseLong(student.getValue());
                if(target>Integer.MAX_VALUE)throw new AcademicFailure(400);
                if(grades)studentGrades(course,target);else studentAttendance(course,target);
            }else if(grades)grades(course);else attendance(course);
        }catch(AcademicFailure failure){failed(failure);}
    }
    private void readGrades(long course,Long target,long after){
        try{
            var page=target==null?session.client().ownGrades(course,page(after)):session.client().assignedStudentGrades(course,target,page(after));
            showGrades(page);more.setEnabled(page.hasNext());nextAction=()->readGrades(course,target,page.nextAfterId()==null?0:page.nextAfterId());
        }catch(AcademicFailure failure){failed(failure);}
    }
    private void readAttendance(long course,Long target,long after){
        try{
            var page=target==null?session.client().ownAttendance(course,page(after)):session.client().assignedStudentAttendance(course,target,page(after));
            showAttendance(page);more.setEnabled(page.hasNext());nextAction=()->readAttendance(course,target,page.nextAfterId()==null?0:page.nextAfterId());
        }catch(AcademicFailure failure){failed(failure);}
    }
    private void showGrades(AcademicRecordsBackend.Page<AcademicRecordsBackend.Grade> page) {
        section.setText("Notas publicadas");
        results.removeAll();message.setText("Notas publicadas autorizadas");
        if(page.items().isEmpty())results.add(new Paragraph("No hay notas publicadas para esta consulta."));
        page.items().forEach(item->{var row=new Div(new H3("Evaluación "+item.evaluacionId()),new Paragraph(item.nota()==null?"Sin nota":item.nota().toPlainString()));row.setClassName("academic-record");results.add(row);});
    }
    private void showAttendance(AcademicRecordsBackend.Page<AcademicRecordsBackend.Attendance> page) {
        section.setText("Asistencia");
        results.removeAll();message.setText("Asistencia autorizada");
        if(page.items().isEmpty())results.add(new Paragraph("No hay registros de asistencia para esta consulta."));
        page.items().forEach(item->{var row=new Div(new H3("Sesión "+item.sesionId()),new Paragraph(item.estado().name()));row.setClassName("academic-record");results.add(row);});
    }
    private static AcademicBackend.PageRequest page(long after){return new AcademicBackend.PageRequest(20,after,null);}
    private void failed(AcademicFailure failure){
        results.removeAll();more.setEnabled(false);message.setText(failure.getMessage());
        if(!active()){
            credentials.setVisible(true);student.clear();student.setVisible(false);
            coursesButton.setEnabled(false);logoutButton.setEnabled(false);section.setText("Acceso de prueba");
        }
    }
    private boolean active(){
        // Passivation deliberately removes the client/token; rendering an error must also fail closed.
        try{return session.client().active();}catch(AcademicFailure unavailable){return false;}
    }
    private void logout(){
        session.logout();results.removeAll();identifier.clear();password.clear();student.clear();student.setVisible(false);
        credentials.setVisible(true);coursesButton.setEnabled(false);logoutButton.setEnabled(false);more.setEnabled(false);
        nextAction=()->{};cursor=null;section.setText("Acceso de prueba");message.setText("Sesión cerrada. Los datos de la consulta se han retirado.");
    }
}
