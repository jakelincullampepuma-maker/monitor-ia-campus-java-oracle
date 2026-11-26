package pe.monitorcampus.dl.emoscan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import pe.monitorcampus.dl.EmotionCandidate.Expression;

/** Red densa 2–8–3. El entrenamiento solo recibe características y etiquetas artificiales. */
final class ExpressionNetwork {
    private static final int HIDDEN = 8;
    private static final int CLASSES = Expression.values().length;
    private static final int EPOCHS = 180;
    private static final double RATE = 0.035;
    private final double[][] inputWeights = new double[HIDDEN][3];
    private final double[][] outputWeights = new double[CLASSES][HIDDEN + 1];

    record Point(ExpressionGeometry.Features features, Expression label) {}

    private ExpressionNetwork(Random random) {
        for (double[][] layer : new double[][][] {inputWeights, outputWeights}) {
            for (double[] unit : layer) {
                for (int i = 0; i < unit.length - 1; i++) {
                    unit[i] = 0.7 * (random.nextDouble() - 0.5);
                }
            }
        }
    }

    static ExpressionNetwork fit(List<Point> data) {
        Random random = new Random(404);
        var network = new ExpressionNetwork(random);
        var shuffled = new ArrayList<>(data);
        double[] hidden = new double[HIDDEN];
        double[] probabilities = new double[CLASSES];
        double[] hiddenDelta = new double[HIDDEN];
        for (int epoch = 0; epoch < EPOCHS; epoch++) {
            Collections.shuffle(shuffled, random);
            for (Point point : shuffled) {
                network.learn(point, hidden, probabilities, hiddenDelta);
            }
        }
        return network;
    }

    double[] predict(ExpressionGeometry.Features features) {
        double[] distribution = new double[CLASSES];
        forward(features, new double[HIDDEN], distribution);
        return distribution;
    }

    private void learn(Point point, double[] hidden, double[] probabilities, double[] hiddenDelta) {
        forward(point.features(), hidden, probabilities);
        probabilities[point.label().ordinal()] -= 1;
        for (int j = 0; j < HIDDEN; j++) {
            double delta = 0;
            for (int c = 0; c < CLASSES; c++) {
                delta += probabilities[c] * outputWeights[c][j];
            }
            hiddenDelta[j] = delta * (1 - hidden[j] * hidden[j]);
        }
        for (int c = 0; c < CLASSES; c++) {
            for (int j = 0; j < HIDDEN; j++) {
                outputWeights[c][j] -= RATE * probabilities[c] * hidden[j];
            }
            outputWeights[c][HIDDEN] -= RATE * probabilities[c];
        }
        for (int j = 0; j < HIDDEN; j++) {
            inputWeights[j][0] -= RATE * hiddenDelta[j] * point.features().mouth();
            inputWeights[j][1] -= RATE * hiddenDelta[j] * point.features().brow();
            inputWeights[j][2] -= RATE * hiddenDelta[j];
        }
    }

    private void forward(ExpressionGeometry.Features features, double[] hidden, double[] probabilities) {
        for (int j = 0; j < HIDDEN; j++) {
            var weights = inputWeights[j];
            hidden[j] = StrictMath.tanh(weights[0] * features.mouth() + weights[1] * features.brow() + weights[2]);
        }
        double maximum = Double.NEGATIVE_INFINITY;
        for (int c = 0; c < CLASSES; c++) {
            double sum = outputWeights[c][HIDDEN];
            for (int j = 0; j < HIDDEN; j++) {
                sum += outputWeights[c][j] * hidden[j];
            }
            probabilities[c] = sum;
            maximum = Math.max(maximum, sum);
        }
        double total = 0;
        for (int c = 0; c < CLASSES; c++) {
            probabilities[c] = StrictMath.exp(probabilities[c] - maximum);
            total += probabilities[c];
        }
        for (int c = 0; c < CLASSES; c++) {
            probabilities[c] /= total;
        }
    }
}
