package ca.ubc.chupa.app;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Where the installed CHUPA app keeps its files.
 *
 * <p>An installed app must not write next to its own jars (that folder can be read-only), so
 * the bundled {@code data/} folder is treated as a read-only seed and copied into a per-user
 * folder (for example {@code %LOCALAPPDATA%\CHUPA} on Windows). Community reports, ratings
 * and uploaded photos then live there and survive reinstalling or upgrading the app.
 *
 * <p>This class has no dependency on JavaFX, Swing or Jackson.
 */
final class ChupaStorage {

    /** Catalog files shipped with the app: refreshed on every launch so upgrades take effect. */
    private static final Set<String> ALWAYS_REFRESH =
            Set.of("study_spaces.json", "study_spaces.base.json", "verification_checklist.csv");

    private static final long MAX_LOG_BYTES = 1_000_000L;

    private ChupaStorage() { }

    /** The per-user folder for CHUPA's files, chosen per operating system. */
    static Path userDataRoot() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String home = System.getProperty("user.home", ".");
        if (os.contains("win")) {
            String local = System.getenv("LOCALAPPDATA");
            Path base = local != null && !local.isBlank()
                    ? Path.of(local) : Path.of(home, "AppData", "Local");
            return base.resolve("CHUPA");
        }
        if (os.contains("mac")) {
            return Path.of(home, "Library", "Application Support", "CHUPA");
        }
        String xdg = System.getenv("XDG_DATA_HOME");
        Path base = xdg != null && !xdg.isBlank() ? Path.of(xdg) : Path.of(home, ".local", "share");
        return base.resolve("chupa");
    }

    /**
     * Copies the bundled data folder into {@code live}.
     *
     * <p>Catalog files are always refreshed. Everything else (photo index, uploaded photos,
     * ratings, occupancy reports) is only copied if missing, so user-generated data is never
     * overwritten. Files are copied via a temporary name so a crash cannot leave a half-written file.
     */
    static void seed(Path bundled, Path live) throws IOException {
        Files.createDirectories(live);
        try (Stream<Path> walk = Files.walk(bundled)) {
            for (Path src : (Iterable<Path>) walk::iterator) {
                Path rel = bundled.relativize(src);
                Path dst = live.resolve(rel.toString());
                if (Files.isDirectory(src)) {
                    Files.createDirectories(dst);
                    continue;
                }
                boolean refresh = rel.getNameCount() == 1 && ALWAYS_REFRESH.contains(rel.toString());
                if (refresh || !Files.exists(dst)) {
                    copyViaTemp(src, dst);
                }
            }
        }
    }

    private static void copyViaTemp(Path src, Path dst) throws IOException {
        Path tmp = dst.resolveSibling(dst.getFileName() + ".tmp");
        Files.copy(src, tmp, StandardCopyOption.REPLACE_EXISTING);
        try {
            Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Sends System.out / System.err to a log file. A packaged Windows app has no console, so
     * this is the only way to find out why something went wrong. Best effort: never throws.
     */
    static void redirectLogs(Path logFile) {
        try {
            Files.createDirectories(logFile.toAbsolutePath().getParent());
            if (Files.exists(logFile) && Files.size(logFile) > MAX_LOG_BYTES) {
                Files.delete(logFile);
            }
            PrintStream out = new PrintStream(new FileOutputStream(logFile.toFile(), true), true,
                    StandardCharsets.UTF_8);
            System.setOut(out);
            System.setErr(out);
            out.println("---- CHUPA started " + Instant.now() + " ----");
        } catch (IOException | RuntimeException ignored) {
            // Logging is a convenience; the app still runs without it.
        }
    }
}
