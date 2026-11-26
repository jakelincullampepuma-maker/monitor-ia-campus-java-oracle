package pe.monitorcampus.ml.experiment;

import java.util.*;

/** Experimental review flags; never a disciplinary or grading decision. */
public final class AnomalyDetector {
    private static final String[] NAMES = {"asistencia_ratio", "tardanzas_ratio", "promedio_notas"};
    private final KMeans.Scaler scaler;
    private final KMeans.Model clusters;
    private final double[] lower, upper;
    private final double threshold;
    public record Signal(boolean ruleFlag, boolean distanceFlag, double score, String ruleReason, String distanceReason) {}
    public record Case(String id, double[] features, boolean injected) {
        public Case { check(features); features = features.clone(); }
        @Override public double[] features() { return features.clone(); }
    }
    public record Metrics(int tp, int tn, int fp, int fn) {
        public double precision() { return ratio(tp,tp+fp); }
        public double recall() { return ratio(tp,tp+fn); }
        public double falsePositiveRate() { return ratio(fp,fp+tn); }
        public double f1() { return ratio(2.0*tp,2.0*tp+fp+fn); }
        private static double ratio(double a,double b) { return b==0?0:a/b; }
    }
    private AnomalyDetector(KMeans.Scaler scaler, KMeans.Model clusters, double[] lower, double[] upper,double threshold) {
        this.scaler=scaler; this.clusters=clusters; this.lower=lower.clone(); this.upper=upper.clone(); this.threshold=threshold;
    }
    public static AnomalyDetector fit(List<AcademicDataset.Row> train) {
        if(train.size()<10 || train.stream().anyMatch(r->r.split()!=AcademicDataset.Split.TRAIN))
            throw new IllegalArgumentException("Solo TRAIN, al menos 10 filas");
        double[][] x=train.stream().map(AcademicDataset.Row::features).toArray(double[][]::new);
        var scaler=KMeans.Scaler.fit(x); double[][] z=scaler.transform(x);
        // Reuse the independent Java reference of M3; K fixed from M3 validation.
        var clusters=KMeans.fit(z,2,17,300);
        double[] lo=new double[3], hi=new double[3];
        for(int j=0;j<3;j++) { final int col=j; var s=DescriptiveStatistics.summarize(Arrays.stream(x).mapToDouble(r->r[col]).toArray());
            double iqr=s.q3()-s.q1(); lo[j]=s.q1()-1.5*iqr; hi[j]=s.q3()+1.5*iqr; }
        double[] distances=Arrays.stream(z).mapToDouble(r->distance(r,clusters)).sorted().toArray();
        // Nearest-rank 95th percentile of training distances, fixed before evaluation.
        double threshold=distances[(int)Math.ceil(.95*distances.length)-1];
        return new AnomalyDetector(scaler,clusters,lo,hi,threshold);
    }
    public double threshold() { return threshold; }
    public double[] lower() { return lower.clone(); }
    public double[] upper() { return upper.clone(); }
    public Signal inspect(double[] features) {
        check(features); var reasons=new ArrayList<String>();
        for(int j=0;j<3;j++)if(features[j]<lower[j]||features[j]>upper[j])reasons.add(NAMES[j]+" fuera de banda Tukey");
        double score=distance(scaler.transform(features),clusters); boolean alert=score>threshold;
        return new Signal(!reasons.isEmpty(),alert,score,String.join("; ",reasons),alert?"Distancia al centroide supera P95 TRAIN":"Dentro del umbral TRAIN");
    }
    private static double distance(double[] z,KMeans.Model model) {
        double[] c=model.centers()[model.predict(z)]; double sum=0;
        for(int j=0;j<z.length;j++)sum+=(z[j]-c[j])*(z[j]-c[j]); return Math.sqrt(sum);
    }
    private static void check(double[] x) {
        if(x==null||x.length!=3||Arrays.stream(x).anyMatch(v->!Double.isFinite(v))||x[0]<0||x[0]>1||x[1]<0||x[1]>x[0]||x[2]<0||x[2]>20)
            throw new IllegalArgumentException("Variables academicas invalidas; revisar origen, no imputar silenciosamente");
    }
    /** Controlled challenge: no modifications to original CSV; labels denote injection only. */
    public static List<Case> challenge(List<AcademicDataset.Row> rows,AcademicDataset.Split split) {
        if(split==AcademicDataset.Split.TRAIN)throw new IllegalArgumentException("No inyectar en TRAIN");
        var subset=rows.stream().filter(r->r.split()==split).toList(); var result=new ArrayList<Case>();
        for(int i=0;i<subset.size();i++) { var row=subset.get(i); double[] x=row.features(); boolean injected=i%5==0;
            if(injected) { // Valid ranges but intentionally discordant combinations; not actual misconduct.
                x=switch((i/5)%3){case 0 -> new double[]{.20,.05,19.5}; case 1 -> new double[]{.98,.85,19}; default -> new double[]{.98,.01,1.5};};
            }
            result.add(new Case(row.studentId(),x,injected));
        }
        return List.copyOf(result);
    }
    public Metrics evaluate(List<Case> cases,boolean useDistance) {
        int tp=0,tn=0,fp=0,fn=0; for(var c:cases){var s=inspect(c.features());boolean flag=useDistance?s.distanceFlag():s.ruleFlag();
            if(c.injected()){if(flag)tp++;else fn++;}else{if(flag)fp++;else tn++;}}
        return new Metrics(tp,tn,fp,fn);
    }
}
