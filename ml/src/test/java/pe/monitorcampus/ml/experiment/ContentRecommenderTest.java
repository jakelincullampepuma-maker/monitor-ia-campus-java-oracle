package pe.monitorcampus.ml.experiment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.util.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
import static pe.monitorcampus.ml.experiment.ContentRecommender.*;

class ContentRecommenderTest {
    final List<Resource> catalog=List.of(new Resource(1,1,"Java",Set.of("java"),.2),new Resource(2,1,"SQL",Set.of("sql"),.9),new Resource(3,2,"Other Java",Set.of("java"),1),new Resource(4,1,"Java 2",Set.of("java"),.5));
    final Profile profile=new Profile(1,Set.of(1L),Set.of("java"),Set.of(4L));
    @Test void cosineKnownValues() { assertEquals(1,cosine(Map.of("java",2.0),Set.of("java")),1e-12); assertEquals(0,cosine(Map.of("java",2.0),Set.of("sql")),1e-12); assertEquals(1/Math.sqrt(2),cosine(Map.of("java",1.0,"sql",1.0),Set.of("java")),1e-12); }
    @Test void filtersEnrollmentAndSeen() { var results=recommend(catalog,profile,10,Mode.R1); assertEquals(List.of(1L,2L),results.stream().map(x->x.recommendation().id()).toList()); assertTrue(results.stream().allMatch(x->x.recommendation().curso_id()==1)); }
    @Test void personalizedRankingAndReason() { var top=recommend(catalog,profile,1,Mode.R1).getFirst(); assertEquals(1L,top.recommendation().id()); assertEquals("EXPERIMENTAL",top.recommendation().origen()); assertTrue(top.recommendation().explicacion().contains("java")); }
    @Test void baselineAndColdStart() { var cold=new Profile(2,Set.of(1L),Set.of(),Set.of()); assertEquals(recommend(catalog,cold,3,Mode.R0),recommend(catalog,cold,3,Mode.R1)); assertEquals(2L,recommend(catalog,cold,1,Mode.R1).getFirst().recommendation().id()); }
    @Test void historyPersonalizesWithoutPreferences() { var p=new Profile(3,Set.of(1L),Set.of(),Set.of(4L)); assertEquals(1L,recommend(catalog,p,1,Mode.R1).getFirst().recommendation().id()); }
    @Test void precisionRecallAndShortList() { var list=recommend(catalog,profile,3,Mode.R1); var m=evaluate(list,Set.of(1L,9L),3); assertEquals(1.0/3,m.precisionAtK(),1e-12); assertEquals(.5,m.recallAtK(),1e-12); }
    @Test void invalidInputsAndEmptyEnrollment() { assertThrows(IllegalArgumentException.class,()->recommend(catalog,profile,0,Mode.R1)); assertThrows(IllegalArgumentException.class,()->recommend(List.of(catalog.getFirst(),catalog.getFirst()),profile,1,Mode.R0)); assertTrue(recommend(catalog,new Profile(5,Set.of(),Set.of(),Set.of()),2,Mode.R1).isEmpty()); }
    @Test void reproducibleExperiment(@TempDir Path temp) throws Exception { var f=RecommendationDemo.fixture(); assertEquals(90,f.cases().size()); assertEquals(f,RecommendationDemo.fixture()); assertTrue(f.cases().stream().noneMatch(c->c.futureRelevant().stream().anyMatch(c.profile().seenIds()::contains))); RecommendationDemo.run(temp); assertTrue(Files.readString(temp.resolve("recommendation_metrics.csv")).contains("R1,ALL,90,3,0.500000,0.500000")); assertEquals(541,Files.readAllLines(temp.resolve("recommendation_rankings.csv")).size()); }
}
