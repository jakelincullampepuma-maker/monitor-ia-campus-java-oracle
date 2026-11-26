package pe.monitorcampus.dl.emoscan;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import pe.monitorcampus.dl.EmotionCandidate;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.Score;
import pe.monitorcampus.dl.SyntheticImage;
import pe.monitorcampus.dl.emoscan.SyntheticExpressions.Split;

/** Clasificador de rasgos visibles en las ilustraciones sintéticas del experimento. */
public final class EmoScanClassifier implements EmotionCandidate {
    private static final Expression[] LABELS = Expression.values();
    private final ExpressionNetwork network;
    private final Policy policy;

    private EmoScanClassifier(ExpressionNetwork network, Policy policy) {
        this.network = network;
        this.policy = policy;
    }

    /** Construye los pesos explícitamente a partir de las particiones artificiales de este módulo. */
    public static EmoScanClassifier train() {
        var training = SyntheticExpressions.generate(Split.TRAIN).stream()
                .map(sample -> new ExpressionNetwork.Point(ExpressionGeometry.extract(sample.image())
                        .orElseThrow(() -> new IllegalStateException("Invalid training illustration " + sample.id())),
                        sample.label().orElseThrow())).toList();
        var network = ExpressionNetwork.fit(training);
        var validation = SyntheticExpressions.generate(Split.VALIDATION).stream()
                .map(sample -> new Validation(sample.label(), score(network, sample.image()))).toList();
        return new EmoScanClassifier(network, selectPolicy(validation));
    }

    public static SyntheticImage laboratorySample() {
        return SyntheticExpressions.firstTestSample().image();
    }

    public static List<LabDrawing> laboratoryDrawings() {
        return SyntheticExpressions.generate(Split.TEST).stream()
                .map(sample -> new LabDrawing(sample.id(), sample.image(), sample.label())).toList();
    }

    public record LabDrawing(String id, SyntheticImage image, Optional<Expression> expected) {}

    @Override
    public InferenceResult<Optional<Prediction>> evaluate(SyntheticImage sample) {
        Objects.requireNonNull(sample, "sample");
        long start = System.nanoTime();
        try {
            Optional<Prediction> prediction = score(network, sample).flatMap(policy::apply);
            return new InferenceResult.Success<>(prediction, System.nanoTime() - start);
        } catch (IllegalStateException computationFailed) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.INFERENCE_ERROR,
                    System.nanoTime() - start);
        }
    }

    static Optional<Expression> baseline(SyntheticImage image) {
        return ExpressionGeometry.extract(image).filter(features -> !features.conflicting()).map(features -> {
            if (features.mouth() >= 0.22) {
                return Expression.SMILE;
            }
            return features.mouth() <= -0.22 ? Expression.FROWN : Expression.NEUTRAL;
        });
    }

    Policy policy() {
        return policy;
    }

    private static Optional<RawScore> score(ExpressionNetwork network, SyntheticImage image) {
        return ExpressionGeometry.extract(image).filter(features -> !features.conflicting())
                .map(features -> winner(network.predict(features)));
    }

    private static RawScore winner(double[] values) {
        double best = -1;
        double runnerUp = -1;
        int winner = 0;
        for (int i = 0; i < values.length; i++) {
            double value = values[i];
            if (!Double.isFinite(value) || value < 0 || value > 1) {
                throw new IllegalStateException("Invalid classifier scores");
            }
            if (value > best) {
                runnerUp = best;
                best = value;
                winner = i;
            } else {
                runnerUp = Math.max(runnerUp, value);
            }
        }
        return new RawScore(LABELS[winner], best, best - runnerUp);
    }

    private static Policy selectPolicy(List<Validation> validation) {
        var best = new Policy(0.90, 0.30);
        long bestCorrect = -1;
        for (double minimum : new double[] {0.90, 0.80, 0.70, 0.60}) {
            for (double margin : new double[] {0.30, 0.20, 0.10}) {
                var candidate = new Policy(minimum, margin);
                long correct = validation.stream().filter(item ->
                        item.score().flatMap(candidate::apply).map(Prediction::expression).equals(item.expected())).count();
                if (correct > bestCorrect) {
                    best = candidate;
                    bestCorrect = correct;
                }
            }
        }
        return best;
    }

    private record RawScore(Expression label, double top, double margin) {}
    private record Validation(Optional<Expression> expected, Optional<RawScore> score) {}

    record Policy(double minimum, double margin) {
        private Optional<Prediction> apply(RawScore result) {
            if (result.top() < minimum || result.margin() < margin) {
                return Optional.empty();
            }
            return Optional.of(new Prediction(result.label(), new Score(result.top())));
        }
    }
}
