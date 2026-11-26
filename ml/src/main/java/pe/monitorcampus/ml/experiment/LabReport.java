package pe.monitorcampus.ml.experiment;

import java.awt.Color;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
import org.knowm.xchart.*;
import org.knowm.xchart.style.markers.SeriesMarkers;
import org.knowm.xchart.XYSeries.XYSeriesRenderStyle;

/** Local experimental report. All scores are recomputed, never hard-coded. */
public final class LabReport {
    private LabReport() {}
    public record Report(AcademicMlService service, AcademicMlService.Trained trained,
                         AcademicMlService.Evaluation validation, AcademicMlService.Evaluation test,
                         List<AcademicDataset.Row> testRows, List<AcademicMlService.Prediction> predictions,
                         double r0Precision, double r1Precision, double r0Recall, double r1Recall) {}
    public static Report compute() {
        var rows = AcademicDataset.generate(AcademicDataset.SEED);
        var service = new TribuoAcademicMlService();
        var trained = service.train(part(rows, AcademicDataset.Split.TRAIN));
        var val = trained.evaluate(part(rows, AcademicDataset.Split.VALIDATION));
        var testRows = part(rows, AcademicDataset.Split.TEST);
        var predictions = testRows.stream().map(r -> trained.predict(new AcademicMlService.Features(r.attendance(),r.lateness(),r.grade()))).toList();
        var f = RecommendationDemo.fixture();
        double[] p = new double[2], r = new double[2];
        for (var mode : ContentRecommender.Mode.values()) for (var c : f.cases()) {
            var ranked = ContentRecommender.recommend(f.catalog(),c.profile(),3,mode);
            var m = ContentRecommender.evaluate(ranked,c.futureRelevant(),3);
            p[mode.ordinal()] += m.precisionAtK()/f.cases().size();
            r[mode.ordinal()] += m.recallAtK()/f.cases().size();
        }
        return new Report(service,trained,val,trained.evaluate(testRows),testRows,predictions,p[0],p[1],r[0],r[1]);
    }
    private static List<AcademicDataset.Row> part(List<AcademicDataset.Row> rows, AcademicDataset.Split s) {
        return rows.stream().filter(r -> r.split()==s).toList();
    }
    private static CategoryChart category(String title,String y) {
        var c = new CategoryChartBuilder().width(900).height(480).title(title).xAxisTitle("Modelo").yAxisTitle(y).build();
        c.getStyler().setLegendVisible(false);
        c.getStyler().setSeriesColors(new Color[]{new Color(37,99,235),new Color(13,148,136)});
        return c;
    }
    public static CategoryChart errors(Report r) {
        var c=category("Regresión · TEST sintético · menor es mejor","MAE (puntos)");
        c.addSeries("MAE",List.of("Media TRAIN","Persistencia","Tribuo SGD"),List.of(r.test().mae_media(),r.test().mae_persistencia(),r.test().mae()));
        return c;
    }
    public static CategoryChart accuracy(Report r) {
        var c=category("Clasificación · TEST sintético","Exactitud (%)");
        c.getStyler().setYAxisMin(0.0); c.getStyler().setYAxisMax(100.0);
        c.addSeries("Accuracy",List.of("Persistencia","Tribuo CART"),List.of(100*r.test().accuracy_persistencia(),100*r.test().accuracy()));
        return c;
    }
    public static CategoryChart recommendations(Report r) {
        var c=category("Recomendaciones · 90 perfiles sintéticos","Precision@3 / Recall@3 (%)");
        c.getStyler().setLegendVisible(true); c.getStyler().setYAxisMin(0.0); c.getStyler().setYAxisMax(100.0);
        c.addSeries("Precision@3",List.of("R0 reglas","R1 coseno"),List.of(100*r.r0Precision(),100*r.r1Precision()));
        c.addSeries("Recall@3",List.of("R0 reglas","R1 coseno"),List.of(100*r.r0Recall(),100*r.r1Recall()));
        return c;
    }
    public static XYChart actualPredicted(Report r) {
        var c=new XYChartBuilder().width(900).height(480).title("Tribuo SGD · TEST sintético").xAxisTitle("Nota futura simulada").yAxisTitle("Nota predicha").build();
        c.getStyler().setDefaultSeriesRenderStyle(XYSeriesRenderStyle.Scatter);
        c.getStyler().setXAxisMin(0.0); c.getStyler().setXAxisMax(20.0); c.getStyler().setYAxisMin(0.0); c.getStyler().setYAxisMax(20.0);
        c.addSeries("Predicciones",r.testRows().stream().map(AcademicDataset.Row::futureGrade).toList(),r.predictions().stream().map(AcademicMlService.Prediction::promedio_futuro).toList());
        var line=c.addSeries("Predicción ideal",List.of(0,20),List.of(0,20)); line.setXYSeriesRenderStyle(XYSeriesRenderStyle.Line); line.setMarker(SeriesMarkers.NONE);
        return c;
    }
    public static XYChart clusters(Report r) {
        var c=new XYChartBuilder().width(900).height(480).title("Tribuo K-Means · TEST sintético").xAxisTitle("Asistencia (%)").yAxisTitle("Promedio histórico").build();
        c.getStyler().setDefaultSeriesRenderStyle(XYSeriesRenderStyle.Scatter);
        for(int k=0;k<2;k++) {
            var x=new ArrayList<Double>();var y=new ArrayList<Double>();
            for(int i=0;i<r.testRows().size();i++) if(r.predictions().get(i).cluster()==k){x.add(100*r.testRows().get(i).attendance());y.add(r.testRows().get(i).grade());}
            if(!x.isEmpty()) c.addSeries("Grupo "+k,x,y);
        }
        return c;
    }
    public static void export(Report r, Path dir) throws IOException {
        Files.createDirectories(dir);
        var format=BitmapEncoder.BitmapFormat.PNG;
        BitmapEncoder.saveBitmap(errors(r),dir.resolve("01-mae").toString(),format);
        BitmapEncoder.saveBitmap(accuracy(r),dir.resolve("02-accuracy").toString(),format);
        BitmapEncoder.saveBitmap(actualPredicted(r),dir.resolve("03-regresion").toString(),format);
        BitmapEncoder.saveBitmap(clusters(r),dir.resolve("04-clusters").toString(),format);
        BitmapEncoder.saveBitmap(recommendations(r),dir.resolve("05-recomendaciones").toString(),format);
        Files.writeString(dir.resolve("metricas-tribuo.csv"),"particion,n,mae,rmse,r2,mae_media,mae_persistencia,accuracy,f1,silhouette,accuracy_persistencia\n"+csv(r.validation())+csv(r.test()));
    }
    private static String csv(AcademicMlService.Evaluation e){return String.join(",",e.particion(),""+e.n(),""+e.mae(),""+e.rmse(),""+e.r2(),""+e.mae_media(),""+e.mae_persistencia(),""+e.accuracy(),""+e.f1(),""+e.silhouette(),""+e.accuracy_persistencia())+"\n";}
    public static void main(String[] args) throws IOException {var out=Path.of(args.length==0?"ml/target/i2/lab":args[0]);export(compute(),out);System.out.println("I2 XChart | 5 PNG + CSV | "+out.toAbsolutePath());}
}
