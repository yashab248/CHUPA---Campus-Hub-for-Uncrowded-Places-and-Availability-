package ca.ubc.chupa.server;

import java.awt.Desktop;
import java.net.URI;

/** Launches the unchanged CHUPA Java backend and opens the browser frontend. */
public final class WebAppMain {
    private WebAppMain() { }

    public static void main(String[] args) {
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
        // Browser launching on a separate thread does not block the HTTP server.
        Thread browser = new Thread(() -> {
            try {
                Thread.sleep(900);
                if (Desktop.isDesktopSupported()
                        && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(URI.create("http://localhost:" + port + "/"));
                } else {
                    System.out.println("Open http://localhost:" + port + "/ in your browser.");
                }
            } catch (Exception e) {
                System.out.println("Open http://localhost:" + port + "/ in your browser.");
            }
        }, "chupa-web-open");
        browser.setDaemon(true);
        browser.start();
        ServerMain.main(args);
    }
}
