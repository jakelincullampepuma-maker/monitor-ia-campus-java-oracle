package pe.monitorcampus.dl.neural;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** Entrenamiento Java reproducible de un clasificador sintético, con exportación ONNX. */
public final class ShapeNetwork {
    static final int SIDE = 12;
    static final int INPUT = SIDE * SIDE;
    static final int HIDDEN = 16;
    static final int OUTPUT = 3;
    private static final int EPOCHS = 70;
    private static final double LEARNING_RATE = 0.018;

    public enum Figure { CIRCULO, TRIANGULO, CUADRADO }

    public record Epoch(int index, double trainLoss, double validationLoss,
                        double trainAccuracy, double validationAccuracy) {}

    public record Training(ShapeNetwork network, List<Epoch> history, int selectedEpoch) {
        public Training {
            history = List.copyOf(history);
        }
    }

    private record Example(float[] data, int label) {}

    private final float[][] inputWeights;
    private final float[][] outputWeights;

    private ShapeNetwork(float[][] inputWeights, float[][] outputWeights) {
        this.inputWeights = inputWeights;
        this.outputWeights = outputWeights;
    }

    public static Training train() {
        List<Example> train = examples(ShapeCorpus.Split.TRAIN);
        List<Example> validation = examples(ShapeCorpus.Split.VALIDATION);
        Random random = new Random(664);
        var current = new ShapeNetwork(randomWeights(HIDDEN, INPUT, random), randomWeights(OUTPUT, HIDDEN, random));
        var order = new ArrayList<>(train);
        List<Epoch> history = new ArrayList<>();
        ShapeNetwork selected = null;
        int selectedEpoch = 0;
        double bestLoss = Double.POSITIVE_INFINITY;
        double[] hidden = new double[HIDDEN];
        double[] scores = new double[OUTPUT];
        double[] gradient = new double[HIDDEN];
        for (int epoch = 1; epoch <= EPOCHS; epoch++) {
            Collections.shuffle(order, random);
            for (Example sample : order) {
                current.step(sample, hidden, scores, gradient);
            }
            double[] onTrain = current.measure(train);
            double[] onValidation = current.measure(validation);
            history.add(new Epoch(epoch, onTrain[0], onValidation[0], onTrain[1], onValidation[1]));
            if (onValidation[0] < bestLoss) {
                bestLoss = onValidation[0];
                selectedEpoch = epoch;
                selected = new ShapeNetwork(copy(current.inputWeights), copy(current.outputWeights));
            }
        }
        return new Training(Objects.requireNonNull(selected), history, selectedEpoch);
    }

    public static float[] laboratoryFeatures() {
        return features(ShapeCorpus.firstTestSample().image());
    }

    public static List<LabFigure> laboratoryFigures() {
        return ShapeCorpus.create(ShapeCorpus.Split.TEST).stream()
                .map(sample -> new LabFigure(sample.id(), sample.image(), sample.label())).toList();
    }

    public record LabFigure(String id, BufferedImage image, java.util.Optional<Figure> expected) {}

