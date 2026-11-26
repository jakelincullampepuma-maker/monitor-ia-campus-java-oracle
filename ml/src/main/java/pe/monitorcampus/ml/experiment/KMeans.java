package pe.monitorcampus.ml.experiment;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Random;

/** Deterministic Euclidean K-means with k-means++ initialization, in pure Java. */
public final class KMeans {
    private KMeans() { }
    public static final class Scaler {
        private final double[] mean, scale;
        private Scaler(double[] mean, double[] scale) { this.mean = mean; this.scale = scale; }
        public static Scaler fit(double[][] train) {
            int d = validate(train);
            double[] mean = new double[d], scale = new double[d];
            for (double[] row : train) for (int j = 0; j < d; j++) mean[j] += row[j] / train.length;
            for (double[] row : train) for (int j = 0; j < d; j++) scale[j] += Math.pow(row[j]-mean[j], 2) / train.length;
            for (int j = 0; j < d; j++) {
                boolean constant = true;
                for (double[] row : train) if (row[j] != train[0][j]) { constant = false; break; }
                if (constant) { mean[j] = train[0][j]; scale[j] = 1; }
                else scale[j] = Math.sqrt(scale[j]);
            }
            return new Scaler(mean, scale);
        }
        public double[] transform(double[] row) { check(row, mean.length); double[] z = new double[row.length]; for (int j=0;j<z.length;j++) z[j]=(row[j]-mean[j])/scale[j]; return z; }
        public double[][] transform(double[][] rows) { return Arrays.stream(rows).map(this::transform).toArray(double[][]::new); }
        public double[] inverse(double[] z) { check(z, mean.length); double[] x=new double[z.length]; for(int j=0;j<x.length;j++) x[j]=z[j]*scale[j]+mean[j]; return x; }
        public double[] means() { return mean.clone(); }
        public double[] scales() { return scale.clone(); }
    }
    public static final class Model {
        private final double[][] centers;
        private final double inertia;
        private final int iterations;
        private Model(double[][] centers,double inertia,int iterations) { this.centers=copy(centers);this.inertia=inertia;this.iterations=iterations; }
        public int predict(double[] row) { check(row,centers[0].length); return closest(row,centers); }
        public int[] predict(double[][] rows) { return Arrays.stream(rows).mapToInt(this::predict).toArray(); }
        public double[][] centers() { return copy(centers); }
        public double inertia() { return inertia; }
        public int iterations() { return iterations; }
    }
    public static Model fit(double[][] train,int k,long seed,int maxIterations) {
        int d=validate(train);
        if(k<2 || k>train.length || maxIterations<1) throw new IllegalArgumentException("k/iteraciones inválidos");
        Random rng=new Random(seed);
        double[][] c=new double[k][];
        c[0]=train[rng.nextInt(train.length)].clone();
        for(int j=1;j<k;j++) {
            double[] weights=new double[train.length]; double total=0;
            for(int i=0;i<train.length;i++) { double best=Double.POSITIVE_INFINITY;for(int p=0;p<j;p++) best=Math.min(best,squared(train[i],c[p]));weights[i]=best;total+=best; }
            if(!(total>0)) throw new IllegalArgumentException("Menos puntos distintos que k");
            double draw=rng.nextDouble()*total; int chosen=-1;
            for(int i=0;i<weights.length;i++) {if(weights[i]>0){chosen=i;draw-=weights[i];if(draw<0)break;}}
            c[j]=train[chosen].clone();
        }
        int[] previous=null;
        for(int iter=1;iter<=maxIterations;iter++) {
            int[] labels=assign(train,c); int[] counts=new int[k];double[][] next=new double[k][d];
            for(int i=0;i<train.length;i++){counts[labels[i]]++;for(int j=0;j<d;j++) next[labels[i]][j]+=train[i][j];}
            boolean empty=false; boolean[] used=new boolean[train.length];
            for(int p=0;p<k;p++) if(counts[p]>0){for(int j=0;j<d;j++)next[p][j]/=counts[p];}else{
                empty=true;int far=-1;double best=-1;
                for(int i=0;i<train.length;i++)if(!used[i] && counts[labels[i]]>1){double dist=squared(train[i],c[labels[i]]);if(dist>best){best=dist;far=i;}}
                if(far<0) throw new IllegalStateException("No se pudo recuperar un grupo vacío");
                used[far]=true;next[p]=train[far].clone();
            }
            c=next;
            if(!empty && Arrays.equals(previous,labels)) {
                double sse=0; for(int i=0;i<train.length;i++)sse+=squared(train[i],c[labels[i]]);
                return new Model(c,sse,iter);
            }
            previous=labels;
        }
        throw new IllegalStateException("K-means no convergió dentro del límite");
    }
    /** Silhouette using Euclidean distances within the supplied evaluation partition. Singleton score = 0. */
    public static double silhouette(double[][] points,int[] labels,int k) {
        validate(points);if(labels.length!=points.length || k<2)throw new IllegalArgumentException("Etiquetas inválidas");
        int[] counts=new int[k]; for(int label:labels){if(label<0||label>=k)throw new IllegalArgumentException("Etiqueta inválida");counts[label]++;}
        if(Arrays.stream(counts).filter(n->n>0).count()<2) return Double.NaN;
        double score=0;
        for(int i=0;i<points.length;i++) {
            int own=labels[i];if(counts[own]==1)continue;double[] sums=new double[k];
            for(int j=0;j<points.length;j++)if(i!=j)sums[labels[j]]+=Math.sqrt(squared(points[i],points[j]));
            double a=sums[own]/(counts[own]-1), b=Double.POSITIVE_INFINITY;
            for(int p=0;p<k;p++)if(p!=own && counts[p]>0)b=Math.min(b,sums[p]/counts[p]);
            if(Math.max(a,b)>0)score+=(b-a)/Math.max(a,b);
        }
        return score/points.length;
    }
    /** Adjusted Rand index: stability unaffected by arbitrary permutations of cluster IDs. */
    public static double adjustedRand(int[] a,int[] b){
        if(a.length!=b.length||a.length<2)throw new IllegalArgumentException("Particiones incompatibles");
        var rows=new HashMap<Integer,Long>();var cols=new HashMap<Integer,Long>();var cells=new HashMap<Long,Long>();
        for(int i=0;i<a.length;i++){rows.merge(a[i],1L,Long::sum);cols.merge(b[i],1L,Long::sum);long key=((long)a[i]<<32)|(b[i]&0xffffffffL);cells.merge(key,1L,Long::sum);}
        double r=rows.values().stream().mapToDouble(KMeans::pairs).sum(),c=cols.values().stream().mapToDouble(KMeans::pairs).sum(),v=cells.values().stream().mapToDouble(KMeans::pairs).sum();
        double expected=r*c/pairs(a.length), denom=(r+c)/2-expected;
        return Math.abs(denom)<1e-12?1:(v-expected)/denom;
    }
    private static double pairs(long n){return n*(n-1.0)/2;}
    private static int[] assign(double[][] x,double[][] c){return Arrays.stream(x).mapToInt(row->closest(row,c)).toArray();}
    private static int closest(double[] x,double[][] c){int best=0;double dist=squared(x,c[0]);for(int i=1;i<c.length;i++){double q=squared(x,c[i]);if(q<dist){dist=q;best=i;}}return best;}
    private static double squared(double[] a,double[] b){double sum=0;for(int j=0;j<a.length;j++){double v=a[j]-b[j];sum+=v*v;}return sum;}
    private static int validate(double[][] x){if(x==null||x.length==0||x[0]==null||x[0].length==0)throw new IllegalArgumentException("Datos vacíos");int d=x[0].length;for(double[] row:x)check(row,d);return d;}
    private static void check(double[] row,int d){if(row==null||row.length!=d)throw new IllegalArgumentException("Dimensión inválida");for(double v:row)if(!Double.isFinite(v))throw new IllegalArgumentException("Dato no finito");}
    private static double[][] copy(double[][] x){return Arrays.stream(x).map(double[]::clone).toArray(double[][]::new);}
}
