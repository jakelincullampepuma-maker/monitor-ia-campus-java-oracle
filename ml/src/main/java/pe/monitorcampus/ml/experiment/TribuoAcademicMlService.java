package pe.monitorcampus.ml.experiment;

import java.time.LocalDate;
import java.util.*;

/** Explicit offline training; no startup hooks, JDBC or automatic model activation. */
public final class TribuoAcademicMlService implements AcademicMlService {
    @Override public Trained train(List<AcademicDataset.Row> input) {
        var rows = List.copyOf(input);
        if (rows.size()<10 || rows.stream().anyMatch(r -> r.split()!=AcademicDataset.Split.TRAIN))
            throw new IllegalArgumentException("Entrenamiento requiere al menos 10 filas TRAIN");
        var ids = new HashSet<String>();
        for(var r:rows) if(!ids.add(r.studentId())) throw new IllegalArgumentException("ID TRAIN duplicado");
        var cutoff=rows.stream().map(AcademicDataset.Row::outcome).max(LocalDate::compareTo).orElseThrow();
        double mean=rows.stream().mapToDouble(AcademicDataset.Row::futureGrade).average().orElseThrow();
        return new Fitted(TribuoModels.trainClustering(rows,2), TribuoModels.trainRegression(rows),
            TribuoModels.trainTree(rows,1), AnomalyDetector.fit(rows), Set.copyOf(ids),cutoff,mean);
    }
    @Override public List<Recommendation> recommend(List<ContentRecommender.Resource> catalog,
            ContentRecommender.Profile profile,int topN,ContentRecommender.Mode mode) {
        if(topN<1 || topN>100) throw new IllegalArgumentException("Top-N entre 1 y 100");
        return ContentRecommender.recommend(List.copyOf(catalog),profile,topN,mode).stream().map(r -> {
            var x=r.recommendation(); return new Recommendation(x.id(),x.curso_id(),x.estudiante_id(),x.titulo(),x.explicacion(),x.origen(),x.recurso_uri(),x.modelo_version());
        }).toList();
    }
    private record Fitted(TribuoModels.Clustering clustering, TribuoModels.Regression regression,
            TribuoModels.Classification tree, AnomalyDetector anomaly, Set<String> trainIds,
            LocalDate trainingOutcomeEnd, double mean) implements Trained {
        @Override public Prediction predict(Features features) {
            var x=Objects.requireNonNull(features).vector(); var a=anomaly.inspect(x);
            return new Prediction(VERSION,"EXPERIMENTAL",regression.predict(x),tree.predict(x),clustering.predict(x),
                a.distanceFlag()||a.ruleFlag(),a.score(),"Estimacion orientativa; sin decision academica automatica. "+a.ruleReason()+" "+a.distanceReason());
        }
        @Override public Evaluation evaluate(List<AcademicDataset.Row> input) {
            var rows=List.copyOf(input); if(rows.size()<2)throw new IllegalArgumentException("Al menos dos filas de evaluacion");
            var split=rows.getFirst().split(); var ids=new HashSet<String>();
            for(var r:rows) if(split==AcademicDataset.Split.TRAIN || r.split()!=split || !r.cutoff().isAfter(trainingOutcomeEnd)
                || trainIds.contains(r.studentId()) || !ids.add(r.studentId())) throw new IllegalArgumentException("Particion o fuga temporal invalida");
            int n=rows.size(),tp=0,tn=0,fp=0,fn=0,baselineCorrect=0; double ae=0,se=0,meanAe=0,persistAe=0,sst=0;
            double actualMean=rows.stream().mapToDouble(AcademicDataset.Row::futureGrade).average().orElseThrow();
            int[] labels=new int[n]; double[][] points=new double[n][];
            for(int i=0;i<n;i++) {
                var r=rows.get(i); var x=r.features(); double actual=r.futureGrade(),err=regression.predict(x)-actual;
                ae+=Math.abs(err);se+=err*err;meanAe+=Math.abs(mean-actual);persistAe+=Math.abs(r.grade()-actual);sst+=(actual-actualMean)*(actual-actualMean);
                boolean positive=actual>=11,predicted="GE_11".equals(tree.predict(x));
                if(positive){if(predicted)tp++;else fn++;}else{if(predicted)fp++;else tn++;}
                if((r.grade()>=11)==positive) baselineCorrect++;
                labels[i]=clustering.predict(x); points[i]=clustering.scaler().transform(x);
            }
            double sil=KMeans.silhouette(points,labels,2);
            return new Evaluation(VERSION,split.name(),n,ae/n,Math.sqrt(se/n),sst==0?null:1-se/sst,
                meanAe/n,persistAe/n,tp,tn,fp,fn,(tp+tn)/(double)n,ratio(tp,tp+fp),ratio(tp,tp+fn),ratio(2.0*tp,2.0*tp+fp+fn),baselineCorrect/(double)n,Double.isFinite(sil)?sil:null);
        }
    }
    private static double ratio(double a,double b){return b==0?0:a/b;}
}
