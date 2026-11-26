package pe.monitorcampus.dl.desktop;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import pe.monitorcampus.dl.lab.EvidenceStore;
import static pe.monitorcampus.dl.desktop.Presentation.*;
import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;

final class History {
    private final EvidenceStore store;

    History(EvidenceStore store) {
        this.store = store;
    }

    Result sample(Component component, Catalog.Sample sample) throws IOException {
        String id = sample.id();
        return switch (component) {
            case YUNET -> {
                boolean first = id.equals("01-rostro");
                boolean pair = id.equals("03-dos-rostros");
                String detections = first ? "1" : pair ? "2" : "0";
                var rows = new ArrayList<>(List.of(new Row("Referencia", sample.expected()),
                        new Row("Detecciones", detections),
                        new Row("Resultado", id.equals("04-parcial") ? "Falso negativo" : "Coincide con la referencia")));
                if (first || pair) {
                    rows.add(new Row("Confianza máxima", format(first ? 0.909591 : 0.913776, 3)));
                }
                if (first) {
                    rows.add(new Row("Latencia histórica", "50,328 ms"));
                }
                yield new Result(Mode.HISTORY, component, sample.title(), "D3 · imágenes verificadas y evaluación publicada", rows,
                        store.png("fase03-vision/" + id + "-entrada.png"), store.png("fase03-vision/" + id + "-detecciones.png"));
            }
            case EMOSCAN -> {
                var row = first("fase04-emoscan/resultados.csv", id);
                yield new Result(Mode.HISTORY, component, sample.title(), "D4 · predicción y regla geométrica publicadas",
                        List.of(new Row("Referencia", translated(sample.expected())), new Row("Predicción", translated(row.get(3))),
                                new Row("Puntuación", decimal(row.get(4), 4)), new Row("Regla geométrica", translated(row.get(5))),
                                new Row("Resultado", comparison(translated(row.get(2)), translated(row.get(3)))),
                                new Row("Latencia histórica", milliseconds(row.get(6)))), store.png("fase04-emoscan/" + id + ".png"), null);
            }
            case YOLOX_S -> {
                var entries = selection("fase05-yolo/resultados.csv", id);
                var rows = new ArrayList<Row>();
                rows.add(new Row("Referencia", sample.expected()));
                rows.add(new Row("Detecciones", entries.getFirst().get(4)));
                rows.add(new Row("Verdaderos / falsos positivos", count(entries, "TP") + " / " + count(entries, "FP")));
                rows.add(new Row("Falsos negativos", Long.toString(count(entries, "FN"))));
                rows.add(new Row("Latencia histórica", milliseconds(entries.getFirst().get(5))));
                for (var entry : entries) {
                    rows.add(new Row(entry.get(7), entry.get(8).isBlank() ? "Escena sin detecciones"
                            : translated(entry.get(8)) + (entry.get(13).isBlank() ? "" : " · confianza " + decimal(entry.get(13), 3))));
                }
                yield new Result(Mode.HISTORY, component, sample.title(), "D5 · umbral 0,50 e IoU 0,50",
                        rows, store.png("fase05-yolo/" + id + "-entrada.png"), store.png("fase05-yolo/" + id + "-detecciones.png"));
            }
            case VOICE -> {
                var row = first("fase06-voz/resultados.csv", id);
                yield new Result(Mode.HISTORY, component, sample.title(), "D6 · comando sintético de la evaluación original",
                        List.of(new Row("Transcripción esperada", blank(row.get(1))), new Row("Transcripción obtenida", blank(row.get(2))),
                                new Row("Intención", translated(row.get(4))), new Row("Resultado", translated(row.get(8))),
                                new Row("Latencia histórica", decimal(row.get(6), 3) + " ms")), null, null);
            }
            case FIGURES -> {
                var row = first("fase06-red-neuronal/predicciones.csv", id);
                yield new Result(Mode.HISTORY, component, sample.title(), "D6 · comparación publicada (el CSV conserva la puntuación ganadora)",
                        List.of(new Row("Referencia", translated(row.get(2))), new Row("Clase obtenida", translated(row.get(3))),
                                new Row("Puntuación ganadora", decimal(row.get(5), 6)), new Row("Comparador", translated(row.get(4))),
                                new Row("Latencia histórica", milliseconds(row.get(6)))),
                        store.png("fase06-red-neuronal/ejemplos/" + id + ".png"), null);
            }
        };
    }

    private static long count(List<List<String>> rows, String outcome) {
        return rows.stream().filter(row -> row.get(7).equals(outcome)).count();
    }

    List<double[]> curves() throws IOException {
        return lines("fase06-red-neuronal/epocas.csv").stream().map(line -> new double[] {
                Double.parseDouble(line.get(0)), Double.parseDouble(line.get(1)), Double.parseDouble(line.get(2)),
                Double.parseDouble(line.get(3)), Double.parseDouble(line.get(4))}).toList();
    }

    private List<String> first(String file, String id) throws IOException {
        return selection(file, id).getFirst();
    }

    private List<List<String>> selection(String file, String id) throws IOException {
        var matched = lines(file).stream().filter(row -> row.getFirst().equals(id)).toList();
        if (matched.isEmpty()) {
            throw new IOException("La evidencia no incluye la muestra seleccionada");
        }
        return matched;
    }

    private List<List<String>> lines(String path) throws IOException {
        return store.csv(path).lines().skip(1).filter(line -> !line.isBlank()).map(History::csvLine).toList();
    }

    /** Los CSV verificados no contienen campos multilínea. */
    static List<String> csvLine(String line) {
        var cells = new ArrayList<String>();
        var value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (character == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (character == ',' && !quoted) {
                cells.add(value.toString());
                value.setLength(0);
            } else {
                value.append(character);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("Campo CSV sin cierre");
        }
        cells.add(value.toString());
        return List.copyOf(cells);
    }

    private static String milliseconds(String nanos) {
        return format(Long.parseLong(nanos) / 1e6, 3) + " ms";
    }

    static String blank(String text) {
        return text.isBlank() ? "—" : text;
    }
}
