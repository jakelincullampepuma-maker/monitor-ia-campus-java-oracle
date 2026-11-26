package pe.monitorcampus.dl.desktop;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;

final class Presentation {
    enum Mode {
        LIVE("Inferencia en vivo"), HISTORY("Evidencia histórica");

        final String title;

        Mode(String title) {
            this.title = title;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    record Row(String field, String value) {}

    record Result(Mode mode, Component component, String title, String message, List<Row> rows, BufferedImage original,
                  BufferedImage annotated) {
        Result {
            rows = List.copyOf(rows);
        }

        static Result failure(Mode mode, String message) {
            return new Result(mode, null, "Operación indisponible", message, List.of(), null, null);
        }

        List<Row> indicators() {
            if (component == null) {
                return List.of();
            }
            var metrics = new java.util.ArrayList<Row>(3);
            switch (component) {
                case YUNET -> {
                    addMetric(metrics, "Detecciones", "Detecciones");
                    addMetric(metrics, "Confianza máxima", "Confianza máxima");
                }
                case EMOSCAN -> {
                    addMetric(metrics, "Expresión visible", "Predicción");
                    addMetric(metrics, "Puntuación", "Puntuación");
                    addMetric(metrics, "Resultado", "Resultado");
                }
                case YOLOX_S -> {
                    addMetric(metrics, "Detecciones", "Detecciones");
                    var positives = valueFor("Verdaderos / falsos positivos");
                    var missed = valueFor("Falsos negativos");
                    if (positives != null && missed != null) {
                        metrics.add(new Row("VP / FP / FN", positives + " / " + missed));
                    }
                }
                case VOICE -> {
                    addMetric(metrics, "Intención", "Intención");
                    addMetric(metrics, "Resultado", "Resultado");
                }
                case FIGURES -> {
                    addMetric(metrics, "Clase predicha", "Clase obtenida");
                    addMetric(metrics, "Puntuación ganadora", "Puntuación ganadora");
                }
            }
            if (component != Component.EMOSCAN) {
                addMetric(metrics, "Latencia", mode == Mode.LIVE ? "Latencia del motor" : "Latencia histórica");
            }
            return List.copyOf(metrics);
        }

        private void addMetric(List<Row> metrics, String title, String field) {
            var value = valueFor(field);
            if (value != null && !value.isBlank() && !value.equals("—")) {
                metrics.add(new Row(title, value));
            }
        }

        private String valueFor(String field) {
            return rows.stream().filter(row -> row.field().equals(field)).map(Row::value).findFirst().orElse(null);
        }
    }

    static String name(Component component) {
        return switch (component) {
            case YUNET -> "Detección facial · YuNet";
            case EMOSCAN -> "Expresiones · EmoScan";
            case YOLOX_S -> "Objetos · YOLOX-S";
            case VOICE -> "Comandos de voz · Vosk";
            case FIGURES -> "Red de figuras";
        };
    }

    static String limits(Component component) {
        return switch (component) {
            case YUNET -> "Solo dibujos. El rostro parcial del conjunto de D3 se omitió.";
            case EMOSCAN -> "Clasifica trazos de ilustraciones. No infiere emociones ni estados psicológicos de personas.";
            case YOLOX_S -> "Escenas sintéticas sin personas. El detector no constituye un sistema de vigilancia.";
            case VOICE -> "Audio sintético del catálogo. La intención nunca ejecuta acciones académicas.";
            case FIGURES -> "Arquitectura 144 → 16 → 3. Entrenamiento en Java e inferencia con DJL/ONNX.";
        };
    }

    static String format(double value, int decimals) {
        return String.format(Locale.forLanguageTag("es-ES"), "%." + decimals + "f", value);
    }

    static String decimal(String stored, int decimals) {
        return stored.isBlank() ? "—" : format(Double.parseDouble(stored), decimals);
    }

    static String comparison(String expected, String found) {
        if (found.equals("Abstención")) {
            return expected.equals(found) ? "Abstención esperada" : "Abstención";
        }
        return expected.equals(found) ? "Correcto" : "Incorrecto";
    }

    static String translated(String label) {
        return switch (label) {
            case "SMILE" -> "Sonrisa";
            case "FROWN" -> "Ceño fruncido";
            case "NEUTRAL" -> "Neutro";
            case "BOTTLE" -> "Botella";
            case "CUP" -> "Taza";
            case "SPORTS_BALL" -> "Pelota";
            case "CIRCULO" -> "Círculo";
            case "TRIANGULO" -> "Triángulo";
            case "CUADRADO" -> "Cuadrado";
            case "UNKNOWN", "ABSTAIN", "ABSTENCION", "ABSTENCIÓN", "-" -> "Abstención";
            case "AMBIGUO" -> "Ambiguo";
            case "SHOW_COURSES" -> "Consultar cursos";
            case "SHOW_GRADES" -> "Consultar notas";
            case "SHOW_SCHEDULE" -> "Consultar horario";
            case "SHOW_ATTENDANCE" -> "Consultar asistencia";
            case "SHOW_RECOMMENDATIONS" -> "Consultar recomendaciones";
            case "HELP" -> "Solicitar ayuda";
            case "CORRECTO" -> "Correcto";
            case "INCORRECTO" -> "Incorrecto";
            default -> label;
        };
    }
}
