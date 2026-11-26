package pe.monitorcampus.ml.experiment;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Synthetic observations only; historical features precede the target. */
public final class AcademicDataset {
    public static final long SEED = 20261125L;
    public static final String HEADER = "estudiante_id,fecha_corte,fecha_resultado,particion,asistencia_ratio,tardanzas_ratio,promedio_notas,promedio_futuro";
    public enum Split { TRAIN, VALIDATION, TEST }
    public record Row(String studentId, LocalDate cutoff, LocalDate outcome, Split split,
                      double attendance, double lateness, double grade, double futureGrade) {
        public Row {
            if (studentId == null || !studentId.matches("SYN-[0-9]{4}") || cutoff == null || outcome == null || split == null
                    || !outcome.isAfter(cutoff) || !valid(attendance, 1) || !valid(lateness, 1)
                    || lateness > attendance || !valid(grade, 20) || !valid(futureGrade, 20)) {
                throw new IllegalArgumentException("Fila sintética inválida");
            }
        }
        public double[] features() { return new double[]{attendance, lateness, grade}; }
    }
    private static boolean valid(double value, double max) { return Double.isFinite(value) && value >= 0 && value <= max; }
    private static double clamp(double x, double low, double high) { return Math.max(low, Math.min(high, x)); }
    private static double round(double x) { return Math.round(x * 10000.0) / 10000.0; }
    private AcademicDataset() { }

    public static List<Row> generate(long seed) {
        Random random = new Random(seed);
        List<Row> rows = new ArrayList<>();
        int id = 1;
        int[] sizes = {360, 120, 120};
        LocalDate[] starts = {LocalDate.of(2026, 3, 1), LocalDate.of(2026, 6, 1), LocalDate.of(2026, 8, 1)};
        for (Split split : Split.values()) {
            for (int i = 0; i < sizes[split.ordinal()]; i++) {
                double engagement = random.nextDouble();
                double attendance = round(clamp(0.48 + 0.48 * engagement + 0.09 * random.nextGaussian(), 0, 1));
                double lateness = round(clamp(0.32 * (1 - engagement) + 0.07 * random.nextGaussian(), 0, attendance));
                double grade = round(clamp(7 + 11 * engagement + 2.3 * random.nextGaussian(), 0, 20));
                double future = round(clamp(1.8 + 0.72 * grade + 4.1 * attendance - 3.2 * lateness + 1.8 * random.nextGaussian(), 0, 20));
                LocalDate cutoff = starts[split.ordinal()].plusDays(i * 28L / sizes[split.ordinal()]);
                rows.add(new Row(String.format(java.util.Locale.ROOT, "SYN-%04d", id++), cutoff, cutoff.plusDays(14), split,
                        attendance, lateness, grade, future));
            }
        }
        validatePartitions(rows);
        return List.copyOf(rows);
    }
    public static void validatePartitions(List<Row> rows) {
        var ids = new java.util.HashSet<String>();
        for (Row row : rows) if (!ids.add(row.studentId())) throw new IllegalArgumentException("ID duplicado");
        for (int i = 0; i < Split.values().length - 1; i++) {
            Split a = Split.values()[i], b = Split.values()[i + 1];
            LocalDate last = rows.stream().filter(r -> r.split() == a).map(Row::outcome).max(LocalDate::compareTo).orElseThrow();
            LocalDate next = rows.stream().filter(r -> r.split() == b).map(Row::cutoff).min(LocalDate::compareTo).orElseThrow();
            if (!last.isBefore(next)) throw new IllegalArgumentException("Fuga temporal entre particiones");
        }
    }
    public static void write(Path file, List<Row> rows) throws IOException {
        validatePartitions(rows);
        Files.createDirectories(file.toAbsolutePath().getParent());
        StringBuilder csv = new StringBuilder(HEADER).append('\n');
        for (Row r : rows) csv.append(String.join(",", r.studentId(), r.cutoff().toString(), r.outcome().toString(),
                r.split().name(), Double.toString(r.attendance()), Double.toString(r.lateness()),
                Double.toString(r.grade()), Double.toString(r.futureGrade()))).append('\n');
        Files.writeString(file, csv, StandardCharsets.UTF_8);
    }
    public static List<Row> read(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !HEADER.equals(lines.getFirst())) throw new IllegalArgumentException("Cabecera CSV no válida");
        List<Row> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String[] c = lines.get(i).split(",", -1);
            try {
                if (c.length != 8) throw new IllegalArgumentException("8 campos requeridos");
                rows.add(new Row(c[0], LocalDate.parse(c[1]), LocalDate.parse(c[2]), Split.valueOf(c[3]),
                        Double.parseDouble(c[4]), Double.parseDouble(c[5]), Double.parseDouble(c[6]), Double.parseDouble(c[7])));
            } catch (RuntimeException e) { throw new IllegalArgumentException("CSV inválido, línea " + (i+1), e); }
        }
        validatePartitions(rows);
        return List.copyOf(rows);
    }
}
