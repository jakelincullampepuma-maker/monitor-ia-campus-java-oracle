package pe.monitorcampus.dl.voice;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

final class WavAudio {
    static final int SAMPLE_RATE = 16000;
    static final int MAX_FILE_BYTES = 1_100_000;
    private static final int MAX_SECONDS = 10;
    private static final AudioFormat PCM = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    record Clip(byte[] pcm, double seconds) {}

    private WavAudio() {}

    static Clip read(Path file) throws IOException {
        Objects.requireNonNull(file, "wav");
        if (!Files.isRegularFile(file)) {
            throw new IOException("Expected a local WAV file below the size limit");
        }
        try (var input = Files.newInputStream(file)) {
            return read(input.readNBytes(MAX_FILE_BYTES + 1));
        }
    }

    static Clip read(byte[] wav) throws IOException {
        if (wav.length > MAX_FILE_BYTES) {
            throw new IOException("WAV exceeds the size limit");
        }
        try {
            var inputBytes = new BufferedInputStream(new ByteArrayInputStream(wav));
            var info = AudioSystem.getAudioFileFormat(inputBytes);
            if (info.getType() != AudioFileFormat.Type.WAVE) {
                throw new IOException("Expected a WAV container");
            }
            try (var input = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
                var format = input.getFormat();
                int frameSize = format.getFrameSize();
                double seconds = input.getFrameLength() / (double) format.getSampleRate();
                if (!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding()) || format.getChannels() != 1
                        || format.getSampleSizeInBits() != 16 || frameSize != 2 || format.isBigEndian()
                        || format.getSampleRate() < 16000 || format.getSampleRate() > 48000
                        || !(seconds > 0 && seconds <= MAX_SECONDS)
                        || wav.length < input.getFrameLength() * frameSize + 44) {
                    throw new IOException("Expected complete mono PCM16 WAV, 16–48 kHz, at most 10 seconds");
                }
                try (var converted = AudioSystem.getAudioInputStream(PCM, input)) {
                    byte[] audio = converted.readNBytes(SAMPLE_RATE * 2 * MAX_SECONDS + 2);
                    if (audio.length == 0 || audio.length > SAMPLE_RATE * 2 * MAX_SECONDS
                            || Math.abs(audio.length / 2.0 - seconds * SAMPLE_RATE) > 32) {
                        throw new IOException("Truncated or invalid WAV content");
                    }
                    return new Clip(audio, seconds);
                }
            }
        } catch (UnsupportedAudioFileException | IllegalArgumentException malformed) {
            throw new IOException("Cannot decode WAV", malformed);
        }
    }
}
