package pe.monitorcampus.dl.onnx;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;
import pe.monitorcampus.dl.ObjectCategory;
import pe.monitorcampus.dl.RgbImage;
import pe.monitorcampus.dl.onnx.ObjectEvaluation.Reference;

import static pe.monitorcampus.dl.ObjectCategory.BOTTLE;
import static pe.monitorcampus.dl.ObjectCategory.CUP;
import static pe.monitorcampus.dl.ObjectCategory.SPORTS_BALL;

final class SyntheticObjects {
    record Scene(String name, BufferedImage image, List<Reference> labels) {
        RgbImage rgb() {
            int width = image.getWidth();
            int height = image.getHeight();
            int[] packed = image.getRGB(0, 0, width, height, null, 0, width);
            byte[] rgb = new byte[packed.length * 3];
            for (int i = 0; i < packed.length; i++) {
                rgb[3 * i] = (byte) (packed[i] >>> 16);
                rgb[3 * i + 1] = (byte) (packed[i] >>> 8);
                rgb[3 * i + 2] = (byte) packed[i];
            }
            return new RgbImage(width, height, rgb);
        }
    }

    private record Figure(ObjectCategory label, int x, int y, int width, int height, Color tint) {}

    private SyntheticObjects() {}

    static List<Scene> development() {
        return List.of(
                scene("dev-01", 360, 310, 1, false, figure(BOTTLE, 104, 40, 86, 229, 0xbedc87)),
                scene("dev-02", 460, 280, 0, false, figure(CUP, 82, 82, 135, 128, 0xb64250),
                        figure(SPORTS_BALL, 275, 102, 110, 110, 0xf1e7dd)),
                scene("dev-03", 306, 248, 2, false),
                scene("dev-04", 340, 332, 2, false, figure(SPORTS_BALL, 75, 82, 182, 182, 0xffe5c4)));
    }

    static List<Scene> test() {
        return List.of(
                firstTestScene(),
                scene("02-pelota", 360, 344, 1, false, figure(SPORTS_BALL, 81, 78, 185, 185, 0xdde5ed)),
                scene("03-taza", 380, 264, 2, false, figure(CUP, 113, 63, 151, 143, 0xe8b257)),
                scene("04-botella-y-taza", 530, 295, 0, false, figure(BOTTLE, 110, 28, 87, 213, 0xbce7d5),
                        figure(CUP, 317, 137, 117, 101, 0x6488c4)),
                scene("05-vacio", 432, 244, 2, false),
                scene("06-oclusion", 355, 329, 0, true, figure(BOTTLE, 124, 46, 93, 232, 0x8fbd8f)),
                scene("07-objetos-pequenos", 525, 343, 1, false, figure(CUP, 84, 85, 41, 37, 0x6eb5ac),
                        figure(SPORTS_BALL, 372, 218, 31, 31, 0xfaf0db)),
                scene("08-luz-baja", 328, 401, 3, false, figure(BOTTLE, 63, 118, 61, 168, 0x879da6),
                        figure(SPORTS_BALL, 174, 193, 112, 112, 0x97999e)));
    }

    static Scene firstTestScene() {
        return scene("01-botella", 418, 320, 0, false, figure(BOTTLE, 161, 43, 92, 236, 0x74b5cd));
    }

    private static Figure figure(ObjectCategory label, int x, int y, int width, int height, int rgb) {
        return new Figure(label, x, y, width, height, new Color(rgb));
    }

