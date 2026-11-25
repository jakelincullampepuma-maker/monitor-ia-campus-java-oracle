package pe.monitorcampus.dl.desktop;

/** Transiciones de la ventana, confinadas al hilo de eventos. */
final class TaskState {
    enum Close { START, DEFER, ALREADY }

    private boolean busy;
    private boolean closing;

    boolean start() {
        if (busy || closing) {
            return false;
        }
        busy = true;
        return true;
    }

    Close requestClose() {
        if (closing) {
            return Close.ALREADY;
        }
        closing = true;
        return busy ? Close.DEFER : Close.START;
    }

    boolean complete() {
        busy = false;
        return closing;
    }

    boolean locked() {
        return busy || closing;
    }

    boolean closing() {
        return closing;
    }
}
