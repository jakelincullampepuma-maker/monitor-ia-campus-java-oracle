package pe.monitorcampus.dl.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import pe.monitorcampus.dl.BoundingBox;

final class Drawing {
    record Mark(BoundingBox box, String caption) {}

    private Drawing() {}

    static BufferedImage annotate(BufferedImage source, List<Mark> marks) {
        var image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, null);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setStroke(new BasicStroke(2));
            for (var mark : marks) {
                var box = mark.box();
                graphics.setColor(new Color(105, 231, 192));
                graphics.drawRect(box.x(), box.y(), box.width() - 1, box.height() - 1);
                int y = Math.max(14, box.y() - 1);
                int textWidth = graphics.getFontMetrics().stringWidth(mark.caption()) + 8;
                int x = Math.min(box.x(), Math.max(0, image.getWidth() - textWidth));
                graphics.setColor(new Color(12, 45, 57));
                graphics.fillRect(x, y - 14, textWidth, 15);
                graphics.setColor(Color.WHITE);
                graphics.drawString(mark.caption(), x + 4, y - 3);
            }
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
