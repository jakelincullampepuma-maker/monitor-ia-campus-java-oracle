package pe.monitorcampus.web;

import org.junit.jupiter.api.Test;
import pe.monitorcampus.web.preview.DemoCatalog;
import pe.monitorcampus.web.preview.PreviewRole;
import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class DesignResourcesTest {
    @Test void originalPhotosAreRealLocalImages() throws Exception {
        for(var photo:new String[]{"java","database","web","ai","classroom"}){
            try(var input=getClass().getResourceAsStream("/META-INF/resources/assets/photos/"+photo+".jpg")){
                assertNotNull(input,photo);var image=ImageIO.read(input);assertNotNull(image,photo);
                assertTrue(image.getWidth()>=1000,photo);assertTrue(image.getHeight()>100,photo);
            }
        }
        assertEquals(4,DemoCatalog.courses(PreviewRole.STUDENT).stream().map(DemoCatalog.Course::photo).distinct().count());
    }
    @Test void fontsHaveLocalSourcesAndIncludedLicenses() throws Exception {
        String css=resource("styles/fonts.css");
        assertFalse(css.contains("https://"));assertTrue(css.contains("DM Sans"));assertTrue(css.contains("Manrope"));
        for(int i=0;i<8;i++)try(var font=getClass().getResourceAsStream("/META-INF/resources/assets/fonts/font-"+i+".ttf")){
            assertNotNull(font);assertTrue(font.readAllBytes().length>10000);
        }
        assertTrue(resource("assets/fonts/dmsans-OFL.txt").contains("SIL OPEN FONT LICENSE"));
        assertTrue(resource("assets/fonts/manrope-OFL.txt").contains("SIL OPEN FONT LICENSE"));
    }
    @Test void localStylesDoNotRequestRemoteAssetsOrRequireTailwindRuntime() throws Exception {
        for(var name:new String[]{"rose-index.css","rose-identity.css","rose-modules.css","flow-adaptation.css"}){
            String css=resource("styles/"+name);assertFalse(css.contains("@import"),name);
            assertFalse(css.contains("https://"),name);
        }
        assertTrue(resource("assets/icons/courses.svg").contains("viewBox=\"0 0 24 24\""));
    }
    private String resource(String path)throws Exception{
        try(var input=getClass().getResourceAsStream("/META-INF/resources/"+path)){
            assertNotNull(input,path);return new String(input.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
}
