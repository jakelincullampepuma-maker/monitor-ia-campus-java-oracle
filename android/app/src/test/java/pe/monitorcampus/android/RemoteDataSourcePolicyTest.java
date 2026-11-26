package pe.monitorcampus.android;

import org.junit.Test;
import static org.junit.Assert.*;

import pe.monitorcampus.android.data.RemoteCampusDataSource;

public class RemoteDataSourcePolicyTest {

    @Test
    public void testAceptaUrlEmuladorDebug() {
        RemoteCampusDataSource ds = new RemoteCampusDataSource("http://10.0.2.2:8080/",true);
        assertEquals("http://10.0.2.2:8080/", ds.getBaseUrl());
        assertFalse(ds.esModoDemo());
    }

    @Test
    public void testAceptaUrlLoopbackDebug() {
        RemoteCampusDataSource ds = new RemoteCampusDataSource("http://127.0.0.1:8080",true);
        assertEquals("http://127.0.0.1:8080/", ds.getBaseUrl());
    }

    @Test
    public void testAceptaHttpsProduccion() {
        RemoteCampusDataSource ds = new RemoteCampusDataSource("https://campus.universidad.edu.pe/");
        assertEquals("https://campus.universidad.edu.pe/", ds.getBaseUrl());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRechazaHttpEnDominioRemoto() {
        // Regla no negociable: HTTP no cifrado está prohibido fuera de local debug
        new RemoteCampusDataSource("http://api.externa.com/");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRechazaUrlVacia() {
        new RemoteCampusDataSource("");
    }
}
