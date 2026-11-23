package pe.monitorcampus.web;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
@Route("preparacion") @PageTitle("Monitor IA Campus — preparación Java / Oracle")
public class PreparationView extends VerticalLayout {
    public PreparationView() {
        setMaxWidth("960px"); setPadding(true);
        add(new H1("Monitor IA Campus 3.0"),new Paragraph("Base Java / Oracle en preparación"),
            new Paragraph("I1: backend e integración · I2: ML · I3: DL y visión · I4: web Vaadin · I5: Android Java"),
            new Paragraph("Autenticación, cursos, notas y chatbot: contratos propuestos; todavía no operativos."),
            new Paragraph("No hay conexión directa del navegador a Oracle. Modelos y biometría permanecen inactivos."));
    }
}
