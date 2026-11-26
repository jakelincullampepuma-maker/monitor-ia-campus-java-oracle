package pe.monitorcampus.android;

import org.junit.Test;
import pe.monitorcampus.android.data.*;
import pe.monitorcampus.client.AcademicFailure;
import static org.junit.Assert.*;

/** Historical class name: fallback on real failures has intentionally been removed. */
public class HybridRepositoryFallbackTest {
    @Test public void noConfiguredRemoteIsUnavailableInsteadOfDemo()throws Exception{
        var repository=new CampusRepository();
        try{
            assertFalse(repository.isModoDemoActivo());
            try{repository.getCursos(null);fail("Must fail closed");}catch(AcademicFailure expected){assertEquals(503,expected.status());}
            assertFalse(repository.isUltimoLlamadoFueFallback());
        }finally{repository.shutdown();}
    }
    @Test public void demoMustBeExplicitlySelected()throws Exception{
        var repository=new CampusRepository();
        try{repository.setForzarModoDemo(true);assertFalse(repository.getCursos(null).isEmpty());assertTrue(repository.isModoDemoActivo());}
        finally{repository.shutdown();}
    }
    @Test public void accidentallyWiringMockAsRealStillFailsClosed()throws Exception{
        var repository=new CampusRepository();
        try{
            repository.setRemoteDataSource(new MockCampusDataSource());
            try{repository.getCursos(null);fail("Mock must not impersonate real source");}catch(AcademicFailure expected){assertEquals(503,expected.status());}
            assertFalse(repository.isModoDemoActivo());
        }finally{repository.shutdown();}
    }
}
