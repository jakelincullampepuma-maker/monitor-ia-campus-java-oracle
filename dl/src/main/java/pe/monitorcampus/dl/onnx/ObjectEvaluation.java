package pe.monitorcampus.dl.onnx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.ObjectCategory;
import pe.monitorcampus.dl.ObjectDetector.Detection;

final class ObjectEvaluation {
    static final double MATCH_IOU = 0.5;

    enum Status {
        TP, FP, FN
    }

    record Reference(ObjectCategory category, BoundingBox box) {}

    record Event(Status status, Detection prediction, Reference reference, double iou) {
        ObjectCategory category() {
            return prediction == null ? reference.category() : prediction.category();
        }
    }

    record Metrics(int tp, int fp, int fn, double sumIou) {
        double precision() {
            return ratio(tp, tp + fp);
        }

        double recall() {
            return ratio(tp, tp + fn);
        }

        double f1() {
            return ratio(2 * tp, 2 * tp + fp + fn);
        }

        double meanMatchedIou() {
            return ratio(sumIou, tp);
        }
    }

    private ObjectEvaluation() {}

    static List<Event> match(List<Reference> reference, List<Detection> detections) {
        boolean[] matched = new boolean[reference.size()];
        List<Event> results = new ArrayList<>();
        var ordered = detections.stream().sorted(Comparator.comparingDouble((Detection d) -> d.confidence().value())
                .reversed()).toList();
        for (Detection detection : ordered) {
            double best = 0;
            int index = -1;
            for (int i = 0; i < reference.size(); i++) {
                if (!matched[i] && detection.category() == reference.get(i).category()) {
                    double overlap = iou(detection.box(), reference.get(i).box());
                    if (overlap > best) {
                        best = overlap;
                        index = i;
                    }
                }
            }
            if (index >= 0 && best >= MATCH_IOU) {
                matched[index] = true;
                results.add(new Event(Status.TP, detection, reference.get(index), best));
            } else {
                results.add(new Event(Status.FP, detection, null, best));
            }
        }
        for (int i = 0; i < reference.size(); i++) {
            if (!matched[i]) {
                results.add(new Event(Status.FN, null, reference.get(i), 0));
            }
        }
        return List.copyOf(results);
    }

    static Metrics summarize(List<Event> results) {
        int tp = 0;
        int fp = 0;
        int fn = 0;
        double sum = 0;
        for (Event row : results) {
            switch (row.status()) {
                case TP -> {
                    tp++;
                    sum += row.iou();
                }
                case FP -> fp++;
                case FN -> fn++;
            }
        }
        return new Metrics(tp, fp, fn, sum);
    }

    private static double iou(BoundingBox a, BoundingBox b) {
        int width = Math.max(0, Math.min(a.x() + a.width(), b.x() + b.width()) - Math.max(a.x(), b.x()));
        int height = Math.max(0, Math.min(a.y() + a.height(), b.y() + b.height()) - Math.max(a.y(), b.y()));
        double overlap = (double) width * height;
        return overlap / ((double) a.width() * a.height() + (double) b.width() * b.height() - overlap);
    }

    private static double ratio(double numerator, int denominator) {
        return denominator == 0 ? Double.NaN : numerator / denominator;
    }
}
