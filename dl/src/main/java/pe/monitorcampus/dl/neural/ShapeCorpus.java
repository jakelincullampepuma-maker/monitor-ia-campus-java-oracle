package pe.monitorcampus.dl.neural;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

final class ShapeCorpus {
    enum Split {
        TRAIN(0, 24, 661), VALIDATION(100, 8, 662), TEST(200, 12, 663);

        final int first;
        final int families;
        final long seed;

        Split(int first, int families, long seed) {
            this.first = first;
            this.families = families;
            this.seed = seed;
        }
    }

    record Sample(String id, int family, Optional<ShapeNetwork.Figure> label, BufferedImage image) {}
    private record Style(int background, int foreground, double rotation, double aspect, int noise) {}

    private ShapeCorpus() {}

    static Sample firstTestSample() {
        var split = Split.TEST;
        var random = new Random(split.seed);
        var label = ShapeNetwork.Figure.values()[0];
        return draw(split.first + "-" + label.name() + "-0", split.first, Optional.of(label), style(random), random, false);
    }

    static List<Sample> create(Split split) {
        Random random = new Random(split.seed);
        List<Sample> images = new ArrayList<>();
        for (int i = 0; i < split.families; i++) {
            Style style = style(random);
            int family = split.first + i;
            for (var label : ShapeNetwork.Figure.values()) {
                for (int variant = 0; variant < 2; variant++) {
                    boolean difficult = split == Split.TEST && i >= 9;
                    images.add(draw(family + "-" + label.name() + "-" + variant, family, Optional.of(label), style, random, difficult));
                }
            }
        }
        if (split == Split.TEST) {
            for (int i = 0; i < 6; i++) {
                images.add(draw("ambiguo-" + i, 230 + i, Optional.empty(),
                        new Style(205, 62, i * 0.21, 1, 65), random, false));
            }
        }
        return List.copyOf(images);
    }

    private static Style style(Random random) {
        return new Style(155 + random.nextInt(90), 22 + random.nextInt(83), random.nextDouble() * Math.PI,
                0.88 + random.nextDouble() * 0.24, 45 + random.nextInt(100));
    }

    private static Sample draw(String id, int family, Optional<ShapeNetwork.Figure> label, Style style,
                               Random random, boolean difficult) {
        int width = 64 + random.nextInt(13);
        int height = 64 + random.nextInt(13);
        double size = difficult ? 16 + random.nextDouble() * 8 : 23 + random.nextDouble() * 21;
        double x = width / 2.0 + random.nextInt(15) - 7;
        double y = height / 2.0 + random.nextInt(15) - 7;
        double rotation = style.rotation() + random.nextDouble() * 0.35;
        var image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(gray(style.background()));
            g.fillRect(0, 0, width, height);
            g.setColor(gray(style.foreground()));
            var transform = AffineTransform.getTranslateInstance(x, y);
            transform.rotate(rotation);
            transform.scale(size * style.aspect(), size);
            g.fill(transform.createTransformedShape(outline(label)));
        } finally {
            g.dispose();
        }
        var raster = image.getRaster();
        for (int i = 0; i < style.noise(); i++) {
            int px = random.nextInt(width);
            int py = random.nextInt(height);
            int delta = random.nextInt(difficult ? 80 : 28) - (difficult ? 40 : 14);
            raster.setSample(px, py, 0, Math.clamp(raster.getSample(px, py, 0) + delta, 0, 255));
        }
        return new Sample(id, family, label, image);
    }

    private static Shape outline(Optional<ShapeNetwork.Figure> label) {
        if (label.isEmpty()) {
            return new RoundRectangle2D.Double(-0.5, -0.5, 1, 1, 0.62, 0.62);
        }
        return switch (label.orElseThrow()) {
            case CIRCULO -> new Ellipse2D.Double(-0.5, -0.5, 1, 1);
            case TRIANGULO -> polygon(3, 0.59);
            case CUADRADO -> polygon(4, 0.66);
        };
    }

    private static Shape polygon(int sides, double radius) {
        var path = new Path2D.Double();
        path.moveTo(0, -radius);
        for (int i = 1; i < sides; i++) {
            double angle = 2 * Math.PI * i / sides - Math.PI / 2;
            path.lineTo(radius * Math.cos(angle), radius * Math.sin(angle));
        }
        path.closePath();
        return path;
    }

    private static Color gray(int value) {
        return new Color(value, value, value);
    }
}
