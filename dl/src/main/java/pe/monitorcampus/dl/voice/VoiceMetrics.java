package pe.monitorcampus.dl.voice;

final class VoiceMetrics {
    private VoiceMetrics() {}

    static String[] words(String text) {
        String normalized = SpanishCommands.normalize(text);
        return normalized.isEmpty() ? new String[0] : normalized.split(" ");
    }

    static int wordEdits(String[] expected, String[] actual) {
        int[] previous = new int[actual.length + 1];
        for (int j = 0; j <= actual.length; j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= expected.length; i++) {
            int[] current = new int[actual.length + 1];
            current[0] = i;
            for (int j = 1; j <= actual.length; j++) {
                int cost = expected[i - 1].equals(actual[j - 1]) ? 0 : 1;
                current[j] = Math.min(previous[j - 1] + cost, 1 + Math.min(previous[j], current[j - 1]));
            }
            previous = current;
        }
        return previous[actual.length];
    }
}
