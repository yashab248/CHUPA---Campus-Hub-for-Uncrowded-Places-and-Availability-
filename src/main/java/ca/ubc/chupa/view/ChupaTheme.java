package ca.ubc.chupa.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** The CHUPA design tokens. Uses system fonts; no font files or image assets required. */
final class ChupaTheme {
    private ChupaTheme() {}

    static final Color INK = hex(0x171B2B);
    static final Color MUTED = hex(0x778198);
    static final Color BG = hex(0xF6F8FC);
    static final Color WHITE = Color.WHITE;
    static final Color LINE = hex(0xE8ECF3);
    static final Color BLUE = hex(0x4468E8);
    static final Color BLUE_SOFT = hex(0xEDF2FF);
    static final Color GREEN = hex(0x1A966D);
    static final Color GREEN_SOFT = hex(0xE7F7F0);
    static final Color ORANGE = hex(0xC77A25);
    static final Color ORANGE_SOFT = hex(0xFFF4E5);
    static final Color RED = hex(0xC15E62);
    static final Color RED_SOFT = hex(0xFFF0F0);

    static Color hex(int hex) { return new Color(hex); }

    static Font font(float size, boolean bold) {
        // Apple-like modern typography; selected from installed fonts at runtime.
        String family = "Dialog";
        String[] available = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        for (String preferred : new String[]{"Inter", "SF Pro Display", "Segoe UI", "Helvetica Neue"}) {
            for (String candidate : available) {
                if (candidate.equalsIgnoreCase(preferred)) {
                    family = candidate;
                    return new Font(family, bold ? Font.BOLD : Font.PLAIN, Math.round(size));
                }
            }
        }
        return new Font(family, bold ? Font.BOLD : Font.PLAIN, Math.round(size));
    }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    static class RoundedPanel extends JPanel {
        private Color fill;
        private Color border;
        private int radius;

        RoundedPanel(Color fill, Color border, int radius) {
            this.fill = fill;
            this.border = border;
            this.radius = radius;
            setOpaque(false);
        }

        void setFill(Color fill) { this.fill = fill; repaint(); }
        void setBorderColor(Color border) { this.border = border; repaint(); }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            quality(g);
            int w = getWidth() - 1, h = getHeight() - 1;
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Float(0, 0, w, h, radius, radius));
            if (border != null) {
                g.setColor(border);
                g.draw(new RoundRectangle2D.Float(.5f, .5f, w - 1f, h - 1f, radius, radius));
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static abstract class Illustration extends JComponent {
        Illustration() { setOpaque(false); }
        @Override protected final void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            quality(g);
            draw(g);
            g.dispose();
        }
        abstract void draw(Graphics2D g);
    }
}
