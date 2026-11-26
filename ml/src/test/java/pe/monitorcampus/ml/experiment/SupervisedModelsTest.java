package pe.monitorcampus.ml.experiment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.ml.experiment.SupervisedModels.*;

class SupervisedModelsTest {
    private static AcademicDataset.Row row(int id,double a,double t,double g,double y){return new AcademicDataset.Row(String.format(Locale.ROOT,"SYN-%04d",id),LocalDate.of(2026,3,1),LocalDate.of(2026,3,15),AcademicDataset.Split.TRAIN,a,t,g,y);}
    private static List<AcademicDataset.Row> train(){return AcademicDataset.generate(AcademicDataset.SEED).stream().filter(r->r.split()==AcademicDataset.Split.TRAIN).toList();}
    @Test void recoversExactLinearEquation(){var rows=List.of(row(1,.5,.1,8,2+3*.5-2*.1+.5*8),row(2,.8,.1,8,2+3*.8-2*.1+.5*8),row(3,.5,.2,8,2+3*.5-2*.2+.5*8),row(4,.5,.1,15,2+3*.5-2*.1+.5*15),row(5,.9,.1,13,2+3*.9-2*.1+.5*13));var l=Linear.fit(rows);assertArrayEquals(new double[]{2,3,-2,.5},l.coefficients(),1e-9);assertEquals(2+3*.7-2*.15+.5*12,l.predict(new double[]{.7,.15,12}),1e-9);}
    @Test void rejectsRankDeficiency(){var r=row(1,.5,.1,8,9);assertThrows(IllegalArgumentException.class,()->Linear.fit(List.of(r,r,r,r)));}
    @Test void predictionOnlyUsesHistoricalFeatures(){var l=Linear.fit(train());assertEquals(l.predict(row(1,.7,.1,12,0).features()),l.predict(row(1,.7,.1,12,20).features()),0);assertThrows(IllegalArgumentException.class,()->l.predict(new double[]{.7,.8,12}));}
    @Test void regressionMetricsManual(){var r=List.of(row(1,.5,.1,8,8),row(2,.5,.1,8,12));var m=regression(r,x->10);assertEquals(2,m.mae(),1e-10);assertEquals(2,m.rmse(),1e-10);assertEquals(0,m.r2(),1e-10);}
    @Test void treeSeparatesSimpleData(){var r=List.of(row(1,.5,.1,4,5),row(2,.5,.1,8,8),row(3,.5,.1,13,13),row(4,.5,.1,19,19));var t=Tree.fit(r,2,1);assertFalse(t.predict(new double[]{.5,.1,7}));assertTrue(t.predict(new double[]{.5,.1,15}));assertTrue(t.rules().contains("promedio_notas"));}
    @Test void treeStopsAtPureLeaf(){var r=List.of(row(1,.5,.1,4,5),row(2,.5,.1,8,8));var t=Tree.fit(r,3,1);assertEquals(0,t.probability(new double[]{.5,.1,15}),0);assertThrows(IllegalArgumentException.class,()->Tree.fit(r,-1,1));}
    @Test void confusionMatrixManual(){var r=List.of(row(1,.5,.1,4,5),row(2,.5,.1,14,8),row(3,.5,.1,8,13),row(4,.5,.1,19,19));var c=classification(r,x->x.grade()>=11);assertEquals(1,c.tp());assertEquals(1,c.tn());assertEquals(1,c.fp());assertEquals(1,c.fn());assertEquals(.5,c.f1(),1e-10);}
    @Test void foldsDoNotLeak(){var fs=forwardFolds(train());assertEquals(3,fs.size());for(var f:fs){assertTrue(f.train().stream().map(AcademicDataset.Row::outcome).max(LocalDate::compareTo).orElseThrow().isBefore(f.test().stream().map(AcademicDataset.Row::cutoff).min(LocalDate::compareTo).orElseThrow()));}assertThrows(IllegalArgumentException.class,()->new Fold(train(),train()));}
    @Test void deterministicFit(){var a=train();assertArrayEquals(Linear.fit(a).coefficients(),Linear.fit(a).coefficients(),0);assertEquals(Tree.fit(a,3,8).rules(),Tree.fit(a,3,8).rules());}
    @Test void fullExperiment(@TempDir Path temp)throws Exception{Path input=temp.resolve("data.csv"),out=temp.resolve("out");AcademicDataset.write(input,AcademicDataset.generate(AcademicDataset.SEED));SupervisedDemo.main(new String[]{input.toString(),out.toString()});assertEquals(121,Files.readAllLines(out.resolve("predicciones_test.csv")).size());assertEquals(13,Files.readAllLines(out.resolve("regresion.csv")).size()+Files.readAllLines(out.resolve("clasificacion.csv")).size()-1);assertTrue(Files.size(out.resolve("evaluacion_test.png"))>1000);assertTrue(Files.readString(out.resolve("resumen.txt")).contains("Profundidad seleccionada: 1"));}
}
