package pe.monitorcampus.ml.experiment;

import java.util.*;
import java.util.function.ToDoubleFunction;
import java.util.function.Predicate;
import java.time.LocalDate;

/** Experimental supervised models, with historical features only. */
public final class SupervisedModels {
    public static final double DEMO_THRESHOLD = 11.0;
    public static final String[] FEATURES = {"asistencia_ratio", "tardanzas_ratio", "promedio_notas"};
    private SupervisedModels() {}
    public static boolean positive(AcademicDataset.Row r) { return r.futureGrade() >= DEMO_THRESHOLD; }
    public static double clip(double v) { return Math.max(0, Math.min(20, v)); }
    public static double mean(List<AcademicDataset.Row> rows) { require(rows); return rows.stream().mapToDouble(AcademicDataset.Row::futureGrade).average().orElseThrow(); }
    private static void require(List<AcademicDataset.Row> rows) { if(rows == null || rows.isEmpty()) throw new IllegalArgumentException("Datos vacíos"); }
    private static void check(double[] x) {
        if(x == null || x.length != 3 || !Double.isFinite(x[0]) || !Double.isFinite(x[1]) || !Double.isFinite(x[2]) || x[0]<0 || x[0]>1 || x[1]<0 || x[1]>x[0] || x[2]<0 || x[2]>20) throw new IllegalArgumentException("Características inválidas");
    }
    /** Least squares with column scaling and Householder QR, no inverse of X'X. */
    public static final class Linear {
        private final KMeans.Scaler scaler;
        private final double[] beta;
        private Linear(KMeans.Scaler scaler, double[] beta) { this.scaler=scaler; this.beta=beta.clone(); }
        public static Linear fit(List<AcademicDataset.Row> train) {
            require(train); if(train.size()<4) throw new IllegalArgumentException("Se requieren al menos cuatro observaciones");
            double[][] raw=train.stream().map(AcademicDataset.Row::features).toArray(double[][]::new);
            var scaler=KMeans.Scaler.fit(raw); double[][] z=scaler.transform(raw);
            int n=z.length, p=4; double[][] a=new double[n][p]; double[] y=new double[n];
            for(int i=0;i<n;i++){a[i][0]=1; System.arraycopy(z[i],0,a[i],1,3); y[i]=train.get(i).futureGrade();}
            for(int j=0;j<p;j++){
                double norm=0; for(int i=j;i<n;i++)norm=Math.hypot(norm,a[i][j]);
                if(norm<1e-10) throw new IllegalArgumentException("Matriz de diseño sin rango completo");
                double[] v=new double[n-j]; for(int i=j;i<n;i++)v[i-j]=a[i][j];
                v[0]+=Math.copySign(norm,v[0]); double vn=0; for(double x:v)vn=Math.hypot(vn,x); for(int i=0;i<v.length;i++)v[i]/=vn;
                for(int k=j;k<p;k++){double dot=0;for(int i=j;i<n;i++)dot+=v[i-j]*a[i][k];for(int i=j;i<n;i++)a[i][k]-=2*v[i-j]*dot;}
                double dot=0;for(int i=j;i<n;i++)dot+=v[i-j]*y[i];for(int i=j;i<n;i++)y[i]-=2*v[i-j]*dot;
            }
            double[] b=new double[p];for(int j=p-1;j>=0;j--){double s=y[j];for(int k=j+1;k<p;k++)s-=a[j][k]*b[k];b[j]=s/a[j][j];}
            return new Linear(scaler,b);
        }
        public double raw(double[] x){check(x);double[] z=scaler.transform(x);double v=beta[0];for(int j=0;j<3;j++)v+=beta[j+1]*z[j];return v;}
        public double predict(double[] x){return clip(raw(x));}
        public double[] coefficients(){double[] b=beta.clone(), m=scaler.means(), s=scaler.scales();for(int j=0;j<3;j++){b[j+1]/=s[j];b[0]-=b[j+1]*m[j];}return b;}
    }
    /** Binary CART using weighted Gini impurity and deterministic threshold search. */
    public static final class Tree {
        private record Node(int feature,double threshold,Node left,Node right,int count,int positives) {}
        private final Node root;
        private Tree(Node root){this.root=root;}
        public static Tree fit(List<AcademicDataset.Row> train,int maxDepth,int minLeaf){require(train);if(maxDepth<0||maxDepth>12||minLeaf<1)throw new IllegalArgumentException("Parámetros del árbol inválidos");return new Tree(build(train,maxDepth,minLeaf));}
        private static double gini(int p,int n){double q=(double)p/n;return 2*q*(1-q);}
        private static Node build(List<AcademicDataset.Row> rows,int depth,int leaf){
            int n=rows.size(), pos=(int)rows.stream().filter(SupervisedModels::positive).count();
            Node stop=new Node(-1,0,null,null,n,pos); if(depth==0||pos==0||pos==n||n<2*leaf)return stop;
            int bestF=-1;double bestT=0,bestGain=1e-12;
            for(int f=0;f<3;f++){ final int col=f;var sorted=new ArrayList<>(rows);sorted.sort(Comparator.comparingDouble(r->r.features()[col]));int lp=0;
                for(int i=1;i<n;i++){if(positive(sorted.get(i-1)))lp++;double a=sorted.get(i-1).features()[f],b=sorted.get(i).features()[f];if(i<leaf||n-i<leaf||a==b)continue;
                    double gain=gini(pos,n)-(i*gini(lp,i)+(n-i)*gini(pos-lp,n-i))/n;
                    if(gain>bestGain){bestGain=gain;bestF=f;bestT=a+(b-a)/2;}
                }
            }
            if(bestF<0)return stop;List<AcademicDataset.Row> l=new ArrayList<>(),r=new ArrayList<>();for(var row:rows)(row.features()[bestF]<=bestT?l:r).add(row);
            return new Node(bestF,bestT,build(l,depth-1,leaf),build(r,depth-1,leaf),n,pos);
        }
        public double probability(double[] x){check(x);Node n=root;while(n.feature>=0)n=x[n.feature]<=n.threshold?n.left:n.right;return (double)n.positives/n.count;}
        public boolean predict(double[] x){return probability(x)>=0.5;}
        public String rules(){StringBuilder s=new StringBuilder();describe(root,"",s);return s.toString();}
        private static void describe(Node n,String pad,StringBuilder s){if(n.feature<0){s.append(pad).append(String.format(Locale.ROOT,"Hoja: n=%d; positivos=%d; frecuencia=%.4f%n",n.count,n.positives,(double)n.positives/n.count));return;}s.append(pad).append(String.format(Locale.ROOT,"Si %s <= %.6f%n",FEATURES[n.feature],n.threshold));describe(n.left,pad+"  ",s);s.append(pad).append("Si no:\n");describe(n.right,pad+"  ",s);}
    }
    public record RegressionMetrics(int n,double mae,double rmse,double r2) {}
    public static RegressionMetrics regression(List<AcademicDataset.Row> rows, ToDoubleFunction<AcademicDataset.Row> pred){require(rows);double m=mean(rows),ae=0,se=0,ss=0;for(var r:rows){double e=r.futureGrade()-pred.applyAsDouble(r);if(!Double.isFinite(e))throw new IllegalArgumentException("Predicción inválida");ae+=Math.abs(e);se+=e*e;ss+=Math.pow(r.futureGrade()-m,2);}return new RegressionMetrics(rows.size(),ae/rows.size(),Math.sqrt(se/rows.size()),ss==0?Double.NaN:1-se/ss);}
    public record ClassificationMetrics(int n,int tp,int tn,int fp,int fn,double accuracy,double precision,double recall,double f1) {}
    public static ClassificationMetrics classification(List<AcademicDataset.Row> rows, Predicate<AcademicDataset.Row> pred){require(rows);int tp=0,tn=0,fp=0,fn=0;for(var r:rows){boolean a=positive(r),b=pred.test(r);if(a&&b)tp++;else if(!a&&!b)tn++;else if(b)fp++;else fn++;}double p=ratio(tp,tp+fp),rec=ratio(tp,tp+fn);return new ClassificationMetrics(rows.size(),tp,tn,fp,fn,ratio(tp+tn,rows.size()),p,rec,p+rec==0?0:2*p*rec/(p+rec));}
    private static double ratio(int a,int b){return b==0?0:(double)a/b;}
    public record Fold(List<AcademicDataset.Row> train,List<AcademicDataset.Row> test) {public Fold{train=List.copyOf(train);test=List.copyOf(test);require(train);require(test);LocalDate max=train.stream().map(AcademicDataset.Row::outcome).max(LocalDate::compareTo).orElseThrow();LocalDate min=test.stream().map(AcademicDataset.Row::cutoff).min(LocalDate::compareTo).orElseThrow();if(!max.isBefore(min))throw new IllegalArgumentException("Fuga temporal en fold");}}
    /** Expanding history, with a gap for labels not yet observed. Only original TRAIN rows. */
    public static List<Fold> forwardFolds(List<AcademicDataset.Row> train){require(train);if(train.stream().anyMatch(r->r.split()!=AcademicDataset.Split.TRAIN))throw new IllegalArgumentException("CV solo en TRAIN");LocalDate first=train.stream().map(AcademicDataset.Row::cutoff).min(LocalDate::compareTo).orElseThrow(),last=train.stream().map(AcademicDataset.Row::cutoff).max(LocalDate::compareTo).orElseThrow();List<Fold> folds=new ArrayList<>();for(int offset:new int[]{19,23,27}){LocalDate start=first.plusDays(offset),end=start.plusDays(4);if(start.isAfter(last))continue;var tr=train.stream().filter(r->r.outcome().isBefore(start)).toList();var te=train.stream().filter(r->!r.cutoff().isBefore(start)&&r.cutoff().isBefore(end)).toList();folds.add(new Fold(tr,te));}if(folds.isEmpty())throw new IllegalArgumentException("No hay ventanas temporales suficientes");return List.copyOf(folds);}
}
