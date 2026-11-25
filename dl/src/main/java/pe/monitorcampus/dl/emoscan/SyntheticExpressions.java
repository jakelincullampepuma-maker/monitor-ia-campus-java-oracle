package pe.monitorcampus.dl.emoscan;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import pe.monitorcampus.dl.EmotionCandidate.Expression;
import pe.monitorcampus.dl.SyntheticImage;

/** Ilustraciones propias con familias visuales separadas por partición. */
final class SyntheticExpressions {
    enum Split {
        TRAIN(0, 18, 401), VALIDATION(100, 6, 402), TEST(200, 9, 413);

        final int firstFamily;
        final int families;
        final long seed;

        Split(int firstFamily, int families, long seed) {
            this.firstFamily = firstFamily;
            this.families = families;
            this.seed = seed;
        }
    }

    enum Kind {
        LABELLED, AMBIGUOUS, PARTIAL, NO_FACE
    }

    record Sample(String id, int family, SyntheticImage image, Optional<Expression> label, Kind kind) {}
    private record Style(int canvasWidth, int canvasHeight, int width, int height, int tone, int background,
                         int lighting, double stroke, double eyeSize, double mouthWidth) {}

    private SyntheticExpressions() {}

    static Sample firstTestSample() {
        var split = Split.TEST;
        var random = new Random(split.seed);
        return labelled(split.firstFamily, style(random), random, Expression.values()[0], 0, false);
    }

    static List<Sample> generate(Split split) {
        Random random = new Random(split.seed);
        List<Sample> samples = new ArrayList<>();
        for (int group = 0; group < split.families; group++) {
            int family = split.firstFamily + group;
            Style style = style(random);
            for (Expression label : Expression.values()) {
                for (int variant = 0; variant < 3; variant++) {
                    // Familias de prueba de trazo sutil, declaradas antes de entrenar.
                    boolean faint = split == Split.TEST && group >= 6 && variant >= 1;
                    samples.add(labelled(family, style, random, label, variant, faint));
                }
            }
        }
        if (split != Split.TRAIN) {
            for (int i = 0; i < 4; i++) {
                for (Kind kind : List.of(Kind.AMBIGUOUS, Kind.PARTIAL, Kind.NO_FACE)) {
                    int family = split.firstFamily + split.families + i;
                    samples.add(render(family + "-" + kind.name().toLowerCase(java.util.Locale.ROOT), family,
                            style(random), random, 4.0, 4.0, Optional.empty(), kind));
                }
            }
        }
        return List.copyOf(samples);
    }

    private static Sample labelled(int family, Style style, Random random, Expression label, int variant, boolean faint) {
        double strength = 3.0 + 2.0 * random.nextDouble();
        double subtle = 0.75 + 1.0 * random.nextDouble();
        double mouth = switch (label) {
            case SMILE -> faint ? subtle : strength;
            case FROWN -> -(variant * 1.35) + random.nextDouble() * 0.3;
            case NEUTRAL -> (random.nextDouble() - 0.5) * 1.7;
        };
        double brow = label == Expression.FROWN ? (faint ? subtle : strength)
                : (random.nextDouble() - 0.5) * 1.3;
        String id = family + "-" + label.name().toLowerCase(java.util.Locale.ROOT) + "-" + variant;
        return render(id, family, style, random, mouth, brow, Optional.of(label), Kind.LABELLED);
    }

    private static Style style(Random random) {
        return new Style(92 + random.nextInt(25), 90 + random.nextInt(25), 49 + random.nextInt(20),
                53 + random.nextInt(22), 169 + random.nextInt(39), 36 + random.nextInt(51),
                8 + random.nextInt(19), 1.6 + random.nextDouble() * 0.7, 3.0 + random.nextDouble() * 1.5,
                19.5 + random.nextDouble() * 2.5);
    }

    private static Sample render(String id, int family, Style style, Random random, double mouth, double brow,
                                 Optional<Expression> label, Kind kind) {
        int width = style.canvasWidth();
        int height = style.canvasHeight();
        var image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, gray(style.background()), width, height, gray(style.background() + 14)));
            g.fillRect(0, 0, width, height);
            if (kind == Kind.NO_FACE) {
                g.setColor(gray(189));
                g.fillRect(12, 15, 31, 38);
                g.setColor(gray(110));
                g.fillOval(52, 31, 28, 42);
            } else {
                int faceWidth = style.width() + random.nextInt(7) - 3;
                int faceHeight = style.height() + random.nextInt(7) - 3;
                int x = kind == Kind.PARTIAL ? -faceWidth / 3 : (width - faceWidth) / 2 + random.nextInt(13) - 6;
                int y = (height - faceHeight) / 2 + random.nextInt(9) - 4;
                g.translate(x, y);
                g.scale(faceWidth / 48.0, faceHeight / 48.0);
                drawFace(g, style, mouth, brow);
            }
        } finally {
            g.dispose();
        }
        byte[] pixels = new byte[width * height];
        var raster = image.getRaster();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = (byte) raster.getSample(x, y, 0);
            }
        }
        return new Sample(id, family, new SyntheticImage(width, height, pixels), label, kind);
    }

    private static void drawFace(Graphics2D g, Style style, double mouth, double brow) {
        g.setPaint(new GradientPaint(3, 4, gray(style.tone() + style.lighting()), 45, 44,
                gray(style.tone() - style.lighting())));
        g.fill(new Ellipse2D.Double(0, 0, 48, 48));
        g.setColor(gray(24));
        g.setStroke(new BasicStroke((float) style.stroke(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(11, 13, 20.5, 13 + brow));
        g.draw(new Line2D.Double(37, 13, 27.5, 13 + brow));
        g.fill(new Ellipse2D.Double(15 - style.eyeSize() / 2, 22, style.eyeSize(), 2.8));
        g.fill(new Ellipse2D.Double(33 - style.eyeSize() / 2, 22, style.eyeSize(), 2.8));
        g.draw(new QuadCurve2D.Double(24 - style.mouthWidth() / 2, 35, 24, 35 + 2 * mouth,
                24 + style.mouthWidth() / 2, 35));
    }

    private static Color gray(int component) {
        return new Color(component, component, component);
    }

}
