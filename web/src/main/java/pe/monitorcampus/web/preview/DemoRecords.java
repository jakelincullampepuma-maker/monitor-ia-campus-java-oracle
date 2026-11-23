package pe.monitorcampus.web.preview;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Reference fixtures only; nullable/unpublished grades are never rendered as zero. */
public final class DemoRecords {
    public record Attendance(String courseId,String date,String session,String state,String time) {}
    private static final Map<String,BigDecimal> AVERAGES=Map.of("java",new BigDecimal("17.4"),
            "oracle",new BigDecimal("15.8"),"web",new BigDecimal("18.1"));
    private static final List<Attendance> ATTENDANCE=List.of(
            new Attendance("java","10/06/2025","Introducción a POO","Presente","16:58"),
            new Attendance("java","03/06/2025","Clases y objetos","Tardanza","17:04"),
            new Attendance("java","27/05/2025","Fundamentos Java","Presente","16:56"),
            new Attendance("oracle","11/06/2025","Consultas relacionales","Presente","17:59"),
            new Attendance("web","06/06/2025","Diseño responsive","Ausente","—"));
    private DemoRecords() {}
    public static BigDecimal average(String courseId) { return AVERAGES.get(courseId); }
    public static List<Attendance> attendance(PreviewRole role,String courseId){
        var allowed=DemoCatalog.courses(role).stream().map(DemoCatalog.Course::id).toList();
        return ATTENDANCE.stream().filter(a->allowed.contains(a.courseId)&&
                (courseId==null||a.courseId.equals(courseId))).toList();
    }
}
