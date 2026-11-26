package pe.monitorcampus.ml.experiment;
import org.junit.jupiter.api.*;
import java.util.*;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;

class AcademicMlServiceTest {
    static final AcademicMlService service=new TribuoAcademicMlService();
    static final List<AcademicDataset.Row> rows=AcademicDataset.generate(AcademicDataset.SEED);
    static final List<AcademicDataset.Row> train=split(AcademicDataset.Split.TRAIN);
    static final List<AcademicDataset.Row> test=split(AcademicDataset.Split.TEST);
    static AcademicMlService.Trained trained;
    static List<AcademicDataset.Row> split(AcademicDataset.Split s){return rows.stream().filter(r->r.split()==s).toList();}
    @BeforeAll static void fit(){trained=service.train(train);}
    @Test void predictionNeedsOnlyFeatures(){var p=trained.predict(new AcademicMlService.Features(.9,.05,15));assertTrue(p.promedio_futuro()>=0&&p.promedio_futuro()<=20);assertEquals("EXPERIMENTAL",p.estado());assertTrue(Set.of("GE_11","LT_11").contains(p.clase()));assertTrue(p.cluster()>=0&&p.cluster()<2);}
    @Test void rejectInvalidFeatures(){assertThrows(IllegalArgumentException.class,()->new AcademicMlService.Features(.2,.5,15));assertThrows(IllegalArgumentException.class,()->new AcademicMlService.Features(.5,.1,Double.NaN));}
    @Test void reportBothHeldOutPartitions(){for(var s:List.of(AcademicDataset.Split.VALIDATION,AcademicDataset.Split.TEST)){var e=trained.evaluate(split(s));assertEquals(120,e.n());assertEquals(e.n(),e.tp()+e.tn()+e.fp()+e.fn());assertTrue(Double.isFinite(e.mae()));assertTrue(e.rmse()+1e-9>=e.mae());assertNotNull(e.silhouette());System.out.printf(Locale.ROOT,"I2 M7 TRIBUO %s | MAE=%.6f RMSE=%.6f R2=%s ACC=%.6f F1=%.6f SIL=%s | baseline persist MAE=%.6f ACC=%.6f%n",e.particion(),e.mae(),e.rmse(),e.r2(),e.accuracy(),e.f1(),e.silhouette(),e.mae_persistencia(),e.accuracy_persistencia());}}
    @Test void rejectTrainAsEvaluation(){assertThrows(IllegalArgumentException.class,()->trained.evaluate(train));}
    @Test void rejectMixedOrDuplicateEvaluation(){assertThrows(IllegalArgumentException.class,()->trained.evaluate(List.of(test.getFirst(),test.getFirst())));assertThrows(IllegalArgumentException.class,()->trained.evaluate(List.of(test.getFirst(),split(AcademicDataset.Split.VALIDATION).getFirst())));}
    @Test void rejectNonTrainFit(){assertThrows(IllegalArgumentException.class,()->service.train(test));}
    @Test void recommendationsRespectCourses(){var f=RecommendationDemo.fixture();var p=f.cases().get(1).profile();var rec=service.recommend(f.catalog(),p,3,ContentRecommender.Mode.R1);assertEquals(3,rec.size());for(var x:rec){assertTrue(p.enrolledCourses().contains(x.curso_id()));assertEquals(p.studentId(),x.estudiante_id());assertFalse(p.seenIds().contains(x.id()));assertFalse(x.explicacion().isBlank());}assertTrue(service.recommend(f.catalog(),new ContentRecommender.Profile(1,Set.of(),Set.of(),Set.of()),3,ContentRecommender.Mode.R1).isEmpty());}
    @Test void resultIsSerializable() throws Exception {var p=trained.predict(new AcademicMlService.Features(.8,.1,12));var b=new ByteArrayOutputStream();try(var o=new ObjectOutputStream(b)){o.writeObject(p);}try(var i=new ObjectInputStream(new ByteArrayInputStream(b.toByteArray()))){assertEquals(p,i.readObject());}}
}
