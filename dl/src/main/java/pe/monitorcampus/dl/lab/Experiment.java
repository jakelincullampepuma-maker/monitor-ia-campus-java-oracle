package pe.monitorcampus.dl.lab;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import pe.monitorcampus.dl.InferenceResult;
import pe.monitorcampus.dl.onnx.OnnxExecutionException;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.*;

/** Posee una sesión, serializa su uso y limita los diagnósticos a códigos sin detalles locales. */
final class Experiment<I, O> {
    @FunctionalInterface
    interface Opener<I, O> {
        Session<I, O> open() throws IOException;
    }

    record Session<I, O>(Function<I, InferenceResult<O>> infer, AutoCloseable resource) {
        Session {
            Objects.requireNonNull(infer);
            Objects.requireNonNull(resource);
        }

        static <I, O> Session<I, O> stateless(Function<I, InferenceResult<O>> infer) {
            return new Session<>(infer, () -> {});
        }
    }

    static final class OpenFailure extends IOException {
        private final Issue issue;

        OpenFailure(Issue issue) {
            this.issue = issue;
        }
    }

    private final Component component;
    private Session<I, O> session;
    private State state = State.NOT_LOADED;
    private Issue issue = Issue.NONE;
    private boolean sealed;

    Experiment(Component component) {
        this.component = component;
    }

    synchronized Status status() {
        return SyntheticLaboratory.status(component, state, issue);
    }

    synchronized Status open(Opener<I, O> opener) {
        if (sealed || session != null || issue == Issue.CLOSE_ERROR) {
            return status();
        }
        try {
            session = Objects.requireNonNull(opener.open());
            state = State.READY;
            issue = Issue.NONE;
        } catch (OpenFailure failure) {
            unavailable(failure.issue);
        } catch (NoSuchFileException failure) {
            unavailable(Issue.MISSING_RESOURCE);
        } catch (OnnxExecutionException failure) {
            unavailable(failure.stage() == OnnxExecutionException.Stage.ENGINE_UNAVAILABLE
                    ? Issue.ENGINE_UNAVAILABLE : Issue.INVALID_RESOURCE);
        } catch (IOException failure) {
            unavailable(Issue.INVALID_RESOURCE);
        } catch (IllegalArgumentException | SecurityException failure) {
            unavailable(Issue.INVALID_CONFIGURATION);
        } catch (LinkageError failure) {
            unavailable(Issue.ENGINE_UNAVAILABLE);
        } catch (RuntimeException failure) {
            unavailable(Issue.INFERENCE_ERROR);
        }
        return status();
    }

    synchronized InferenceResult<O> run(Supplier<I> sample) {
        if (session == null) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.UNAVAILABLE, 0);
        }
        long start = System.nanoTime();
        try {
            return Objects.requireNonNull(session.infer().apply(sample.get()));
        } catch (RuntimeException | LinkageError failure) {
            return new InferenceResult.Failure<>(InferenceResult.FailureReason.INFERENCE_ERROR,
                    System.nanoTime() - start);
        }
    }

    synchronized Status close(boolean seal) {
        sealed |= seal;
        var current = session;
        session = null;
        state = State.CLOSED;
        if (current != null) {
            try {
                current.resource().close();
            } catch (Exception | LinkageError failure) {
                if (failure instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                issue = Issue.CLOSE_ERROR;
            }
        }
        return status();
    }

    private void unavailable(Issue reason) {
        issue = reason;
        state = State.UNAVAILABLE;
    }
}
