package pe.monitorcampus.dl.neural;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Serializa únicamente el subconjunto de ONNX que utiliza la red de figuras. */
final class ShapeOnnxGraph {
    private ShapeOnnxGraph() {}

    static byte[] encode(float[][] first, float[][] second) {
        var graph = new Proto().text(2, "campus_shapes")
                .message(1, node("Gemm", "linear1", "raster", "w1", "b1"))
                .message(1, node("Tanh", "hidden", "linear1"))
                .message(1, node("Gemm", "logits", "hidden", "w2", "b2"))
                .message(1, node("Softmax", "scores", "logits"))
                .message(11, value("raster", ShapeNetwork.INPUT))
                .message(12, value("scores", ShapeNetwork.OUTPUT));
        layer(graph, first, "w1", "b1");
        layer(graph, second, "w2", "b2");
        return new Proto().integer(1, 7).text(2, "monitor-ia-campus-java")
                .message(7, graph).message(8, new Proto().integer(2, 13)).bytes();
    }

    private static Proto node(String type, String output, String... inputs) {
        var result = new Proto();
        for (String input : inputs) {
            result.text(1, input);
        }
        return result.text(2, output).text(4, type);
    }

    private static Proto value(String name, int size) {
        var dimensions = new Proto().message(1, new Proto().integer(1, 1))
                .message(1, new Proto().integer(1, size));
        var tensor = new Proto().integer(1, 1).message(2, dimensions);
        return new Proto().text(1, name).message(2, new Proto().message(1, tensor));
    }

    private static void layer(Proto graph, float[][] values, String weightsName, String biasesName) {
        int rows = values.length;
        int columns = values[0].length - 1;
        var weights = ByteBuffer.allocate(4 * rows * columns).order(ByteOrder.LITTLE_ENDIAN);
        var biases = ByteBuffer.allocate(4 * rows).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < columns; i++) {
            for (float[] row : values) {
                weights.putFloat(row[i]);
            }
        }
        for (float[] row : values) {
            biases.putFloat(row[columns]);
        }
        graph.message(5, tensor(weightsName, weights.array(), columns, rows));
        graph.message(5, tensor(biasesName, biases.array(), rows));
    }

    private static Proto tensor(String name, byte[] payload, int... dimensions) {
        var result = new Proto();
        for (int dimension : dimensions) {
            result.integer(1, dimension);
        }
        return result.integer(2, 1).text(8, name).binary(9, payload);
    }

    private static final class Proto {
        private final ByteArrayOutputStream data = new ByteArrayOutputStream();

        Proto integer(int field, int value) {
            varint(field * 8);
            varint(value);
            return this;
        }

        Proto text(int field, String value) {
            return binary(field, value.getBytes(StandardCharsets.UTF_8));
        }

        Proto message(int field, Proto value) {
            return binary(field, value.bytes());
        }

        Proto binary(int field, byte[] bytes) {
            varint(field * 8 + 2);
            varint(bytes.length);
            data.writeBytes(bytes);
            return this;
        }

        byte[] bytes() {
            return data.toByteArray();
        }

        private void varint(int value) {
            while (value >= 128) {
                data.write((value & 127) | 128);
                value >>>= 7;
            }
            data.write(value);
        }
    }
}
