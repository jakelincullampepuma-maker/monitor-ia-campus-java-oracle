package pe.monitorcampus.dl.emoscan;

import java.util.Optional;
import pe.monitorcampus.dl.EmotionCandidate.Expression;

/** Matriz por clase y abstención. Permite contar por separado los controles sin etiqueta. */
final class ExpressionMetrics {
    static final int ABSTENTION = Expression.values().length;
    private final int[][] matrix = new int[ABSTENTION + 1][ABSTENTION + 1];

    void add(Optional<Expression> expected, Optional<Expression> predicted) {
        matrix[expected.map(Enum::ordinal).orElse(ABSTENTION)][predicted.map(Enum::ordinal).orElse(ABSTENTION)]++;
    }

    int count(int expected, int predicted) {
        return matrix[expected][predicted];
    }

    int rowTotal(int row) {
        int result = 0;
        for (int value : matrix[row]) {
            result += value;
        }
        return result;
    }

    int columnTotal(int column) {
        int result = 0;
        for (int[] row : matrix) {
            result += row[column];
        }
        return result;
    }

    int total() {
        int result = 0;
        for (int i = 0; i <= ABSTENTION; i++) {
            result += rowTotal(i);
        }
        return result;
    }

    double labelledAccuracy() {
        int correct = 0;
        for (int i = 0; i < ABSTENTION; i++) {
            correct += matrix[i][i];
        }
        return ratio(correct, total() - rowTotal(ABSTENTION));
    }

    double coverage() {
        return ratio(total() - columnTotal(ABSTENTION), total());
    }

    double precision(int label) {
        return ratio(matrix[label][label], columnTotal(label));
    }

    double recall(int label) {
        return ratio(matrix[label][label], rowTotal(label));
    }

    double f1(int label) {
        return ratio(2 * matrix[label][label], rowTotal(label) + columnTotal(label));
    }

    private static double ratio(int numerator, int denominator) {
        return denominator == 0 ? Double.NaN : numerator / (double) denominator;
    }
}
