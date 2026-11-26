package pe.monitorcampus.ml.experiment;

import java.nio.file.*;
import java.util.Locale;

/** Offline synthetic evaluation with explicit human-review flags. */
public final class AnomalyDemo {
    private AnomalyDemo() {}
    public static void main(String[] args) throws Exception {
        Path data=Path.of(args.length>0?args[0]:"datasets/synthetic/i2-academic-v1.csv");
        Path out=Path.of(args.length>1?args[1]:"ml/target/i2/m5"); Files.createDirectories(out);
        var rows=AcademicDataset.read(data); var detector=AnomalyDetector.fit(rows.stream().filter(r->r.split()==AcademicDataset.Split.TRAIN).toList());
        StringBuilder metrics=new StringBuilder("particion,modelo,tp,tn,fp,fn,precision,recall,fpr,f1\n");
        StringBuilder review=new StringBuilder("particion,id,asistencia,tardanzas,nota_actual,inyectada,regla,distancia,puntuacion,estado,motivo_regla,motivo_distancia\n");
        for(var split:new AcademicDataset.Split[]{AcademicDataset.Split.VALIDATION,AcademicDataset.Split.TEST}) {
            var cases=AnomalyDetector.challenge(rows,split);
            for(boolean candidate:new boolean[]{false,true}) {var m=detector.evaluate(cases,candidate);
                metrics.append(String.format(Locale.ROOT,"%s,%s,%d,%d,%d,%d,%.6f,%.6f,%.6f,%.6f%n",split,candidate?"centroide_p95":"tukey",m.tp(),m.tn(),m.fp(),m.fn(),m.precision(),m.recall(),m.falsePositiveRate(),m.f1()));}
            for(var c:cases){var x=c.features();var s=detector.inspect(x);review.append(String.format(Locale.ROOT,"%s,%s,%.4f,%.4f,%.4f,%b,%b,%b,%.6f,%s,%s,%s%n",split,c.id(),x[0],x[1],x[2],c.injected(),s.ruleFlag(),s.distanceFlag(),s.score(),s.ruleFlag()||s.distanceFlag()?"REVISION_HUMANA":"SIN_ALERTA",s.ruleReason(),s.distanceReason()));}
        }
        StringBuilder bands=new StringBuilder("variable,limite_inferior,limite_superior\n"); String[] names={"asistencia_ratio","tardanzas_ratio","promedio_notas"};
        for(int i=0;i<3;i++)bands.append(String.format(Locale.ROOT,"%s,%.8f,%.8f%n",names[i],detector.lower()[i],detector.upper()[i]));
        Files.writeString(out.resolve("bandas_train.csv"),bands);Files.writeString(out.resolve("metricas_anomalias.csv"),metrics);Files.writeString(out.resolve("revision_sintetica.csv"),review);
        String report=String.format(Locale.ROOT,"I2 | M5 | SIMULACION SINTETICA%nUmbral distancia P95 TRAIN: %.8f%n%s%nAlertas orientativas: revision docente, nunca sancion.%n",detector.threshold(),metrics);
        Files.writeString(out.resolve("resumen.txt"),report);System.out.println(report);
    }
}
