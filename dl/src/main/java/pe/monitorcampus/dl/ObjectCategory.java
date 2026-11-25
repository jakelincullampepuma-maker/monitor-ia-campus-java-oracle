package pe.monitorcampus.dl;

/** Únicas categorías que entrega el experimento, con índices COCO de base cero. */
public enum ObjectCategory {
    SPORTS_BALL(32),
    BOTTLE(39),
    CUP(41);

    private final int classIndex;

    ObjectCategory(int classIndex) {
        this.classIndex = classIndex;
    }

    public int classIndex() {
        return classIndex;
    }
}
