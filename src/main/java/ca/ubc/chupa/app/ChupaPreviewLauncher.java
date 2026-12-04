package ca.ubc.chupa.app;

import ca.ubc.chupa.view.ChupaSwingView;
import ca.ubc.chupa.view.SpotDisplay;
import ca.ubc.chupa.view.UiFilters;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.JOptionPane;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Standalone design preview; does NOT use actual or fabricated availability data in production. */
public final class ChupaPreviewLauncher {
    private ChupaPreviewLauncher() {}
    private static final List<SpotDisplay> FIXTURES = fixtureSpaces();

    public static void main(String[] args) throws Exception {
        int width = 1450, height = 920;
        String capture = null;
        boolean captureDetail = false;
        boolean captureFilters = false;
        boolean nextPhoto = false;
        for (int i = 0; i < args.length; i++) {
            if ("--width".equals(args[i])) width = Integer.parseInt(args[++i]);
            else if ("--height".equals(args[i])) height = Integer.parseInt(args[++i]);
            else if ("--capture".equals(args[i])) capture = args[++i];
            else if ("--detail".equals(args[i])) captureDetail = true;
            else if ("--filters".equals(args[i])) captureFilters = true;
            else if ("--next-photo".equals(args[i])) nextPhoto = true;
        }
        final int windowWidth = width, windowHeight = height;
        final boolean detailCapture = captureDetail, filterCapture = captureFilters;
        final boolean advancePhoto = nextPhoto;
        JFrame[] result = new JFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            ChupaSwingView view = new ChupaSwingView();
            JFrame frame = new JFrame("CHUPA — UI preview (sample data)");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(view);
            frame.setSize(windowWidth, windowHeight);
            frame.setMinimumSize(new Dimension(820, 600));
            frame.setLocation(20, 20);
            view.setSearchListener(filters -> view.showPreviewResults(match(filters)));
            view.setRefreshListener(() -> view.showPreviewResults(FIXTURES));
            view.setOccupancyReportListener((id, crowd) -> JOptionPane.showMessageDialog(view,
                    "Preview only. This would send a " + crowd + " report for " + id
                            + " to the backend when that endpoint is available.",
                    "Report demo", JOptionPane.INFORMATION_MESSAGE));
            view.showPreviewResults(FIXTURES);
            frame.setVisible(true);
            result[0] = frame;
        });
        if (capture != null) {
            Thread.sleep(450);
            JFrame frame = result[0];
            if (detailCapture) {
                SwingUtilities.invokeAndWait(() ->
                        ((ChupaSwingView) frame.getContentPane()).openFirstSpaceForPreview());
            }
            if (filterCapture) {
                SwingUtilities.invokeAndWait(() -> {
                    javax.swing.JButton filters = findButton(frame.getContentPane(), "Filters");
                    if (filters != null) filters.doClick();
                });
            }
            Thread.sleep(450);
            if (advancePhoto) {
                SwingUtilities.invokeAndWait(() -> {
                    java.awt.Container container = detailCapture ? null : frame.getContentPane();
                    if (detailCapture) {
                        for (java.awt.Window window : java.awt.Window.getWindows()) {
                            if (window instanceof javax.swing.JDialog && window.isVisible()) {
                                container = (java.awt.Container) window; break;
                            }
                        }
                    }
                    javax.swing.JButton arrow = findPhotoArrow(container, "Next photo");
                    if (arrow != null) arrow.doClick();
                });
                Thread.sleep(250);
            }
            if (Boolean.getBoolean("chupa.layoutDebug")) {
                SwingUtilities.invokeAndWait(() -> dump(frame.getContentPane(), 0));
            }
            java.awt.Window target = frame;
            if (detailCapture) {
                for (java.awt.Window window : java.awt.Window.getWindows()) {
                    if (window instanceof javax.swing.JDialog && window.isVisible()) {
                        target = window; break;
                    }
                }
            }
            Rectangle r = new Rectangle(target.getLocationOnScreen(), target.getSize());
            BufferedImage screenshot = new Robot().createScreenCapture(r);
            ImageIO.write(screenshot, "png", new File(capture));
            SwingUtilities.invokeAndWait(frame::dispose);
        }
    }

    private static javax.swing.JButton findPhotoArrow(java.awt.Component root, String title) {
        if (root == null) return null;
        if (root instanceof javax.swing.JButton) {
            javax.swing.JButton button = (javax.swing.JButton) root;
            String name = button.getAccessibleContext().getAccessibleName();
            if (name != null && name.startsWith(title) && button.isVisible()) return button;
        }
        if (root instanceof java.awt.Container) {
            for (java.awt.Component c : ((java.awt.Container) root).getComponents()) {
                javax.swing.JButton match = findPhotoArrow(c, title);
                if (match != null) return match;
            }
        }
        return null;
    }
    private static javax.swing.JButton findButton(java.awt.Component root, String title) {
        if (root instanceof javax.swing.JButton &&
                ((javax.swing.JButton) root).getText().contains(title)) {
            return (javax.swing.JButton) root;
        }
        if (root instanceof java.awt.Container) {
            for (java.awt.Component c : ((java.awt.Container) root).getComponents()) {
                javax.swing.JButton match = findButton(c, title);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static void dump(java.awt.Component c, int depth) {
        if (depth <= 8) {
            System.out.printf("%s%s (%d,%d %dx%d) pref=%s max=%s alignX=%.1f%n",
                    " ".repeat(depth * 2), c.getClass().getSimpleName(),
                    c.getX(), c.getY(), c.getWidth(), c.getHeight(),
                    c.getPreferredSize(), c.getMaximumSize(), c.getAlignmentX());
        }
        if (c instanceof java.awt.Container && depth < 6) {
            for (java.awt.Component child : ((java.awt.Container)c).getComponents()) dump(child,depth+1);
        }
    }

    private static List<SpotDisplay> match(UiFilters filters) {
        String q = filters.getQuery().trim().toLowerCase(Locale.ROOT);
        List<SpotDisplay> found = new ArrayList<>();
        for (SpotDisplay s : FIXTURES) {
            if (!s.name.toLowerCase(Locale.ROOT).contains(q)
                    && !s.building.toLowerCase(Locale.ROOT).contains(q)) continue;
            if (filters.isIndividualOnly() && !s.individual) continue;
            if (filters.isGroupOnly() && !s.group) continue;
            if (filters.isOutletsOnly() && !s.outlets) continue;
            found.add(s);
        }
        return found;
    }

    private static List<SpotDisplay> fixtureSpaces() {
        // Room names are illustrative; ALL crowds, hours, features, scores here are fictional.
        List<SpotDisplay> spaces = new ArrayList<>();
        spaces.add(sample("ikb", "IKB Learning Centre", "Irving K. Barber Library", true, true, true,
                SpotDisplay.Crowd.LOW));
        spaces.add(sample("koerner", "Koerner Library", "Walter C. Koerner Library", true, false, true,
                SpotDisplay.Crowd.MODERATE));
        spaces.add(sample("nest", "Nest Commons", "AMS Student Nest", true, true, true,
                SpotDisplay.Crowd.HIGH));
        spaces.add(sample("woodward", "Woodward Library", "Woodward Biomedical Library", true, true, false,
                SpotDisplay.Crowd.UNKNOWN));
        spaces.add(sample("scarfe", "Education Study Lounge", "Neville Scarfe Building", false, true, true,
                SpotDisplay.Crowd.LOW));
        spaces.add(sample("life", "Life Building Atrium", "UBC Life Building", true, true, false,
                SpotDisplay.Crowd.MODERATE));
        spaces.add(sample("icics", "Computer Science Commons", "ICICS / CS Building", true, true, true,
                SpotDisplay.Crowd.UNKNOWN));
        spaces.add(sample("geography", "Geography Study Area", "Geography Building", true, false, false,
                SpotDisplay.Crowd.LOW));
        return List.copyOf(spaces);
    }

    private static SpotDisplay sample(String id, String name, String building, boolean individual,
            boolean group, boolean outlets, SpotDisplay.Crowd crowd) {
        SpotDisplay.Builder b = SpotDisplay.builder(id, name, building)
                .individual(individual).group(group).outlets(outlets).crowd(crowd);
        for (DayOfWeek day : DayOfWeek.values()) {
            boolean closed = day == DayOfWeek.SUNDAY;
            b.hours(day, new SpotDisplay.Hours(closed, closed ? null : "08:00",
                    closed ? null : day == DayOfWeek.SATURDAY ? "18:00" : "22:00"));
        }
        return b.build();
    }
}
