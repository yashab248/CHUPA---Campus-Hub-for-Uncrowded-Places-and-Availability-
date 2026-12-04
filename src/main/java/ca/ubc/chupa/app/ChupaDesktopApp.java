package ca.ubc.chupa.app;

import javax.swing.SwingUtilities;

/**
 * CHUPA desktop entry point. The browser-quality interface is embedded inside
 * a real Swing application window, rather than opened in Chrome or Edge.
 *
 * <p>Start ca.ubc.chupa.server.ServerMain first. Both entry points communicate
 * through the team's existing local HTTP API.
 */
public final class ChupaDesktopApp {
    private ChupaDesktopApp() { }

    public static void main(String[] args) {
        String origin = args.length == 0 ? "http://localhost:8080/" : args[0];
        SwingUtilities.invokeLater(() -> new ChupaEmbeddedDesktop(origin).showWindow());
    }
}
