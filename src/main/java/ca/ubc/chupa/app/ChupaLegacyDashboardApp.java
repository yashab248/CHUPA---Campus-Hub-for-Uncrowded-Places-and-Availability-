package ca.ubc.chupa.app;

import javax.swing.SwingUtilities;

/** Optional earlier Swing-controls dashboard; not the default design. */
public final class ChupaLegacyDashboardApp {
    private ChupaLegacyDashboardApp() { }

    public static void main(String[] args) {
        String server = args.length == 0 ? "http://localhost:8080" : args[0];
        SwingUtilities.invokeLater(() -> new ChupaNativeDashboard(server).showWindow());
    }
}
