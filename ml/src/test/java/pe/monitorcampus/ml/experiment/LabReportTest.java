package pe.monitorcampus.ml.experiment;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;
class LabReportTest {
    static LabReport.Report r;
    @BeforeAll static void setup(){r=LabReport.compute();}
    @Test void metricsUseHeldOutData(){assertEquals(120,r.validation().n());assertEquals(120,r.test().n());assertEquals(120,r.predictions().size());assertTrue(r.test().mae()>0);assertTrue(r.test().mae()<r.test().mae_persistencia());}
    @Test void recommendationsUseOfflineFixture(){assertEquals(0.5,r.r1Precision(),1e-9);assertTrue(r.r1Precision()>r.r0Precision());assertEquals(r.r1Precision(),r.r1Recall(),1e-9);}
    @Test void exportProducesReadableCharts(@TempDir Path dir)throws Exception{LabReport.export(r,dir);for(String name:new String[]{"01-mae","02-accuracy","03-regresion","04-clusters","05-recomendaciones"}){var image=ImageIO.read(dir.resolve(name+".png").toFile());assertNotNull(image);assertTrue(image.getWidth()>500);}assertTrue(Files.readString(dir.resolve("metricas-tribuo.csv")).contains("TEST,120,"));}
}
