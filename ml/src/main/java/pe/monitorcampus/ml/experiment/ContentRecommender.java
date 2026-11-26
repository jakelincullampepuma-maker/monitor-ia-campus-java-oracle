package pe.monitorcampus.ml.experiment;

import java.util.*;

/** R0/R1: ranking local, determinista, sin acceder a Oracle ni a identidades reales. */
public final class ContentRecommender {
    public enum Mode { R0, R1 }
    public record Resource(long id, long courseId, String title, Set<String> tags, double priority) {
        public Resource {
            if (id <= 0 || courseId <= 0 || title == null || title.isBlank() || !Double.isFinite(priority) || priority < 0 || priority > 1)
                throw new IllegalArgumentException("Invalid resource");
            tags = Set.copyOf(tags);
            if (tags.isEmpty() || tags.stream().anyMatch(String::isBlank)) throw new IllegalArgumentException("Tags required");
        }
    }
    /** El llamador debe entregar solo matrícula e historial autorizados y anteriores al corte. */
    public record Profile(long studentId, Set<Long> enrolledCourses, Set<String> preferences, Set<Long> seenIds) {
        public Profile {
            if (studentId <= 0) throw new IllegalArgumentException("Invalid student");
            enrolledCourses = Set.copyOf(enrolledCourses); preferences = Set.copyOf(preferences); seenIds = Set.copyOf(seenIds);
            if (enrolledCourses.stream().anyMatch(x -> x <= 0) || seenIds.stream().anyMatch(x -> x <= 0) || preferences.stream().anyMatch(String::isBlank))
                throw new IllegalArgumentException("Invalid profile");
        }
    }
    public record Recommendation(long id, long curso_id, long estudiante_id, String titulo,
                                 String explicacion, String origen, String recurso_uri, String modelo_version) { }
    public record Ranked(Recommendation recommendation, double score) { }
    public record Metrics(double precisionAtK, double recallAtK) { }

    public static List<Ranked> recommend(List<Resource> catalog, Profile profile, int k, Mode mode) {
        Objects.requireNonNull(profile); Objects.requireNonNull(mode);
        if (k < 1) throw new IllegalArgumentException("K must be positive");
        var ids = new HashSet<Long>();
        var vector = new TreeMap<String, Double>();
        for (String tag : profile.preferences()) vector.merge(tag, 2.0, Double::sum);
        for (Resource r : catalog) {
            if (!ids.add(r.id())) throw new IllegalArgumentException("Duplicate resource id");
            if (profile.enrolledCourses().contains(r.courseId()) && profile.seenIds().contains(r.id()))
                for (String tag : r.tags()) vector.merge(tag, 1.0, Double::sum);
        }
        boolean personalized = mode == Mode.R1 && !vector.isEmpty();
        var ranking = new ArrayList<Ranked>();
        for (Resource r : catalog) {
            if (!profile.enrolledCourses().contains(r.courseId()) || profile.seenIds().contains(r.id())) continue;
            var matches = new TreeSet<>(r.tags()); matches.retainAll(vector.keySet());
            double similarity = personalized ? cosine(vector, r.tags()) : 0;
            double score = personalized ? similarity : r.priority();
            String reason = personalized && similarity > 0 ? "Coincide con tus temas: " + String.join(", ", matches)
                    : "Material de un curso matriculado; prioridad del catálogo como referencia.";
            // R1 sin coincidencias usa prioridad solo para desempatar, no afirma personalización.
            var rec = new Recommendation(r.id(), r.courseId(), profile.studentId(), r.title(), reason,
                    personalized && similarity > 0 ? "EXPERIMENTAL" : "REGLA", null,
                    personalized && similarity > 0 ? "i2-r1-cosine-v1" : "i2-r0-v1");
            ranking.add(new Ranked(rec, score));
        }
        var priorities = new HashMap<Long, Double>();
        for (Resource r : catalog) priorities.put(r.id(), r.priority());
        ranking.sort(Comparator.comparingDouble(Ranked::score).reversed()
                .thenComparing(Comparator.comparingDouble((Ranked r) -> priorities.get(r.recommendation().id())).reversed())
                .thenComparingLong(r -> r.recommendation().id()));
        return List.copyOf(ranking.subList(0, Math.min(k, ranking.size())));
    }
    public static double cosine(Map<String, Double> profile, Set<String> tags) {
        double norm = 0, dot = 0;
        for (var entry : new TreeMap<>(profile).entrySet()) {
            double value = entry.getValue();
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid weight");
            norm += value * value;
            if (tags.contains(entry.getKey())) dot += value;
        }
        return norm == 0 || tags.isEmpty() ? 0 : dot / (Math.sqrt(norm) * Math.sqrt(tags.size()));
    }
    /** Precision@K usa K fijo; perfiles sin relevantes no se incluyen en evaluación offline. */
    public static Metrics evaluate(List<Ranked> ranked, Set<Long> relevant, int k) {
        if (k < 1 || relevant.isEmpty() || ranked.size() > k) throw new IllegalArgumentException("Invalid evaluation");
        var ids = new HashSet<Long>(); int hits = 0;
        for (Ranked r : ranked) {
            long id = r.recommendation().id();
            if (!ids.add(id)) throw new IllegalArgumentException("Duplicate recommendation");
            if (relevant.contains(id)) hits++;
        }
        return new Metrics((double) hits / k, (double) hits / relevant.size());
    }
    private ContentRecommender() { }
}
