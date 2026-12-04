package ca.ubc.chupa.app;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

/**
 * Desktop shell for the original pixel-matched CHUPA HTML experience.
 *
 * <p>This IS a Swing desktop application, with a JavaFX WebView embedded in a
 * {@link JFXPanel}. It never opens an external browser for the application UI.
 * Native rendering of the actual CSS/HTML gives us the same centered page width,
 * typography, multi-step questionnaire and card layout as the designer's site.
 *
 * <p>The page is served by the real {@code StudySpotServer}, and calls its
 * recommendation, occupancy, catalog, ratings and photo endpoints. There is
 * no additional in-JavaScript recommendation engine or hardcoded demo backend.
 */
public final class ChupaEmbeddedDesktop {
    private static final Color NAVY = new Color(7, 21, 34);
    private static final Color MINT = new Color(141, 244, 205);
    private static final Color MUTED = new Color(187, 209, 218);
    private final URI origin;
    private final JFrame window = new JFrame("CHUPA | Find your place at UBC");
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JPanel status = new JPanel();
    private final JLabel headline = new JLabel("Connecting to CHUPA...");
    private final JLabel detail = new JLabel("Checking your local Java server.");
    private final JButton retry = new JButton("Try connecting again");
    private final JFXPanel webSurface = new JFXPanel();
    private final AtomicBoolean webInitialized = new AtomicBoolean(false);
    private WebEngine engine;
    private Runnable onClosed;
    private volatile boolean webShown;
    // Keep a strong reference to the JS->Java bridge (WebView weak-references it).
    private final LocationBrowserBridge locationBridge = new LocationBrowserBridge();
    public final class LocationBrowserBridge {
        public void openLocationHelper(String relative) {
            if (relative == null || !relative.matches("/location/share\\?ticket=[0-9a-f-]{36}")) return;
            SwingUtilities.invokeLater(() -> openExternal(origin.resolve(relative).toString()));
        }
    }

    public ChupaEmbeddedDesktop(String serverOrigin) {
        URI parsed = URI.create(serverOrigin);
        if (!"http".equalsIgnoreCase(parsed.getScheme()) && !"https".equalsIgnoreCase(parsed.getScheme())) {
            throw new IllegalArgumentException("The CHUPA server must use http:// or https://");
        }
        String base = parsed.toString();
        this.origin = URI.create(base.endsWith("/") ? base : base + "/");
    }

    /** Runs after the window has been closed (used by the standalone launcher to shut down). */
    public ChupaEmbeddedDesktop onClosed(Runnable action) {
        this.onClosed = action;
        return this;
    }

