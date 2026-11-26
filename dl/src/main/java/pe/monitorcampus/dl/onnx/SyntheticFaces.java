package pe.monitorcampus.dl.onnx;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.SyntheticImage;

/** Ilustraciones procedurales. Las referencias se calculan antes de ejecutar el detector. */
final class SyntheticFaces {
    record Scene(String name, BufferedImage image, List<BoundingBox> reference) {}
    private record Head(int x, int y, int width, int height, int tone) {}

    private SyntheticFaces() {}

    static List<Scene> scenes() {
        return List.of(
                firstScene(),
                scene("02-sin-rostro", 360, 220),
                scene("03-dos-rostros", 560, 285,
                        new Head(78, 48, 144, 194, 184), new Head(357, 52, 131, 185, 207)),
                scene("04-parcial", 280, 340, new Head(-45, 52, 161, 219, 192)));
    }

    static Scene firstScene() {
        return scene("01-rostro", 320, 380, new Head(87, 62, 146, 202, 198));
    }

    static SyntheticImage raster(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (image.getRaster().getNumBands() != 1 || image.getSampleModel().getSampleSize(0) != 8) {
            throw new IllegalArgumentException("Expected an 8-bit grayscale synthetic image");
        }
        byte[] pixels = new byte[Math.multiplyExact(width, height)];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = (byte) image.getRaster().getSample(x, y, 0);
            }
        }
        return new SyntheticImage(width, height, pixels);
    }

    private static Scene scene(String name, int width, int height, Head... heads) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        List<BoundingBox> references = new ArrayList<>();
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, gray(85), width, height, gray(148)));
            g.fillRect(0, 0, width, height);
            if (heads.length == 0) {
                g.setColor(gray(175));
                g.fillRect(42, 50, 88, 106);
                g.setColor(gray(115));
                g.fillOval(200, 46, 96, 93);
            }
            for (Head head : heads) {
                drawHead(g, head);
                int left = Math.max(0, head.x() + (int) Math.floor(head.width() * 0.13));
                int top = Math.max(0, head.y() + (int) Math.floor(head.height() * 0.17));
                int right = Math.min(width, head.x() + (int) Math.ceil(head.width() * 0.87));
                int bottom = Math.min(height, head.y() + (int) Math.ceil(head.height() * 0.98));
                references.add(new BoundingBox(left, top, right - left, bottom - top));
            }
        } finally {
            g.dispose();
        }
        return new Scene(name, image, List.copyOf(references));
    }

    private static void drawHead(Graphics2D canvas, Head head) {
        Graphics2D g = (Graphics2D) canvas.create();
        try {
            g.translate(head.x(), head.y());
            g.scale(head.width() / 100.0, head.height() / 130.0);
            int tone = head.tone();
            g.setPaint(new GradientPaint(0, 125, gray(96), 90, 180, gray(46)));
            g.fill(new Ellipse2D.Double(-29, 122, 158, 78));
            g.setColor(gray(tone - 35));
            g.fill(new Ellipse2D.Double(35, 100, 30, 39));
            g.setColor(gray(43));
            g.fill(new Ellipse2D.Double(9, 0, 82, 104));
            g.setColor(gray(tone - 23));
            g.fill(new Ellipse2D.Double(8, 60, 13, 24));
            g.fill(new Ellipse2D.Double(79, 60, 13, 24));

            g.setPaint(new GradientPaint(22, 35, gray(tone + 22), 83, 113, gray(tone - 38)));
            Path2D face = new Path2D.Double();
            face.moveTo(17, 37);
            face.curveTo(28, 12, 72, 14, 84, 38);
            face.curveTo(94, 67, 80, 105, 64, 119);
            face.curveTo(55, 130, 44, 130, 35, 121);
            face.curveTo(16, 104, 8, 70, 17, 37);
            face.closePath();
            g.fill(face);

            g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(gray(73));
            g.drawArc(23, 49, 21, 9, 22, 144);
            g.drawArc(56, 48, 21, 9, 16, 144);
            drawEye(g, 24, 61);
            drawEye(g, 56, 60);

            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(gray(tone - 36));
            Path2D nose = new Path2D.Double();
            nose.moveTo(52, 64);
            nose.curveTo(52, 74, 56, 84, 55, 88);
            nose.curveTo(53, 91, 46, 91, 43, 87);
            g.draw(nose);
            g.setColor(gray(tone - 52));
            g.fill(new Ellipse2D.Double(43, 86, 3, 2));
            g.fill(new Ellipse2D.Double(52, 86, 3, 2));
            g.setColor(gray(tone - 49));
            g.fill(new Ellipse2D.Double(38, 99, 24, 8));
            g.setColor(gray(tone + 12));
            g.drawArc(40, 98, 20, 6, 200, 143);
            g.setColor(gray(tone - 22));
            g.drawArc(41, 108, 18, 5, 193, 154);
        } finally {
            g.dispose();
        }
    }

    private static void drawEye(Graphics2D g, int x, int y) {
        g.setColor(gray(89));
        g.fill(new Ellipse2D.Double(x, y, 20, 8));
        g.setColor(gray(225));
        g.fill(new Ellipse2D.Double(x + 1, y + 1, 18, 6));
        g.setColor(gray(59));
        g.fill(new Ellipse2D.Double(x + 7, y, 7, 8));
        g.setColor(gray(25));
        g.fill(new Ellipse2D.Double(x + 9, y + 2, 4, 4));
        g.setColor(gray(238));
        g.fill(new Ellipse2D.Double(x + 9, y + 1, 2, 2));
    }

    private static Color gray(int value) {
        return new Color(value, value, value);
    }
}
