package ca.ubc.chupa.view;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Presentation-only image lookup. No StudySpot or HTTP API changes are required.
 * Each study-space ID has its own folder with 01/02/03 JPG or PNG images.
 * Supports both packaged classpath assets and editable files on disk.
 * Call from a worker thread (image decoding is not performed on Swing's EDT).
 */
public final class SpotPhotoCatalog {
    private static final String[] EXTENSIONS = {"jpg", "jpeg", "png"};
    private static final int MAX_PHOTOS = 3;
    private static final int MAX_SIDE = 1800;
    private static final String PREFIX = "/chupa/photos/";
    private static final ConcurrentMap<String, List<BufferedImage>> CACHE = new ConcurrentHashMap<>();

    private SpotPhotoCatalog() {}

    /** Returns at most three valid images, in numerical order, skipping missing/bad files. */
    public static List<BufferedImage> load(String spotId) {
        if (spotId == null || !spotId.matches("[A-Za-z0-9_-]+")) return List.of();
        String root = System.getProperty("chupa.photos.dir", "src/main/resources/chupa/photos");
        List<BufferedImage> cached = CACHE.get(root + "|" + spotId);
        if (cached != null) return cached;
        List<BufferedImage> images = new ArrayList<>();
        for (int number = 1; number <= MAX_PHOTOS; number++) {
            BufferedImage found = null;
            for (String extension : EXTENSIONS) {
                String filename = String.format("%02d.%s", number, extension);
                found = read(spotId, filename);
                if (found != null) break;
            }
            if (found != null) images.add(resizeForUi(found));
        }
        List<BufferedImage> loaded = List.copyOf(images);
        // Empty results are deliberately not cached: dropping photos in later works.
        if (!loaded.isEmpty()) CACHE.putIfAbsent(root + "|" + spotId, loaded);
        return loaded;
    }

    /** For callers that explicitly refresh an image gallery after changing files. */
    public static void clearCache() { CACHE.clear(); }

    private static BufferedImage read(String id, String filename) {
        // Filesystem first: photos can be swapped without rebuilding the JAR.
        // Override the directory with -Dchupa.photos.dir=/absolute/path.
        String override = System.getProperty("chupa.photos.dir");
        Path root = override == null || override.isBlank() ?
                Path.of("src", "main", "resources", "chupa", "photos") : Path.of(override);
        Path path = root.resolve(id).resolve(filename);
        if (Files.isRegularFile(path)) {
            try { return ImageIO.read(path.toFile()); }
            catch (IOException | IllegalArgumentException ignored) { return null; }
        }
        try (InputStream in = SpotPhotoCatalog.class.getResourceAsStream(PREFIX + id + "/" + filename)) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException | IllegalArgumentException ignored) {
            return null;
        }
    }

    private static BufferedImage resizeForUi(BufferedImage image) {
        Objects.requireNonNull(image);
        int w = image.getWidth(), h = image.getHeight();
        if (w <= MAX_SIDE && h <= MAX_SIDE) return image;
        double factor = (double) MAX_SIDE / Math.max(w, h);
        int newW = Math.max(1, (int) Math.round(w * factor));
        int newH = Math.max(1, (int) Math.round(h * factor));
        BufferedImage scaled = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, newW, newH, null);
        g.dispose();
        return scaled;
    }
}
