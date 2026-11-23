package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.preview.DemoCalendar;
import static pe.monitorcampus.web.ui.Elements.*;

public class CalendarPanel extends Div {
    private YearMonth month=YearMonth.of(2025,6);
    private final PreviewRole role;private final String courseScope;
    private final com.vaadin.flow.component.HtmlContainer body=node("div","");
    public CalendarPanel(PreviewRole role){
        this(role,null);
    }
    public CalendarPanel(PreviewRole role,String courseScope){
        this.role=role;this.courseScope=courseScope;
        setClassName("page wb-page");
        add(heading("ORGANIZA TU SEMANA",role==PreviewRole.TEACHER?"Sesiones":"Calendario",
                "Agenda sintética de junio de 2025. Sin calendario conectado ni altas de sesiones."));
        add(node("div","rose-toolbar",button("← Mes anterior","secondary",()->{month=month.minusMonths(1);render();}),
                button("Junio de 2025","secondary",()->{month=YearMonth.of(2025,6);render();}),
                button("Mes siguiente →","secondary",()->{month=month.plusMonths(1);render();})),body);render();
    }
    private void render(){
        body.removeAll();body.add(text("h2","rose-calendar-head",month.format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.forLanguageTag("es")))));
        var grid=node("section","rose-calendar");grid.getElement().setAttribute("aria-label","Calendario mensual de demostración");
        for(var day:new String[]{"Lun","Mar","Mié","Jue","Vie","Sáb","Dom"})grid.add(text("div","rose-day-heading",day));
        int offset=month.atDay(1).getDayOfWeek().getValue()-1;
        for(int i=0;i<offset;i++)grid.add(node("div",""));
        for(int number=1;number<=month.lengthOfMonth();number++){
            var date=month.atDay(number);var cell=node("div","",text("span","",String.valueOf(number)));
            for(var event:DemoCalendar.events(role,courseScope,month))if(event.date().equals(date))
                cell.add(button(event.title(),"",()->PreviewDialogs.info("Sesión demo",event.detail())));
            grid.add(cell);
        }
        body.add(grid);
    }
}
