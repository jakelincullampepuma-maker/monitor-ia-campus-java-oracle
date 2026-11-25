package pe.monitorcampus.dl.desktop;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Component;

final class Catalog {
    record Sample(String id, String title, String expected, String phrase) {
        @Override
        public String toString() {
            return title;
        }
    }

    private static final Map<Component, List<Sample>> DATA = Map.of(
            Component.YUNET, List.of(sample("01-rostro", "Un rostro ilustrado", "1 rostro"),
                    sample("02-sin-rostro", "Control sin rostro", "0 rostros"),
                    sample("03-dos-rostros", "Dos rostros ilustrados", "2 rostros"),
                    sample("04-parcial", "Rostro parcial", "1 rostro parcial")),
            Component.EMOSCAN, List.of(sample("200-smile-0", "Sonrisa dibujada", "SMILE"),
                    sample("200-frown-0", "Ceño dibujado", "FROWN"),
                    sample("200-neutral-0", "Trazo neutro", "NEUTRAL"),
                    sample("208-smile-1", "Sonrisa sutil · caso difícil", "SMILE"),
                    sample("209-ambiguous", "Trazos ambiguos", "ABSTENCIÓN"),
                    sample("210-no_face", "Control sin rostro", "ABSTENCIÓN")),
            Component.YOLOX_S, List.of(sample("01-botella", "Botella", "Botella"),
                    sample("02-pelota", "Pelota", "Pelota"), sample("03-taza", "Taza", "Taza"),
                    sample("04-botella-y-taza", "Botella y taza", "Botella, taza"),
                    sample("05-vacio", "Escena vacía", "Sin objetos"), sample("06-oclusion", "Oclusión", "Botella"),
                    sample("07-objetos-pequenos", "Objetos pequeños", "Taza, pelota"),
                    sample("08-luz-baja", "Iluminación baja", "Botella, pelota")),
            Component.VOICE, List.of(
                    voice("01-cursos", "Mostrar mis cursos", "SHOW_COURSES", "mostrar mis cursos"),
                    voice("02-cursos", "Ver mis cursos", "SHOW_COURSES", "ver mis cursos"),
                    voice("03-notas", "Consultar mis notas", "SHOW_GRADES", "consultar mis notas"),
                    voice("04-notas", "Variante de notas", "SHOW_GRADES", "ver mis notas"),
                    voice("05-horario", "Ver mi horario", "SHOW_SCHEDULE", "ver mi horario"),
                    voice("06-horario", "Variante de horario", "SHOW_SCHEDULE", "mostrar mi horario"),
                    voice("07-asistencia", "Ver mi asistencia", "SHOW_ATTENDANCE", "ver mi asistencia"),
                    voice("08-asistencia", "Variante de asistencia", "SHOW_ATTENDANCE", "mostrar mi asistencia"),
                    voice("09-recomendaciones", "Mostrar recomendaciones", "SHOW_RECOMMENDATIONS", "mostrar recomendaciones"),
                    voice("10-recomendaciones", "Ver recomendaciones", "SHOW_RECOMMENDATIONS", "ver recomendaciones"),
                    voice("11-ayuda", "Ayuda", "HELP", "ayuda"), voice("12-ayuda", "Pedir ayuda", "HELP", "necesito ayuda"),
                    voice("13-desconocido", "Frase desconocida", "UNKNOWN", "encender la luz"),
                    voice("14-incompleto", "Frase incompleta", "UNKNOWN", "mostrar mis"),
                    voice("15-ambiguo", "Comando ambiguo", "UNKNOWN", "ver mis cursos y ver mis notas"),
                    voice("16-silencio", "Control de silencio", "UNKNOWN", ""),
                    voice("17-ruido", "Control de ruido", "UNKNOWN", "")),
            Component.FIGURES, List.of(sample("200-CIRCULO-0", "Círculo", "CIRCULO"),
                    sample("200-TRIANGULO-0", "Triángulo", "TRIANGULO"),
                    sample("200-CUADRADO-0", "Cuadrado", "CUADRADO"),
                    sample("208-CUADRADO-0", "Cuadrado · fallo del comparador", "CUADRADO"),
                    sample("209-TRIANGULO-0", "Triángulo · fallo del comparador", "TRIANGULO"),
                    sample("ambiguo-0", "Figura ambigua", "AMBIGUO")));

    private Catalog() {}

    static List<Sample> configured(Component component, String selection) {
        var available = DATA.get(component);
        if (selection == null) {
            return available;
        }
        var indexed = available.stream().collect(Collectors.toMap(Sample::id, sample -> sample));
        var ids = List.of(selection.split(",", -1)).stream().map(String::strip).toList();
        if (ids.stream().anyMatch(id -> !indexed.containsKey(id)) || ids.size() != ids.stream().distinct().count()) {
            throw new IllegalArgumentException("Catálogo no válido para " + component);
        }
        return ids.stream().map(indexed::get).toList();
    }

    private static Sample sample(String id, String title, String expected) {
        return new Sample(id, title, expected, "");
    }

    private static Sample voice(String id, String title, String expected, String phrase) {
        return new Sample(id, title, expected, phrase);
    }
}
