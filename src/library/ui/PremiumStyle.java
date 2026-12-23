package library.ui;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;

/** Small dependency-free visual vocabulary shared by the desktop screens. */
final class PremiumStyle {
    static boolean dark;
    static final Color INK = new Color(15, 36, 30);
    static final Color MINT = new Color(177, 229, 203);
    static Color background() { return dark ? new Color(18, 25, 23) : new Color(235, 241, 234); }
    static Color surface() { return dark ? new Color(28, 37, 33) : new Color(251, 251, 244); }
    static Color text() { return dark ? new Color(232, 240, 234) : new Color(26, 46, 36); }
    static Color muted() { return dark ? new Color(155, 175, 163) : new Color(105, 123, 112); }
    static Color line() { return dark ? new Color(50, 65, 56) : new Color(226, 233, 226); }
    static Color soft() { return dark ? new Color(32, 58, 43) : new Color(232, 244, 235); }

    static final class ActionButton extends JButton {
        private static final long serialVersionUID = 1L;
        private String variant = "secondary";
        ActionButton(String text) {
            super(text); setContentAreaFilled(false); setBorderPainted(false); setOpaque(false);
            setFocusPainted(false); setRolloverEnabled(true); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setMargin(new Insets(11, 17, 11, 17)); setFont(new Font("Segoe UI", Font.BOLD, 12));
            setBorder(new EmptyBorder(10, 15, 10, 15));
            addChangeListener(e -> repaint());
        }
        void variant(String value) { variant = value; repaint(); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D)graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean hover = getModel().isRollover(), selected = Boolean.TRUE.equals(getClientProperty("selected"));
            Color fill;
            if (variant.equals("nav")) { fill = selected ? new Color(42, 70, 55) : hover ? new Color(28, 52, 41) : INK; setForeground(selected ? MINT : new Color(178, 196, 185)); }
            else if (variant.equals("primary")) { fill = dark ? MINT : new Color(26, 77, 51); if (hover) fill = dark ? new Color(196, 240, 217) : new Color(36, 96, 66); setForeground(dark ? INK : Color.WHITE); }
            else { fill = hover ? soft() : surface(); setForeground(text()); }
            if (!isEnabled()) { fill=background();setForeground(muted()); }
            g.setColor(fill); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            if (variant.equals("secondary")) { g.setColor(line()); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12); }
            if (variant.equals("nav") && selected) { g.setColor(MINT); g.fillRoundRect(0, 12, 3, Math.max(6, getHeight() - 24), 3, 3); }
            if (hasFocus()) { g.setColor(dark ? MINT : new Color(45, 127, 82)); g.setStroke(new BasicStroke(2)); g.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 10, 10); }
            g.dispose(); super.paintComponent(graphics);
        }
    }

    static final class Card extends JPanel {
        private static final long serialVersionUID = 1L;
        Card() { setOpaque(false); setBorder(new EmptyBorder(20, 20, 20, 20)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D)graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(surface()); g.fillRoundRect(0, 0, getWidth()-1, getHeight()-1, 18, 18);
            g.setColor(line()); g.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 18, 18); g.dispose();
            super.paintComponent(graphics);
        }
    }

    static final class RoundedSearch extends JTextField {
        private static final long serialVersionUID = 1L;
        private final String hint;

        RoundedSearch(int columns, String hint) {
            super(columns);
            this.hint = hint;
            setOpaque(false);
            setBorder(new EmptyBorder(10, 38, 10, 14));
            getAccessibleContext().setAccessibleName(hint);
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(surface());
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 22, 22);
            g.setColor(hasFocus() ? (dark ? MINT : new Color(45, 127, 82)) : line());
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 22, 22);
            g.setColor(muted());
            int middle = getHeight() / 2;
            g.drawOval(14, middle - 7, 11, 11);
            g.drawLine(23, middle + 2, 28, middle + 7);
            if (getText().isEmpty()) {
                g.setFont(getFont());
                g.drawString(hint, getInsets().left, middle + g.getFontMetrics().getAscent() / 2 - 2);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static final class ScrollBar extends javax.swing.plaf.basic.BasicScrollBarUI {
        @Override protected JButton createDecreaseButton(int orientation) { return hiddenArrow(); }
        @Override protected JButton createIncreaseButton(int orientation) { return hiddenArrow(); }

        private static JButton hiddenArrow() {
            JButton arrow = new JButton();
            arrow.setPreferredSize(new Dimension(0, 0));
            arrow.setFocusable(false);
            return arrow;
        }

        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle bounds) {
            g.setColor(surface());
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override protected void paintThumb(Graphics graphics, JComponent c, Rectangle bounds) {
            if (bounds.isEmpty() || !c.isEnabled()) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isThumbRollover() ? muted() : dark ? new Color(89, 116, 101) : new Color(155, 181, 160));
            g.fillRoundRect(bounds.x + 1, bounds.y + 1, Math.max(1, bounds.width - 2),
                    Math.max(1, bounds.height - 2), 8, 8);
            g.dispose();
        }
    }

    static final class ThemeSwitch extends JToggleButton {
        private static final long serialVersionUID = 1L;

        ThemeSwitch() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(92, 42));
            getAccessibleContext().setAccessibleName("Dark appearance");
            setToolTipText("Switch between light and dark appearance");
            addChangeListener(e -> repaint());
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int y = (getHeight() - 34) / 2;
            int left = (getWidth() - 84) / 2;
            g.setColor(soft());
            g.fillRoundRect(left, y, 84, 34, 34, 34);
            g.setColor(hasFocus() ? (dark ? MINT : new Color(45, 127, 82)) : line());
            g.drawRoundRect(left, y, 83, 33, 34, 34);
            g.setColor(dark ? MINT : new Color(26, 77, 51));
            g.fillOval(left + (isSelected() ? 50 : 4), y + 4, 26, 26);
            int sun = left + 17;
            int moon = left + 63;
            int middle = y + 17;
            Color active = dark ? INK : Color.WHITE;
            g.setColor(isSelected() ? text() : active);
            g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawOval(sun - 4, middle - 4, 8, 8);
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                g.drawLine(sun + (int) Math.round(6 * Math.cos(angle)), middle + (int) Math.round(6 * Math.sin(angle)),
                        sun + (int) Math.round(8 * Math.cos(angle)), middle + (int) Math.round(8 * Math.sin(angle)));
            }
            g.setColor(isSelected() ? active : text());
            java.awt.geom.Area crescent = new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(moon - 7, middle - 7, 14, 14));
            crescent.subtract(new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(moon - 2, middle - 9, 13, 13)));
            g.fill(crescent);
            g.dispose();
        }
    }

    static Icon icon(String name) {
        return new Icon() {
            public int getIconWidth() { return 19; } public int getIconHeight() { return 19; }
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D)graphics.create(); g.translate(x, y); g.setColor(c.getForeground());
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                switch (name) {
                    case "Dashboard" -> { g.drawRoundRect(2, 2, 6, 6, 2, 2);g.drawRoundRect(11, 2, 6, 6, 2, 2);g.drawRoundRect(2, 11, 6, 6, 2, 2);g.drawRoundRect(11, 11, 6, 6, 2, 2); }
                    case "Catalog" -> { g.drawRoundRect(2, 3, 6, 13, 2, 2); g.drawRoundRect(10, 3, 6, 13, 2, 2); g.drawLine(5, 6, 5, 11); }
                    case "Members" -> { g.drawOval(6, 2, 6, 6); g.drawArc(3, 10, 13, 12, 0, 180); g.drawArc(0, 4, 5, 5, 80, 220); }
                    case "Loans" -> { g.drawLine(2, 6, 16, 6); g.drawLine(12, 2, 16, 6); g.drawLine(12, 10, 16, 6); g.drawLine(16, 14, 2, 14); g.drawLine(6, 10, 2, 14); g.drawLine(6, 18, 2, 14); }
                    case "Reports" -> { g.drawRoundRect(3, 1, 12, 17, 2, 2); g.drawLine(6, 6, 12, 6); g.drawLine(6, 10, 12, 10); g.drawLine(6, 14, 10, 14); }
                    default -> { g.drawOval(3, 3, 12, 12); g.drawOval(7, 7, 4, 4); for (int i=0;i<8;i++) { double a=i*Math.PI/4; g.drawLine(9+(int)(6*Math.cos(a)), 9+(int)(6*Math.sin(a)), 9+(int)(9*Math.cos(a)), 9+(int)(9*Math.sin(a))); } }
                }
                g.dispose();
            }
        };
    }

    static Icon placeholderCover() {
        return new Icon() {
            public int getIconWidth() { return 150; } public int getIconHeight() { return 189; }
            public void paintIcon(Component c,Graphics graphics,int x,int y) {
                Graphics2D g=(Graphics2D)graphics.create();g.translate(x,y);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.scale(0.88, 0.88);
                g.setColor(soft());g.fillRoundRect(0,0,170,214,12,12);
                g.setColor(dark ? new Color(75,111,89) : new Color(149,178,154));g.setStroke(new BasicStroke(2));
                g.drawRoundRect(57,58,57,74,5,5);g.drawLine(67,59,67,131);g.drawLine(77,80,101,80);g.drawLine(77,91,96,91);
                g.setColor(muted());g.setFont(new Font("Segoe UI",Font.PLAIN,11));g.drawString("No cover added",46,160);g.dispose();
            }
        };
    }

    static final class BrandPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        BrandPanel() { setPreferredSize(new Dimension(440, 600)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D)graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w=getWidth(), h=getHeight();
            g.setPaint(new GradientPaint(0, 0, new Color(20, 48, 37), w, h, new Color(9, 25, 20))); g.fillRect(0, 0, w, h);
            g.setColor(new Color(34, 66, 49)); g.drawOval(w-240, 50, 370, 370); g.drawOval(-180, h-380, 360, 360);
            int left = Math.max(32, w/10);
            g.setColor(MINT); g.setFont(new Font("Segoe UI", Font.BOLD, 23)); g.drawString("LIBRIX", left, 60);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 11)); g.setColor(new Color(157, 186, 167)); g.drawString("The librarian's workspace", left, 83);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 20)); g.setColor(new Color(215, 232, 220));
            g.drawString("Manage your collection,", left, 180); g.drawString("members, and loans.", left, 210);
            int base=Math.min(h-105, 530), bx=left+16, bw=Math.max(170, w-left*2-20);
            g.setColor(new Color(4, 18, 12, 90)); g.fillRoundRect(bx-15, base+14, bw+45, 22, 20, 20);
            drawBook(g, bx, base-35, bw, 36, new Color(125, 168, 136), "");
            drawBook(g, bx+17, base-82, bw-13, 42, new Color(215, 218, 177), "");
            drawBook(g, bx-7, base-128, bw-10, 40, new Color(58, 104, 77), "");
            g.setColor(MINT); g.fillOval(bx+bw-36, base-178, 40, 40); g.setColor(INK); g.setStroke(new BasicStroke(2));
            g.drawLine(bx+bw-23,base-157,bx+bw-17,base-151);g.drawLine(bx+bw-17,base-151,bx+bw-7,base-164);
            g.dispose();
        }
        private void drawBook(Graphics2D g,int x,int y,int w,int h,Color color,String text) {
            g.setColor(color); g.fillRoundRect(x,y,w,h,7,7); g.setColor(new Color(255,255,255,35));g.drawLine(x+14,y+4,x+14,y+h-4);
            g.setColor(color.equals(new Color(215,218,177)) ? INK : new Color(230,240,225));g.setFont(new Font("Segoe UI",Font.BOLD,9));g.drawString(text,x+28,y+h/2+4);
        }
    }

    static final class TableCells extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int row,int col) {
            super.getTableCellRendererComponent(t,value,selected,focus,row,col);
            int padding = col >= 3 ? 5 : 13;
            setBorder(new EmptyBorder(9, padding, 9, padding)); setFont(new Font("Segoe UI",col==1?Font.BOLD:Font.PLAIN,12));
            setBackground(selected ? soft() : row%2==0 ? surface() : dark ? new Color(25,34,29) : new Color(250,252,249));
            setForeground(col==0 ? muted() : text());
            String text=String.valueOf(value);
            setToolTipText(text);
            if (text.equals("Available") || text.equals("Active") || text.equals("Returned")) setForeground(dark ? MINT : new Color(35,107,65));
            if (text.equals("Borrowed")) setForeground(dark ? new Color(224,196,131) : new Color(144,102,29));
            if ("Returned".equals(t.getColumnName(col)) && !text.equals("?")) {
                setFont(getFont().deriveFont(Font.BOLD));
                setForeground(dark ? MINT : new Color(35,107,65));
            }
            if (text.equals("Overdue")) setForeground(dark ? new Color(244,155,150) : new Color(171,57,49));
            return this;
        }
    }
}
