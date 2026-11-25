package pe.monitorcampus.dl.desktop;

import pe.monitorcampus.dl.lab.VoskLaboratory;

public final class SwingVoiceLaboratory {
    private SwingVoiceLaboratory() {}

    public static void main(String[] args) {
        SwingLaboratory.start(args, VoskLaboratory::openCatalog);
    }
}
