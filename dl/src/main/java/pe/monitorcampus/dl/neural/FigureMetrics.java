package pe.monitorcampus.dl.neural;

final class FigureMetrics {
    private final int[][] matrix = new int[ShapeNetwork.OUTPUT][ShapeNetwork.OUTPUT];

    record ClassStats(double precision, double recall, double f1) {}

    void add(int expected, int observed) {
        matrix[expected][observed]++;
    }

    int[] row(int expected) {
        return matrix[expected].clone();
    }

    double accuracy() {
        int correct = 0;
        int count = 0;
        for (int i = 0; i < matrix.length; i++) {
            for (int j = 0; j < matrix[i].length; j++) {
                count += matrix[i][j];
            }
            correct += matrix[i][i];
        }
        return ratio(correct, count);
    }

    ClassStats stats(int label) {
        int expected = 0;
        int predicted = 0;
        for (int i = 0; i < matrix.length; i++) {
            expected += matrix[label][i];
            predicted += matrix[i][label];
        }
        int correct = matrix[label][label];
        return new ClassStats(ratio(correct, predicted), ratio(correct, expected), ratio(2 * correct, expected + predicted));
    }

    private static double ratio(int numerator, int denominator) {
        return denominator == 0 ? Double.NaN : numerator / (double) denominator;
    }
}
