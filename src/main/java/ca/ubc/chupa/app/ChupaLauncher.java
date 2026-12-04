package ca.ubc.chupa.app;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import javax.swing.JOptionPane;

import ca.ubc.chupa.model.OccupancyRepository;
import ca.ubc.chupa.model.StudySpotRepository;
import ca.ubc.chupa.server.StudySpotServer;

/**
 * One-click entry point for the installed CHUPA app: starts the Java backend and opens the
 * desktop window in the same process, so nothing else has to be launched first.
 *
 * <p>Packaged (jpackage) mode is detected through the {@code chupa.appdir} system property.
 * In that mode the bundled data folder is seeded into the per-user data folder (see
 * {@link ChupaStorage}). When started from an IDE or Gradle ({@code gradlew runApp}) the
 * project's own {@code data/} folder is used directly, exactly like ServerMain does.
 */
public final class ChupaLauncher {

    private static final int FIRST_PORT = 8080;
    private static final int LAST_PORT = 8099;

    // Held for the lifetime of the process; the OS releases them on exit.
    private static FileChannel lockChannel;
    private static FileLock instanceLock;

    private ChupaLauncher() { }

    public static void main(String[] args) {
        String appDir = System.getProperty("chupa.appdir");
        boolean packaged = appDir != null && !appDir.isBlank();
        Path root = ChupaStorage.userDataRoot();
        Path logFile = root.resolve("chupa.log");
        if (packaged) {
            ChupaStorage.redirectLogs(logFile);
        }
        try {
            launch(packaged, appDir, root);
        } catch (Throwable problem) {
            fail(problem, logFile);
        }
    }

    private static void launch(boolean packaged, String appDir, Path root) throws IOException {
        Path liveData;
        if (packaged) {
            Files.createDirectories(root);
            if (!acquireSingleInstanceLock(root.resolve("chupa.lock"))) {
                showMessage("CHUPA is already running.\n\nLook for its window in the taskbar.",
                        JOptionPane.INFORMATION_MESSAGE);
                System.exit(0);
                return;
            }
            Path bundled = Path.of(appDir, "data");
            if (!Files.isDirectory(bundled)) {
                throw new IOException("The app's data folder is missing: " + bundled
                        + ". Please reinstall CHUPA.");
            }
            liveData = root.resolve("data");
            ChupaStorage.seed(bundled, liveData);
        } else {
            liveData = Path.of("data").toAbsolutePath();
        }

        Path dataset = liveData.resolve("study_spaces.json");
        StudySpotRepository repo = StudySpotRepository.load(dataset);
        OccupancyRepository occupancy =
                new OccupancyRepository(repo, liveData.resolve("occupancy_reports.json"));
        occupancy.load();
        repo.getWarnings().forEach(w -> System.err.println("Dataset warning: " + w));
        occupancy.getWarnings().forEach(w -> System.err.println("Occupancy warning: " + w));

        int port = pickPort();
        StudySpotServer server = new StudySpotServer(repo, occupancy, port, dataset);
        server.setLoopbackOnly(true);
        server.start();
        System.out.println("CHUPA server running on http://127.0.0.1:" + port + "/ ("
                + repo.getAll().size() + " study spaces). Data folder: " + liveData);

        new ChupaEmbeddedDesktop("http://127.0.0.1:" + port + "/")
                .onClosed(() -> {
                    server.stop();
                    System.exit(0);
                })
                .showWindow();
    }

    /** First free port in 8080-8099, otherwise any free port the OS hands out. */
    private static int pickPort() throws IOException {
        for (int port = FIRST_PORT; port <= LAST_PORT; port++) {
            try (ServerSocket probe = new ServerSocket(port)) {
                return probe.getLocalPort();
            } catch (IOException busy) {
                // try the next one
            }
        }
        try (ServerSocket probe = new ServerSocket(0)) {
            return probe.getLocalPort();
        }
    }

    private static boolean acquireSingleInstanceLock(Path lockFile) throws IOException {
        lockChannel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            instanceLock = lockChannel.tryLock();
        } catch (java.nio.channels.OverlappingFileLockException sameJvm) {
            instanceLock = null;
        }
        return instanceLock != null;
    }

    private static void fail(Throwable problem, Path logFile) {
        problem.printStackTrace();
        Throwable root = problem;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String reason = root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
        showMessage("CHUPA could not start.\n\n" + reason
                + "\n\nA technical log was saved to:\n" + logFile, JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }

    private static void showMessage(String text, int type) {
        System.out.println(text);
        try {
            if (!GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(null, text, "CHUPA", type);
            }
        } catch (Throwable ignored) {
            // Nothing else we can do; the message is already in the log.
        }
    }
}
