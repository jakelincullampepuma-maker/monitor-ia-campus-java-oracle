package pe.monitorcampus.dl.voice;

import java.text.Normalizer;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import pe.monitorcampus.dl.voice.VoiceRecognizer.Intent;

public final class SpanishCommands {
    private static final Pattern MARK = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATOR = Pattern.compile("[^a-z0-9]+");
    private static final Map<String, Intent> TERMS;

    static {
        Map<String, Intent> terms = new LinkedHashMap<>();
        add(terms, Intent.SHOW_COURSES, "mostrar mis cursos", "ver mis cursos", "consultar mis cursos");
        add(terms, Intent.SHOW_GRADES, "consultar mis notas", "ver mis notas", "mostrar mis notas");
        add(terms, Intent.SHOW_SCHEDULE, "ver mi horario", "mostrar mi horario", "consultar mi horario");
        add(terms, Intent.SHOW_ATTENDANCE, "ver mi asistencia", "mostrar mi asistencia", "consultar mi asistencia");
        add(terms, Intent.SHOW_RECOMMENDATIONS, "mostrar recomendaciones", "ver recomendaciones");
        add(terms, Intent.HELP, "ayuda", "necesito ayuda", "mostrar ayuda");
        TERMS = Collections.unmodifiableMap(terms);
    }

    private SpanishCommands() {}

    private static void add(Map<String, Intent> terms, Intent intent, String... phrases) {
        for (String phrase : phrases) {
            terms.put(phrase, intent);
        }
    }

    public static List<String> vocabulary() {
        return List.copyOf(TERMS.keySet());
    }

    public static String normalize(String text) {
        String lower = Objects.requireNonNull(text, "text").toLowerCase(Locale.ROOT);
        String base = MARK.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
        return SEPARATOR.matcher(base).replaceAll(" ").strip();
    }

    public static Intent interpret(String transcript) {
        return TERMS.getOrDefault(normalize(transcript), Intent.UNKNOWN);
    }
}
