package pe.monitorcampus.dl.onnx;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/** Demostración explícita y medición local del fixture ONNX test_add. */
public final class OnnxAddDemo {
    private static final int WARMUP = 10;
    private static final int SAMPLES = 100;
    private static final double ABSOLUTE_TOLERANCE = 1e-6;

    private OnnxAddDemo() {}

    public static void main(String[] args) throws java.io.IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Provide the local path to the verified test_add .onnx file");
        }
        float[] x = new float[OnnxAddModel.ELEMENT_COUNT];
        float[] y = new float[x.length];
        float[] expected = new float[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = i;
            y[i] = 0.5f * i - 10;
            expected[i] = 1.5f * i - 10;
        }

        Path path = Path.of(args[0]);
        memory("before_open");
        long start = System.nanoTime();
        try (var model = OnnxAddModel.open(path)) {
            long loadNanos = System.nanoTime() - start;
            System.out.printf(Locale.ROOT, "engine=%s %s device=CPU model=test_add bytes=%d sha256=%s%n",
                    OnnxAddModel.ENGINE_NAME, model.engineVersion(), OnnxAddModel.MODEL_BYTES, OnnxAddModel.MODEL_SHA256);
            System.out.printf(Locale.ROOT, "java=%s os=%s arch=%s logical_processors=%d intra_threads=1 inter_threads=1%n",
                    System.getProperty("java.version"), System.getProperty("os.name"), System.getProperty("os.arch"),
                    Runtime.getRuntime().availableProcessors());
            memory("after_open");

            var first = model.infer(x, y);
            float[] observed = first.values();
            double maxError = check(observed, expected);
            memory("after_first");
            for (int i = 0; i < WARMUP; i++) {
                check(model.infer(x, y).values(), expected);
            }
            memory("after_warmup");

            long[] samples = new long[SAMPLES];
            for (int i = 0; i < samples.length; i++) {
                var result = model.infer(x, y);
                samples[i] = result.latencyNanos();
                maxError = Math.max(maxError, check(result.values(), expected));
            }
            memory("after_samples");

            System.out.println("input_shape=[3,4,5] dtype=FLOAT32 x[i]=i y[i]=0.5*i-10");
            System.out.println("expected=" + Arrays.toString(expected));
            System.out.println("observed=" + Arrays.toString(observed));
            System.out.printf(Locale.ROOT, "absolute_tolerance=%g maximum_absolute_error=%g verified_calls=%d%n",
                    ABSOLUTE_TOLERANCE, maxError, 1 + WARMUP + SAMPLES);
            System.out.printf(Locale.ROOT, "load_ms=%.6f first_inference_us=%.3f warmups=%d samples=%d%n",
                    loadNanos / 1_000_000.0, first.latencyNanos() / 1_000.0, WARMUP, SAMPLES);
            printStats(samples);
        }
        memory("after_close");
    }

    private static double check(float[] observed, float[] expected) {
        double maxError = 0;
        for (int i = 0; i < expected.length; i++) {
            double error = Math.abs((double) observed[i] - expected[i]);
            if (!(error <= ABSOLUTE_TOLERANCE)) {
                throw new IllegalStateException("Unexpected native result at index " + i + ": " + observed[i]);
            }
            maxError = Math.max(maxError, error);
        }
        return maxError;
    }

    private static void printStats(long[] samples) {
        Arrays.sort(samples);
        int middle = samples.length / 2;
        double median = (samples[middle - 1] + samples[middle]) / 2.0;
        double mean = Arrays.stream(samples).average().orElseThrow();
        int p95 = (int) Math.ceil(0.95 * samples.length) - 1;
        System.out.printf(Locale.ROOT, "warm_latency_us min=%.3f max=%.3f mean=%.3f median=%.3f p95=%.3f%n",
                samples[0] / 1_000.0, samples[samples.length - 1] / 1_000.0, mean / 1_000.0,
                median / 1_000.0, samples[p95] / 1_000.0);
    }

    private static void memory(String stage) {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        var operatingSystem = ManagementFactory.getOperatingSystemMXBean();
        long process = operatingSystem instanceof OperatingSystemMXBean extended
                ? extended.getCommittedVirtualMemorySize() : -1;
        System.out.printf(Locale.ROOT, "memory stage=%s heap_used_bytes=%d process_virtual_committed_bytes=%d%n",
                stage, heap, process);
    }
}
