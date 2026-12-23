package library.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.Icon;

/** The open-book mark shared by the sidebar and window icons. */
final class BookMark {
    static final List<Integer> SIZES = List.of(16, 24, 32, 48, 64, 128, 256);

    private BookMark() { }

    static Icon sidebar() {
        return new Icon() {
            public int getIconWidth() { return 32; }
            public int getIconHeight() { return 32; }
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D canvas = (Graphics2D) graphics.create();
                canvas.translate(x, y);
                draw(canvas);
                canvas.dispose();
            }
        };
    }

    static BufferedImage render(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D canvas = image.createGraphics();
        canvas.scale(size / 32.0, size / 32.0);
        draw(canvas);
        canvas.dispose();
        return image;
    }

    private static void draw(Graphics2D canvas) {
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        canvas.setColor(new Color(38, 85, 63));
        canvas.fillRoundRect(0, 0, 32, 32, 9, 9);

        Path2D pages = new Path2D.Double();
        pages.moveTo(16, 11);
        pages.curveTo(13, 8, 9, 7.5, 5.5, 8.5);
        pages.lineTo(5.5, 22);
        pages.curveTo(9.5, 21, 13, 22, 16, 24.5);
        pages.curveTo(19, 22, 22.5, 21, 26.5, 22);
        pages.lineTo(26.5, 8.5);
        pages.curveTo(23, 7.5, 19, 8, 16, 11);
        pages.closePath();
        canvas.setColor(PremiumStyle.MINT);
        canvas.setStroke(new BasicStroke(1.55f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        canvas.draw(pages);
        canvas.drawLine(16, 11, 16, 24);
        canvas.drawLine(9, 13, 12, 14);
        canvas.drawLine(9, 17, 12, 18);
        canvas.drawLine(20, 14, 23, 13);
        canvas.drawLine(20, 18, 23, 17);
    }
}
