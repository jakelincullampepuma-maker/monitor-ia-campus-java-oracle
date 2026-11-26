package pe.monitorcampus.ml.experiment;

import java.util.List;
import java.util.function.Function;
import org.tribuo.*;
import org.tribuo.impl.ArrayExample;
import org.tribuo.provenance.SimpleDataSourceProvenance;
import org.tribuo.clustering.ClusterID;
import org.tribuo.clustering.ClusteringFactory;
import org.tribuo.clustering.kmeans.KMeansTrainer;
import org.tribuo.math.distance.DistanceType;
import org.tribuo.classification.Label;
import org.tribuo.classification.LabelFactory;
import org.tribuo.classification.dtree.CARTClassificationTrainer;
import org.tribuo.regression.Regressor;
import org.tribuo.regression.RegressionFactory;
import org.tribuo.regression.sgd.linear.LinearSGDTrainer;
import org.tribuo.regression.sgd.objectives.SquaredLoss;
import org.tribuo.math.optimisers.AdaGrad;

/** Experimental trainers, without Oracle, credentials or automatic activation. */
public final class TribuoModels {
    private static final String[] NAMES = {"asistencia_ratio", "tardanzas_ratio", "promedio_notas"};
    private static final long SEED = 17L;
    private TribuoModels() { }
    private static <T extends Output<T>> Example<T> example(T output, double[] features) {
        return new ArrayExample<>(output, NAMES.clone(), features);
    }
    private static <T extends Output<T>> MutableDataset<T> dataset(List<AcademicDataset.Row> rows,
            KMeans.Scaler scaler, OutputFactory<T> factory, Function<AcademicDataset.Row,T> labels) {
        List<Example<T>> examples = rows.stream().map(r -> example(labels.apply(r), scaler.transform(r.features()))).toList();
        return new MutableDataset<>(examples, new SimpleDataSourceProvenance("I2 synthetic v1; TRAIN; seed 20261125", factory), factory);
    }
    private static KMeans.Scaler trainScaler(List<AcademicDataset.Row> train) {
        if (train.isEmpty() || train.stream().anyMatch(r -> r.split() != AcademicDataset.Split.TRAIN))
            throw new IllegalArgumentException("Solo se permite entrenar con TRAIN");
        return KMeans.Scaler.fit(train.stream().map(AcademicDataset.Row::features).toArray(double[][]::new));
    }
    public record Clustering(Model<ClusterID> model, KMeans.Scaler scaler) {
        public int predict(AcademicDataset.Row row) { return predict(row.features()); }
        public int predict(double[] features) {
            return model.predict(example(new ClusteringFactory().getUnknownOutput(), scaler.transform(features))).getOutput().getID();
        }
    }
    public record Regression(Model<Regressor> model, KMeans.Scaler scaler) {
        public double predict(AcademicDataset.Row row) { return predict(row.features()); }
        public double predict(double[] features) {
            double value = model.predict(example(new RegressionFactory().getUnknownOutput(), scaler.transform(features))).getOutput().getValues()[0];
            if (!Double.isFinite(value)) throw new IllegalStateException("Predicción no finita");
            return Math.max(0, Math.min(20, value));
        }
    }
    public record Classification(Model<Label> model, KMeans.Scaler scaler) {
        public String predict(AcademicDataset.Row row) { return predict(row.features()); }
        public String predict(double[] features) {
            return model.predict(example(new LabelFactory().getUnknownOutput(), scaler.transform(features))).getOutput().getLabel();
        }
    }
    public static Clustering trainClustering(List<AcademicDataset.Row> train, int k) {
        var scaler = trainScaler(train);
        var factory = new ClusteringFactory();
        // K-means is unsupervised: no future grades or artificial cluster labels.
        var data = dataset(train, scaler, factory, r -> factory.getUnknownOutput());
        var trainer = new KMeansTrainer(k, 200, DistanceType.L2.getDistance(), KMeansTrainer.Initialisation.PLUSPLUS, 1, SEED);
        return new Clustering(trainer.train(data), scaler);
    }
    public static Regression trainRegression(List<AcademicDataset.Row> train) {
        var scaler = trainScaler(train);
        var data = dataset(train, scaler, new RegressionFactory(), r -> new Regressor("promedio_futuro", r.futureGrade()));
        var trainer = new LinearSGDTrainer(new SquaredLoss(), new AdaGrad(0.1), 100, -1, 1, SEED);
        return new Regression(trainer.train(data), scaler);
    }
    public static Classification trainTree(List<AcademicDataset.Row> train, int depth) {
        var scaler = trainScaler(train);
        var data = dataset(train, scaler, new LabelFactory(), r -> new Label(r.futureGrade() >= 11 ? "GE_11" : "LT_11"));
        var trainer = new CARTClassificationTrainer(depth, 1.0f, false, SEED);
        return new Classification(trainer.train(data), scaler);
    }
}