    private static Scene scene(String name, int width, int height, int style, boolean occluded, Figure... figures) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        List<Reference> labels = new ArrayList<>();
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            background(g, width, height, style);
            for (Figure figure : figures) {
                g.setColor(new Color(0, 0, 0, 50));
                g.fill(new Ellipse2D.Double(figure.x() - 6, figure.y() + figure.height() - 6,
                        figure.width() + 19, Math.max(7, figure.height() * 0.08)));
                draw(g, figure);
                labels.add(new Reference(figure.label(),
                        new BoundingBox(figure.x(), figure.y(), figure.width(), figure.height())));
            }
            if (occluded) {
                var object = figures[0];
                int left = object.x() - 23;
                int top = object.y() + object.height() * 3 / 5;
                g.setPaint(new GradientPaint(left, top, new Color(194, 170, 151), left + 120, top + 70,
                        new Color(128, 110, 102)));
                g.fillRoundRect(left, top, object.width() + 49, 55, 5, 5);
            }
        } finally {
            g.dispose();
        }
        return new Scene(name, image, List.copyOf(labels));
    }

    private static void background(Graphics2D g, int width, int height, int style) {
        Color[] walls = {new Color(0xdad9d0), new Color(0xaaca9e), new Color(0xe6d7ce), new Color(0x454954)};
        Color[] surfaces = {new Color(0x9f795b), new Color(0x769165), new Color(0xb09e92), new Color(0x413732)};
        int horizon = height * 2 / 3;
        g.setPaint(new GradientPaint(0, 0, walls[style].brighter(), width, horizon, walls[style]));
        g.fillRect(0, 0, width, height);
        g.setPaint(new GradientPaint(0, horizon, surfaces[style].brighter(), width, height, surfaces[style]));
        g.fillRect(0, horizon, width, height - horizon);
        g.setColor(new Color(25, 17, 9, 28));
        for (int y = horizon + 8; y < height; y += 13) {
            g.drawLine(0, y, width, y + 2);
        }
    }

    private static void draw(Graphics2D canvas, Figure figure) {
        Graphics2D g = (Graphics2D) canvas.create();
        try {
            g.translate(figure.x(), figure.y());
            g.scale(figure.width() / 100.0, figure.height() / 100.0);
            switch (figure.label()) {
                case SPORTS_BALL -> ball(g, figure.tint());
                case BOTTLE -> bottle(g, figure.tint());
                case CUP -> cup(g, figure.tint());
            }
        } finally {
            g.dispose();
        }
    }

    private static void ball(Graphics2D g, Color tint) {
        var circle = new Ellipse2D.Double(0, 0, 100, 100);
        g.clip(circle);
        g.setPaint(new RadialGradientPaint(37, 26, 72, new float[] {0, 0.60f, 1},
                new Color[] {Color.WHITE, tint, new Color(80, 82, 84)}));
        g.fill(circle);
        g.setStroke(new BasicStroke(1.15f));
        for (int i = 0; i < 5; i++) {
            double angle = -Math.PI / 2 + i * Math.PI * 2 / 5;
            double x = 50 + 45 * Math.cos(angle);
            double y = 49 + 45 * Math.sin(angle);
            g.setColor(new Color(73, 75, 82));
            g.drawLine((int) (47 + 17 * Math.cos(angle)), (int) (45 + 17 * Math.sin(angle)), (int) x, (int) y);
            g.setColor(new Color(35, 39, 47));
            g.fill(pentagon(x, y, 13, angle));
        }
        g.setPaint(new GradientPaint(34, 28, new Color(48, 51, 59), 66, 63, new Color(15, 19, 25)));
        g.fill(pentagon(47, 45, 17, -Math.PI / 2));
    }

    private static Path2D pentagon(double x, double y, double radius, double angle) {
        Path2D shape = new Path2D.Double();
        shape.moveTo(x + radius * Math.cos(angle), y + radius * Math.sin(angle));
        for (int i = 1; i < 5; i++) {
            double a = angle + i * Math.PI * 2 / 5;
            shape.lineTo(x + radius * Math.cos(a), y + radius * Math.sin(a));
        }
        shape.closePath();
        return shape;
    }

    private static void bottle(Graphics2D g, Color tint) {
        Path2D body = new Path2D.Double();
        body.moveTo(32, 7); body.lineTo(68, 7); body.lineTo(68, 18);
        body.curveTo(68, 23, 100, 25, 100, 36); body.lineTo(97, 91);
        body.curveTo(96, 103, 4, 103, 3, 91); body.lineTo(0, 36);
        body.curveTo(0, 25, 32, 23, 32, 18); body.closePath();
        g.setPaint(new GradientPaint(6, 20, tint.darker(), 75, 80, tint));
        g.fill(body);
        g.setColor(new Color(255, 255, 255, 152));
        g.fill(new RoundRectangle2D.Double(14, 33, 10, 51, 7, 7));
        g.setColor(new Color(42, 75, 99));
        g.fill(new RoundRectangle2D.Double(29, 0, 42, 10, 6, 4));
        g.setColor(new Color(232, 239, 235));
        g.fill(new RoundRectangle2D.Double(3, 44, 94, 24, 4, 4));
        g.setColor(new Color(59, 104, 129));
        g.fillRect(4, 47, 92, 5);
        g.fillRect(4, 62, 92, 3);
        g.setColor(new Color(41, 67, 92));
        g.setFont(g.getFont().deriveFont(java.awt.Font.BOLD, 12f));
        g.drawString("AGUA", 27, 61);
    }

    private static void cup(Graphics2D g, Color tint) {
        g.setStroke(new BasicStroke(8));
        g.setColor(tint.darker());
        g.draw(new Ellipse2D.Double(59, 32, 37, 47));
        var body = new RoundRectangle2D.Double(0, 12, 77, 88, 22, 25);
        g.setPaint(new GradientPaint(4, 12, tint.brighter(), 75, 92, tint.darker()));
        g.fill(body);
        g.setColor(tint.brighter());
        g.fill(new Ellipse2D.Double(0, 0, 77, 30));
        g.setColor(new Color(76, 49, 35));
        g.fill(new Ellipse2D.Double(5, 5, 67, 19));
        g.setColor(new Color(244, 220, 177, 110));
        g.fill(new Ellipse2D.Double(20, 9, 32, 6));
    }
}