    public static float[] features(BufferedImage image) {
        Objects.requireNonNull(image, "image");
        int width = image.getWidth();
        int height = image.getHeight();
        if (width < 12 || height < 12 || width > 512 || height > 512) {
            throw new IllegalArgumentException("Expected synthetic raster dimensions from 12 to 512 pixels");
        }
        boolean[] ink = new boolean[width * height];
        int[] rows = new int[height];
        int[] columns = new int[width];
        var raster = image.getRaster();
        boolean grayRaster = image.getType() == BufferedImage.TYPE_BYTE_GRAY;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int gray = grayRaster ? raster.getSample(x, y, 0) : luminance(image.getRGB(x, y));
                if (gray < 124) {
                    ink[y * width + x] = true;
                    rows[y]++;
                    columns[x]++;
                }
            }
        }
        int left = first(columns), right = last(columns), top = first(rows), bottom = last(rows);
        if (right - left < 4 || bottom - top < 4) {
            throw new IllegalArgumentException("Synthetic raster has no sufficiently large dark foreground");
        }
        float[] data = new float[INPUT];
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                int occupied = 0;
                for (int dy = 0; dy < 3; dy++) {
                    int py = top + (int) ((y + (dy + 0.5) / 3) * (bottom - top + 1) / SIDE);
                    for (int dx = 0; dx < 3; dx++) {
                        int px = left + (int) ((x + (dx + 0.5) / 3) * (right - left + 1) / SIDE);
                        if (ink[py * width + px]) {
                            occupied++;
                        }
                    }
                }
                data[y * SIDE + x] = occupied / 9f;
            }
        }
        return data;
    }

    private static int luminance(int color) {
        return (77 * ((color >>> 16) & 255) + 150 * ((color >>> 8) & 255) + 29 * (color & 255)) >>> 8;
    }

    public float[] predict(float[] data) {
        validate(data);
        double[] scores = new double[OUTPUT];
        forward(data, new double[HIDDEN], scores);
        return new float[] {(float) scores[0], (float) scores[1], (float) scores[2]};
    }

    public byte[] toOnnx() {
        return ShapeOnnxGraph.encode(inputWeights, outputWeights);
    }

    static void validate(float[] data) {
        Objects.requireNonNull(data, "features");
        if (data.length != INPUT) {
            throw new IllegalArgumentException("Expected 144 raster features");
        }
        for (float value : data) {
            if (!(value >= 0 && value <= 1)) {
                throw new IllegalArgumentException("Expected finite raster features from zero to one");
            }
        }
    }

    static int best(float[] scores) {
        int winner = 0;
        for (int i = 1; i < scores.length; i++) {
            if (scores[i] > scores[winner]) {
                winner = i;
            }
        }
        return winner;
    }

    static int baseline(float[] data, float[][] prototypes) {
        float[] scores = new float[OUTPUT];
        for (int label = 0; label < OUTPUT; label++) {
            for (int i = 0; i < INPUT; i++) {
                float delta = data[i] - prototypes[label][i];
                scores[label] -= delta * delta;
            }
        }
        return best(scores);
    }

    static float[][] prototypes() {
        var result = new float[OUTPUT][INPUT];
        int[] count = new int[OUTPUT];
        for (Example sample : examples(ShapeCorpus.Split.TRAIN)) {
            count[sample.label()]++;
            for (int i = 0; i < INPUT; i++) {
                result[sample.label()][i] += sample.data()[i];
            }
        }
        for (int c = 0; c < OUTPUT; c++) {
            for (int i = 0; i < INPUT; i++) {
                result[c][i] /= count[c];
            }
        }
        return result;
    }

    static double loss(double score) {
        return -StrictMath.log(Math.max(1e-12, score));
    }

    private static int first(int[] counts) {
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] >= 3) {
                return i;
            }
        }
        return counts.length;
    }

    private static int last(int[] counts) {
        for (int i = counts.length - 1; i >= 0; i--) {
            if (counts[i] >= 3) {
                return i;
            }
        }
        return -1;
    }

    private static List<Example> examples(ShapeCorpus.Split split) {
        return ShapeCorpus.create(split).stream().map(s -> new Example(features(s.image()), s.label().orElseThrow().ordinal())).toList();
    }

    private static float[][] randomWeights(int rows, int columns, Random random) {
        float[][] values = new float[rows][columns + 1];
        double scale = StrictMath.sqrt(6.0 / (rows + columns));
        for (var row : values) {
            for (int i = 0; i < columns; i++) {
                row[i] = (float) (scale * (2 * random.nextDouble() - 1));
            }
        }
        return values;
    }

    private static float[][] copy(float[][] values) {
        return Arrays.stream(values).map(float[]::clone).toArray(float[][]::new);
    }

    private double[] measure(List<Example> data) {
        double loss = 0;
        int correct = 0;
        for (var sample : data) {
            float[] scores = predict(sample.data());
            loss += loss(scores[sample.label()]);
            if (best(scores) == sample.label()) {
                correct++;
            }
        }
        return new double[] {loss / data.size(), correct / (double) data.size()};
    }

    private void forward(float[] data, double[] hidden, double[] scores) {
        for (int j = 0; j < HIDDEN; j++) {
            double value = inputWeights[j][INPUT];
            for (int i = 0; i < INPUT; i++) {
                value += (double) data[i] * inputWeights[j][i];
            }
            hidden[j] = StrictMath.tanh(value);
        }
        double max = Double.NEGATIVE_INFINITY;
        for (int c = 0; c < OUTPUT; c++) {
            double value = outputWeights[c][HIDDEN];
            for (int j = 0; j < HIDDEN; j++) {
                value += hidden[j] * outputWeights[c][j];
            }
            scores[c] = value;
            max = Math.max(max, value);
        }
        double total = 0;
        for (int c = 0; c < OUTPUT; c++) {
            scores[c] = StrictMath.exp(scores[c] - max);
            total += scores[c];
        }
        for (int c = 0; c < OUTPUT; c++) {
            scores[c] /= total;
        }
    }

    private void step(Example sample, double[] hidden, double[] scores, double[] gradient) {
        forward(sample.data(), hidden, scores);
        scores[sample.label()] -= 1;
        for (int j = 0; j < HIDDEN; j++) {
            double delta = 0;
            for (int c = 0; c < OUTPUT; c++) {
                delta += scores[c] * outputWeights[c][j];
            }
            gradient[j] = delta * (1 - hidden[j] * hidden[j]);
        }
        for (int c = 0; c < OUTPUT; c++) {
            for (int j = 0; j < HIDDEN; j++) {
                outputWeights[c][j] -= LEARNING_RATE * scores[c] * hidden[j];
            }
            outputWeights[c][HIDDEN] -= LEARNING_RATE * scores[c];
        }
        for (int j = 0; j < HIDDEN; j++) {
            for (int i = 0; i < INPUT; i++) {
                inputWeights[j][i] -= LEARNING_RATE * gradient[j] * sample.data()[i];
            }
            inputWeights[j][INPUT] -= LEARNING_RATE * gradient[j];
        }
    }
}
