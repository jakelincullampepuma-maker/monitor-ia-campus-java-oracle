package pe.monitorcampus.ml.experiment;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import static pe.monitorcampus.ml.experiment.ContentRecommender.*;

/** Protocolo offline sintético: catálogo e historial anterior, relevancia posterior reservada. */
public final class RecommendationDemo {
    public static final int K = 3;
    public record Case(Profile profile, Set<Long> futureRelevant) { }
    public record Fixture(List<Resource> catalog, List<Case> cases) { }
    public static Fixture fixture() {
        var random = new Random(20261125L);
        String[][] themes = {{"java", "objetos", "colecciones", "pruebas"}, {"estadistica", "regresion", "clustering", "metricas"}, {"sql", "joins", "transacciones", "normalizacion"}};
        var catalog = new ArrayList<Resource>(); var cases = new ArrayList<Case>();
        for (int c = 0; c < themes.length; c++) for (int t = 0; t < themes[c].length; t++) for (int j = 0; j < 5; j++) {
            long id = (c+1)*100L + t*5L + j+1;
            catalog.add(new Resource(id,c+1,"Material de " + themes[c][t] + " " + (j+1),Set.of(themes[c][t],"curso-"+(c+1)),random.nextDouble()));
        }
        for (int i=0;i<90;i++) {
            int c=i%3, topic=random.nextInt(4); long base=(c+1)*100L+topic*5L;
            boolean cold = i%10==0;
            Set<String> preferences=cold?Set.of():Set.of(themes[c][topic]);
            Set<Long> seen=cold?Set.of():Set.of(base+1);
            // Interés futuro sintético: dos recursos del tema latente y uno de otro tema.
            // No se entregan estas etiquetas al recomendador.
            var relevant = Set.of(base+2,base+3,(c+1)*100L+((topic+1)%4)*5L+4);
            cases.add(new Case(new Profile(i+1,Set.of((long)c+1),preferences,seen),relevant));
        }
        return new Fixture(List.copyOf(catalog),List.copyOf(cases));
    }
    public static void run(Path out) throws IOException {
        Files.createDirectories(out); var f=fixture();
        var metrics=new StringBuilder("mode,segment,n,k,precision_at_k,recall_at_k\n");
        var predictions=new StringBuilder("student_id,mode,rank,resource_id,course_id,score,relevant\n");
        for(Mode mode:Mode.values()) {
            double[] p=new double[3],r=new double[3]; int[] n=new int[3];
            for(Case c:f.cases()) {
                var ranked=recommend(f.catalog(),c.profile(),K,mode); var m=evaluate(ranked,c.futureRelevant(),K);
                int group=c.profile().seenIds().isEmpty()?2:1;
                for(int g:new int[]{0,group}) {p[g]+=m.precisionAtK();r[g]+=m.recallAtK();n[g]++;}
                for(int j=0;j<ranked.size();j++) {var x=ranked.get(j); var rec=x.recommendation(); predictions.append(String.format(Locale.ROOT,"%d,%s,%d,%d,%d,%.8f,%s%n",c.profile().studentId(),mode,j+1,rec.id(),rec.curso_id(),x.score(),c.futureRelevant().contains(rec.id())));}
            }
            String[] names={"ALL","WARM","COLD"};
            for(int g=0;g<3;g++) metrics.append(String.format(Locale.ROOT,"%s,%s,%d,%d,%.6f,%.6f%n",mode,names[g],n[g],K,p[g]/n[g],r[g]/n[g]));
        }
        Files.writeString(out.resolve("recommendation_metrics.csv"),metrics,StandardCharsets.UTF_8);
        Files.writeString(out.resolve("recommendation_rankings.csv"),predictions,StandardCharsets.UTF_8);
        System.out.println("I2 | M6 | DATOS SINTETICOS\n"+metrics);
        var example=f.cases().get(1).profile();
        for(var x:recommend(f.catalog(),example,K,Mode.R1)) System.out.println(x.recommendation().titulo()+" | "+x.recommendation().explicacion());
    }
    public static void main(String[] args) throws IOException {run(Path.of(args.length>0?args[0]:"ml/target/i2/recommendations"));}
    private RecommendationDemo() { }
}
