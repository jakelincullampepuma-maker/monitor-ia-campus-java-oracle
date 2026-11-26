package pe.monitorcampus.ml.experiment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** CLI demo; no Oracle, network, UI or new Maven dependencies. */
public final class DatasetDemo {
    private DatasetDemo() { }
    public static void main(String[] args) throws Exception {
        Path dataset = Path.of(args.length == 0 ? "datasets/synthetic/i2-academic-v1.csv" : args[0]);
        Path output = Path.of(args.length < 2 ? "ml/target/i2" : args[1]);
        var generated = AcademicDataset.generate(AcademicDataset.SEED);
        AcademicDataset.write(dataset, generated);
        var rows = AcademicDataset.read(dataset);
        if (!rows.equals(generated)) throw new IllegalStateException("CSV round-trip failed");
        Files.createDirectories(output);
        var train = rows.stream().filter(r -> r.split() == AcademicDataset.Split.TRAIN).toList();
        StringBuilder report = new StringBuilder("variable,n,min,max,media,mediana,q1,q3,varianza_muestral,desviacion,cv_pct,outliers_tukey\n");
        StringBuilder hist = new StringBuilder("variable,desde,hasta,frecuencia\n");
        summarize(train, "asistencia_ratio", AcademicDataset.Row::attendance, 1, report, hist);
        summarize(train, "tardanzas_ratio", AcademicDataset.Row::lateness, 1, report, hist);
        summarize(train, "promedio_notas", AcademicDataset.Row::grade, 20, report, hist);
        Files.writeString(output.resolve("estadistica_train.csv"), report);
        Files.writeString(output.resolve("histogramas_train.csv"), hist);
        System.out.println("I2 | M1-M2 | DATOS SINTETICOS | Semilla: " + AcademicDataset.SEED);
        for (var split : AcademicDataset.Split.values()) System.out.println(split + ": " + rows.stream().filter(r -> r.split() == split).count());
        System.out.println(report);
        System.out.println("CSV y estadisticas generados: " + dataset + " | " + output);
    }
    private static void summarize(List<AcademicDataset.Row> rows, String name, ToDoubleFunction<AcademicDataset.Row> getter,
                                  double upper, StringBuilder report, StringBuilder hist) {
        double[] data = rows.stream().mapToDouble(getter).toArray();
        var s = DescriptiveStatistics.summarize(data);
        report.append(String.format(Locale.ROOT,"%s,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%d%n",
                name,s.count(),s.min(),s.max(),s.mean(),s.median(),s.q1(),s.q3(),s.variance(),s.standardDeviation(),s.cvPercent(),s.outliers()));
        int[] counts = DescriptiveStatistics.histogram(data,0,upper,10);
        for (int i = 0; i < counts.length; i++) hist.append(String.format(Locale.ROOT,"%s,%.4f,%.4f,%d%n",name,i*upper/10,(i+1)*upper/10,counts[i]));
    }
}
