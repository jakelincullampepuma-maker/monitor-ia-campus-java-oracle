package pe.monitorcampus.ml.experiment;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.io.TempDir;

class KMeansTest {
    private static final double[][] POINTS={{0,0},{0,1},{1,0},{10,10},{10,11},{11,10}};
    @Test void scalerUsesTrainingOnly(){
        var scaler=KMeans.Scaler.fit(new double[][]{{1,10},{3,30}});
        assertArrayEquals(new double[]{2,20},scaler.means(),1e-10);
        assertArrayEquals(new double[]{1,10},scaler.scales(),1e-10);
        assertArrayEquals(new double[]{98,8},scaler.transform(new double[]{100,100}),1e-10);
    }
    @Test void constantColumnAndInverse(){
        var scaler=KMeans.Scaler.fit(new double[][]{{7,2},{7,4},{7,6}});
        assertArrayEquals(new double[]{0,0},scaler.transform(new double[]{7,4}),1e-10);
        assertArrayEquals(new double[]{7,6},scaler.inverse(scaler.transform(new double[]{7,6})),1e-10);
    }
    @Test void separatesKnownGroups(){
        var m=KMeans.fit(POINTS,2,17,100);int[] a=m.predict(POINTS);
        assertEquals(a[0],a[1]);assertEquals(a[1],a[2]);assertEquals(a[3],a[4]);assertEquals(a[4],a[5]);assertNotEquals(a[0],a[3]);
        assertEquals(8.0/3,m.inertia(),1e-10);
    }
    @Test void deterministicTraining(){
        var a=KMeans.fit(POINTS,2,17,100);var b=KMeans.fit(POINTS,2,17,100);
        assertArrayEquals(a.predict(POINTS),b.predict(POINTS));assertEquals(a.inertia(),b.inertia(),1e-12);
    }
    @Test void modelCentersAreDefensiveCopies(){
        var m=KMeans.fit(POINTS,2,17,100);int before=m.predict(POINTS[0]);m.centers()[before][0]=1000;assertEquals(before,m.predict(POINTS[0]));
    }
    @Test void silhouetteMatchesSimpleManualExample(){
        double[][] x={{0},{2},{10},{12}};assertEquals((0.8181818181818182+0.7777777777777778)/2,KMeans.silhouette(x,new int[]{0,0,1,1},2),1e-12);
        assertTrue(Double.isNaN(KMeans.silhouette(x,new int[]{0,0,0,0},2)));
    }
    @Test void randIndexIgnoresLabelOrder(){
        assertEquals(1,KMeans.adjustedRand(new int[]{0,0,1,1},new int[]{9,9,2,2}),1e-12);
        assertEquals(-0.5,KMeans.adjustedRand(new int[]{0,0,1,1},new int[]{0,1,0,1}),1e-12);
    }
    @Test void rejectsBadInputs(){
        assertThrows(IllegalArgumentException.class,()->KMeans.fit(POINTS,7,1,100));
        assertThrows(IllegalArgumentException.class,()->KMeans.fit(new double[][]{{1},{1}},2,1,100));
        assertThrows(IllegalArgumentException.class,()->KMeans.Scaler.fit(new double[][]{{Double.NaN}}));
    }
    @Test void completeExperimentProducesEvidence(@TempDir Path tmp)throws Exception{
        Path csv=tmp.resolve("data.csv"),out=tmp.resolve("out");AcademicDataset.write(csv,AcademicDataset.generate(AcademicDataset.SEED));
        ClusteringDemo.main(new String[]{csv.toString(),out.toString()});
        assertEquals(601,Files.readAllLines(out.resolve("clusters.csv")).size());
        assertEquals(6,Files.readAllLines(out.resolve("candidatos.csv")).size());
        assertTrue(Files.readString(out.resolve("resumen.txt")).contains("K seleccionado: 2"));
        assertTrue(Files.size(out.resolve("clusters_test.png"))>1000);
    }
}