    public void showWindow() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::showWindow);
            return;
        }
        window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        window.setMinimumSize(new Dimension(980, 680));
        window.setSize(1510, 960);
        window.setLocationRelativeTo(null);
        window.setBackground(NAVY);
        window.setIconImage(readIcon());
        window.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                Platform.exit();
                if (onClosed != null) onClosed.run();
            }
        });

        buildStatusPanel();
        content.add(status, "status");
        content.add(webSurface, "web");
        window.setContentPane(content);
        cards.show(content, "status");
        window.setVisible(true);
        window.setExtendedState(window.getExtendedState() | JFrame.MAXIMIZED_BOTH);
        checkServerAndOpen();
    }

    private Image readIcon() {
        try (InputStream stream = getClass().getResourceAsStream("/chupa/branding/pin.png")) {
            return stream == null ? null : ImageIO.read(stream);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void buildStatusPanel() {
        status.setBackground(NAVY);
        status.setLayout(new BoxLayout(status, BoxLayout.Y_AXIS));
        status.setBorder(BorderFactory.createEmptyBorder(85, 24, 30, 24));

        JLabel brand = new JLabel("●  CHUPA", SwingConstants.CENTER);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 29));
        brand.setForeground(MINT);
        brand.setAlignmentX(0.5f);
        status.add(brand);
        status.add(Box.createVerticalStrut(64));
        headline.setFont(new Font("Segoe UI", Font.BOLD, 28));
        headline.setForeground(Color.WHITE);
        headline.setAlignmentX(0.5f);
        status.add(headline);
        status.add(Box.createVerticalStrut(16));
        detail.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        detail.setForeground(MUTED);
        detail.setAlignmentX(0.5f);
        status.add(detail);
        status.add(Box.createVerticalStrut(30));
        retry.setFont(new Font("Segoe UI", Font.BOLD, 14));
        retry.setForeground(NAVY);
        retry.setBackground(MINT);
        retry.setFocusPainted(false);
        retry.setBorder(BorderFactory.createEmptyBorder(15, 26, 15, 26));
        retry.setAlignmentX(0.5f);
        retry.addActionListener(e -> checkServerAndOpen());
        status.add(retry);
        retry.setVisible(false);
        status.add(Box.createVerticalGlue());
    }

    private void checkServerAndOpen() {
        retry.setEnabled(false);
        retry.setVisible(false);
        headline.setText("Connecting to CHUPA...");
        detail.setText("Checking " + origin.getHost() + ":" + (origin.getPort() == -1 ? 80 : origin.getPort()));
        cards.show(content, "status");

        CompletableFuture.supplyAsync(() -> {
            try {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(3)).build();
                HttpRequest request = HttpRequest.newBuilder(origin.resolve("api/web/health"))
                        .timeout(Duration.ofSeconds(5)).GET().build();
                HttpResponse<Void> reply = client.send(request, HttpResponse.BodyHandlers.discarding());
                return reply.statusCode() == 200;
            } catch (Exception ignored) {
                return false;
            }
        }).thenAccept(connected -> SwingUtilities.invokeLater(() -> {
            if (!window.isDisplayable()) return;
            if (!connected) {
                showOffline("Run ServerMain.java in IntelliJ, then click Try connecting again.");
            } else {
                openExperience();
            }
        }));
    }

    private void showOffline(String message) {
        showProblem("The CHUPA server is offline.", message);
    }

    private void showProblem(String title, String message) {
        headline.setText(title);
        detail.setText(message);
        retry.setEnabled(true);
        retry.setVisible(true);
        cards.show(content, "status");
    }

    private void openExperience() {
        headline.setText("Opening your campus...");
        if (webInitialized.compareAndSet(false, true)) {
            Platform.runLater(() -> {
                try {
                    WebView browser = new WebView();
                    browser.setContextMenuEnabled(false);
                    engine = browser.getEngine();
                    engine.setJavaScriptEnabled(true);
                    configureNavigation(engine);
                    engine.getLoadWorker().stateProperty().addListener((observable, before, state) -> {
                        if (state == Worker.State.SUCCEEDED) {
                            try {
                                JSObject windowObject = (JSObject) engine.executeScript("window");
                                windowObject.setMember("chupaDesktop", locationBridge);
                            } catch (Exception e) {
                                System.err.println("Location bridge unavailable: " + e.getMessage());
                            }
                            SwingUtilities.invokeLater(() -> {
                                webShown = true;
                                if (window.isDisplayable()) cards.show(content, "web");
                            });
                        } else if (state == Worker.State.FAILED) {
                            SwingUtilities.invokeLater(() -> {
                                if (window.isDisplayable()) {
                                    showOffline("Could not load the website from the local CHUPA server.");
                                }
                            });
                        }
                    });
                    webSurface.setScene(new Scene(browser));
                    engine.load(origin.toString() + (origin.getRawQuery() == null ? "?desktop=1" : "&desktop=1"));
                    javax.swing.Timer watchdog = new javax.swing.Timer(30_000, event -> {
                        if (!webShown && window.isDisplayable()) {
                            showProblem("CHUPA could not open its window.", "The page did not finish loading. See chupa.log in %LOCALAPPDATA%\\CHUPA.");
                        }
                    });
                    watchdog.setRepeats(false);
                    watchdog.start();
                } catch (Throwable exception) {
                    // Throwable, not Exception: a missing class or native library is an Error and
                    // would otherwise leave the window stuck on "Opening your campus..." forever.
                    exception.printStackTrace();
                    SwingUtilities.invokeLater(() -> {
                        if (window.isDisplayable()) showProblem("CHUPA could not open its window.", "Embedded view could not initialize: " + exception
                                + ". See chupa.log in %LOCALAPPDATA%\\CHUPA for details.");
                    });
                    webInitialized.set(false);
                }
            });
        } else {
            Platform.runLater(() -> {
                if (engine != null) engine.load(origin.toString() + (origin.getRawQuery() == null ? "?desktop=1" : "&desktop=1"));
            });
        }
    }

    private void configureNavigation(WebEngine web) {
        // Normal application navigation uses #home/#explore/#find etc. and stays in
        // this desktop window. External Google Maps links may open the OS browser.
        web.setCreatePopupHandler(features -> {
            WebView popup = new WebView();
            popup.getEngine().locationProperty().addListener((observable, prior, next) -> {
                if (next != null && !next.isBlank()) openExternal(next);
            });
            return popup.getEngine();
        });
    }

    private void openExternal(String raw) {
        try {
            URI link = URI.create(raw);
            if (("https".equalsIgnoreCase(link.getScheme()) || "http".equalsIgnoreCase(link.getScheme()))
                    && (!link.getHost().equalsIgnoreCase(origin.getHost())
                        || ("/location/share".equals(link.getPath()) && link.getRawQuery() != null
                            && link.getRawQuery().matches("ticket=[0-9a-f-]{36}")))
                    && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(link);
            }
        } catch (Exception ignored) {
            // Browser link support is optional; never interrupt the desktop UI.
        }
    }
}
