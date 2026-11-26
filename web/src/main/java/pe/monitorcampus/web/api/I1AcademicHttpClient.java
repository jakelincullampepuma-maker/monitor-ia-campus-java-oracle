package pe.monitorcampus.web.api;

import java.util.Objects;
import pe.monitorcampus.client.AcademicApiClient;
import pe.monitorcampus.contracts.LoginRequest;

/** Explicit server-side adapter; not a bean and not wired to production LoginView. */
public final class I1AcademicHttpClient implements AcademicAuthentication, AcademicBackend, AcademicRecordsBackend {
    private final AcademicApiClient api;
    public I1AcademicHttpClient(AcademicApiClient api) { this.api=Objects.requireNonNull(api); }
    @Override public Access login(LoginRequest request) {
        if (request==null || request.isRecordarme()) throw new pe.monitorcampus.client.AcademicFailure(400);
        api.login(request.getIdentificador(),request.getPassword());
        return new Access(api.session().bearer(),"bearer",api.session().remainingSeconds(),api.session().roleForDisplay());
    }
    public void logout() { api.session().clear(); }
    public boolean active() { return api.session().active(); }
    public boolean isDemoSource(){return api.session().isDemoSource();}
    public String roleForDisplay() { return api.session().roleForDisplay(); }
    @Override public CoursePage myCourses(PageRequest page) {
        var result=api.courses(page.afterId()==null?0:page.afterId(),page.limit(),page.activo());
        return new CoursePage(result.items().stream().map(item->new Course(item.id(),item.codigo(),item.nombre(),item.activo())).toList(),
            result.limit(),result.hasNext(),result.nextAfterId());
    }
    @Override public Page<Grade> ownGrades(long course,PageRequest page) { records(page);return grades(api.ownGrades(course,after(page),page.limit())); }
    @Override public Page<Attendance> ownAttendance(long course,PageRequest page) { records(page);return attendance(api.ownAttendance(course,after(page),page.limit())); }
    @Override public Page<Grade> assignedStudentGrades(long course,long student,PageRequest page) { records(page);return grades(api.studentGrades(course,student,after(page),page.limit())); }
    @Override public Page<Attendance> assignedStudentAttendance(long course,long student,PageRequest page) { records(page);return attendance(api.studentAttendance(course,student,after(page),page.limit())); }
    private static long after(PageRequest page) { return page.afterId()==null?0:page.afterId(); }
    private static void records(PageRequest page) { if(page.activo()!=null)throw new pe.monitorcampus.client.AcademicFailure(400); }
    private static Page<Grade> grades(AcademicApiClient.Page<AcademicApiClient.Grade> page) {
        return new Page<>(page.items().stream().map(item->new Grade(item.id(),item.evaluacionId(),item.nota())).toList(),page.limit(),page.hasNext(),page.nextAfterId());
    }
    private static Page<Attendance> attendance(AcademicApiClient.Page<AcademicApiClient.Attendance> page) {
        return new Page<>(page.items().stream().map(item->new Attendance(item.id(),item.sesionId(),AttendanceState.valueOf(item.estado().name()))).toList(),page.limit(),page.hasNext(),page.nextAfterId());
    }
}
