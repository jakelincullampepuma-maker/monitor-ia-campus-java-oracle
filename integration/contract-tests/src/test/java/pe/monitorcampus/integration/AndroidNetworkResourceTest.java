package pe.monitorcampus.integration;

import java.nio.file.Path;
import java.util.HashSet;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Source-resource checks only. Does not claim Android manifest merging or device verification. */
class AndroidNetworkResourceTest {
    private org.w3c.dom.Document read(String sourceSet)throws Exception{
        var factory=DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        return factory.newDocumentBuilder().parse(Path.of(System.getProperty("integration.repo"),
            "android/app/src/"+sourceSet+"/res/xml/network_security_config.xml").toFile());
    }
    @Test void releaseSourceResourceDoesNotPermitCleartext()throws Exception{
        var document=read("main");
        assertEquals("false",document.getElementsByTagName("base-config").item(0).getAttributes().getNamedItem("cleartextTrafficPermitted").getNodeValue());
        assertEquals(0,document.getElementsByTagName("domain-config").getLength());
    }
    @Test void debugExceptionIsLimitedToLocalFixtures()throws Exception{
        var document=read("debug");
        assertEquals("false",document.getElementsByTagName("base-config").item(0).getAttributes().getNamedItem("cleartextTrafficPermitted").getNodeValue());
        var configs=document.getElementsByTagName("domain-config");assertEquals(1,configs.getLength());
        assertEquals("true",configs.item(0).getAttributes().getNamedItem("cleartextTrafficPermitted").getNodeValue());
        var domains=document.getElementsByTagName("domain");var hosts=new HashSet<String>();
        for(int i=0;i<domains.getLength();i++){
            var domain=domains.item(i);assertEquals("false",domain.getAttributes().getNamedItem("includeSubdomains").getNodeValue());hosts.add(domain.getTextContent());
        }
        assertEquals(java.util.Set.of("10.0.2.2","127.0.0.1"),hosts);
    }
}
