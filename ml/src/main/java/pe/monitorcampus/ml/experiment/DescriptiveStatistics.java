package pe.monitorcampus.ml.experiment;

import java.util.Arrays;

/** Summary with sample variance, linear interpolation quantiles and Tukey fences. */
public final class DescriptiveStatistics {
    public record Summary(int count, double min, double max, double mean, double median, double q1,
                          double q3, double variance, double standardDeviation, double cvPercent, int outliers) { }
    private DescriptiveStatistics() { }
    public static Summary summarize(double[] data) {
        double[] x = data.clone();
        if (x.length < 2 || Arrays.stream(x).anyMatch(v -> !Double.isFinite(v)))
            throw new IllegalArgumentException("Se requieren al menos dos valores finitos");
        Arrays.sort(x);
        double mean = Arrays.stream(x).average().orElseThrow();
        double variance = Arrays.stream(x).map(v -> (v - mean)*(v - mean)).sum() / (x.length - 1);
        double sd = Math.sqrt(variance), q1 = quantile(x, .25), q3 = quantile(x, .75), iqr = q3 - q1;
        int outliers = (int) Arrays.stream(x).filter(v -> v < q1 - 1.5*iqr || v > q3 + 1.5*iqr).count();
        return new Summary(x.length, x[0], x[x.length-1], mean, quantile(x,.5), q1, q3, variance, sd,
                mean == 0 ? Double.NaN : 100*sd/Math.abs(mean), outliers);
    }
    private static double quantile(double[] sorted, double p) {
        double position = p*(sorted.length-1);
        int low = (int) Math.floor(position), high = (int) Math.ceil(position);
        return sorted[low] + (position-low)*(sorted[high]-sorted[low]);
    }
    /** Equally spaced bins; final bin includes upper edge. Reject out-of-range values. */
    public static int[] histogram(double[] values, double lower, double upper, int bins) {
        if (bins < 1 || !Double.isFinite(lower) || !Double.isFinite(upper) || lower >= upper)
            throw new IllegalArgumentException("Intervalos inválidos");
        int[] counts = new int[bins];
        for (double v : values) {
            if (!Double.isFinite(v) || v < lower || v > upper) throw new IllegalArgumentException("Valor fuera del rango");
            counts[Math.min(bins-1,(int)((v-lower)/(upper-lower)*bins))]++;
        }
        return counts;
    }
}
