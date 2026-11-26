package pe.monitorcampus.web.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.PasswordField;
import pe.monitorcampus.web.api.*;
import pe.monitorcampus.client.AcademicFailure;
import pe.monitorcampus.contracts.LoginRequest;

/** Prepared UI component, deliberately NO @Route or bean. Only test applications mount it today. */
public final class AcademicWorkspace extends Div {
    private final WebAcademicSession session;
    private final boolean testBackend;
    private final TextField identifier=new TextField("Usuario academico");
    private final PasswordField password=new PasswordField("Contraseña");
    private final Paragraph message=new Paragraph();
    private final Div results=new Div();
    private final TextField student=new TextField("USUARIOS.ID del estudiante destino (permiso validado por servidor)");
    private Long cursor;
    private Runnable nextAction=()->{};
    private final Button login=new Button("Ingresar",event->login());
    private final Button more=new Button("Siguiente pagina",event->nextAction.run());
    public AcademicWorkspace(WebAcademicSession session,boolean testBackend) {
        this.session=session;
        this.testBackend=testBackend;
        add(new H2("Consulta academica"),new Paragraph(testBackend?"DEMO · SERVIDOR EXCLUSIVO DE PRUEBAS · DATOS SINTETICOS":"Integracion academica preparada"),
            identifier,password,login,new Button("Mis cursos",event->courses(0)),new Button("Cerrar sesion",event->{session.logout();results.removeAll();student.clear();more.setEnabled(false);}),student,message,results,more);
        student.setVisible(false);student.setId("academic-student-target");
        identifier.setId("academic-identifier");password.setId("academic-password");login.setId("academic-login");
        results.setId("academic-results");more.setId("academic-more");more.setEnabled(false);
    }
    private void login() {
        try {
            session.login(new LoginRequest(identifier.getValue(),password.getValue(),false));
            if(session.client().isDemoSource()!=testBackend){session.logout();throw new AcademicFailure(503);}
            student.setVisible("profesor".equals(session.client().roleForDisplay()));
            courses(0);
        }
        catch(AcademicFailure failure){failed(failure);}finally{password.clear();}
    }
    public void courses(long after) {
        try {
            var page=session.client().myCourses(new AcademicBackend.PageRequest(20,after,null));
            results.removeAll();message.setText(page.items().isEmpty()?"Sin cursos autorizados.":"Cursos autorizados");
            for(var course:page.items()) {
                var row=new Div(new Paragraph(course.codigo()+" · "+course.nombre()+" · "+(course.activo()?"Activo":"Inactivo")));
                row.add(new Button("Notas",event->selected(course.id(),true)),new Button("Asistencia",event->selected(course.id(),false)));results.add(row);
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
        results.removeAll();message.setText("Notas publicadas autorizadas");
        page.items().forEach(item->results.add(new Paragraph("Evaluacion "+item.evaluacionId()+": "+(item.nota()==null?"Sin nota":item.nota().toPlainString()))));
    }
    private void showAttendance(AcademicRecordsBackend.Page<AcademicRecordsBackend.Attendance> page) {
        results.removeAll();message.setText("Asistencia autorizada");
        page.items().forEach(item->results.add(new Paragraph("Sesion "+item.sesionId()+": "+item.estado())));
    }
    private static AcademicBackend.PageRequest page(long after){return new AcademicBackend.PageRequest(20,after,null);}
    private void failed(AcademicFailure failure){results.removeAll();more.setEnabled(false);message.setText(failure.getMessage());}
}
