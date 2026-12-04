package ca.ubc.chupa.model;

import ca.ubc.chupa.model.StudySpot.Crowding;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Thread-safe, persistent store of community occupancy reports.
 *
 * <h3>Concurrency design</h3>
 * <ul>
 *   <li><b>Writes</b> ({@link #submit}, {@link #load()}) are {@code synchronized}, so concurrent
 *       submissions are serialized and none can overwrite another (no lost updates).</li>
 *   <li><b>Reads</b> use an immutable snapshot held in a {@code volatile} field that is replaced
 *       atomically, so request threads never block and never observe a half-updated state.</li>
 * </ul>
 *
 * <h3>Persistence design</h3>
 * Every accepted report is written to disk <em>before</em> it becomes visible in memory. The file
 * is written to a temporary sibling and moved into place atomically, so an interrupted write
 * cannot leave a corrupted data file. If persisting fails, the submission is rejected and memory is
 * unchanged, keeping memory and disk consistent. Reports older than the retention window are
 * dropped whenever the store is written or loaded.
 */
public class OccupancyRepository {

    /** Reports older than this are pruned; they are far past any estimator freshness window. */
    public static final Duration DEFAULT_RETENTION = Duration.ofHours(24);

    private static final ObjectMapper MAPPER = StudySpotRepository.mapper();

    private final StudySpotRepository spots;
    private final Path storagePath;
    private final Clock clock;
    private final Duration retention;

    private volatile Map<String, List<OccupancyReport>> snapshot = Collections.emptyMap();
    private volatile List<String> warnings = Collections.emptyList();

    /**
     * @param spots       catalog used to validate study-space ids, non-null
     * @param storagePath JSON file for persistence, or null for an in-memory store
     * @param clock       time source, non-null (inject a fixed clock in tests)
     * @param retention   how long reports are kept, positive
     */
    public OccupancyRepository(StudySpotRepository spots, Path storagePath, Clock clock, Duration retention) {
        this.spots = Objects.requireNonNull(spots, "spots");
        this.storagePath = storagePath;
        this.clock = Objects.requireNonNull(clock, "clock");
        this.retention = Objects.requireNonNull(retention, "retention");
        if (retention.isZero() || retention.isNegative()) {
            throw new IllegalArgumentException("retention must be positive");
        }
    }

    /** Persistent store using the system clock and default retention. */
    public OccupancyRepository(StudySpotRepository spots, Path storagePath) {
        this(spots, storagePath, Clock.systemUTC(), DEFAULT_RETENTION);
    }

    /**
     * Loads previously saved reports. A missing or empty file is not an error (first run).
     * Individual invalid, duplicate, expired or orphaned records are skipped and reported by
     * {@link #getWarnings()}.
     *
     * @throws IOException if the file exists but is unreadable or is not a JSON array
     */
    public synchronized void load() throws IOException {
        if (storagePath == null || !Files.exists(storagePath)) {
            snapshot = Collections.emptyMap();
            warnings = Collections.emptyList();
            return;
        }
        String text;
        try {
            text = new String(Files.readAllBytes(storagePath), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IOException("Cannot read occupancy data at " + storagePath + ": " + e.getMessage(), e);
        }
        if (text.trim().isEmpty()) {
            snapshot = Collections.emptyMap();
            warnings = Collections.emptyList();
            return;
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(text);
        } catch (IOException e) {
            throw new IOException("Occupancy data is not valid JSON: " + e.getMessage(), e);
        }
        if (root == null || !root.isArray()) {
            throw new IOException("Occupancy data must be a JSON array of reports");
        }

        Instant cutoff = clock.instant().minus(retention);
        List<OccupancyReport> valid = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<String> problems = new ArrayList<>();
        int index = 0;
        for (JsonNode node : root) {
            try {
                OccupancyReport r = MAPPER.treeToValue(node, OccupancyReport.class);
                if (spots.findById(r.getSpotId()).isEmpty()) {
                    problems.add("Report " + index + " skipped: unknown study space '" + r.getSpotId() + "'");
                } else if (!seen.add(r.getId())) {
                    problems.add("Report " + index + " skipped: duplicate id");
                } else if (r.getInstant().isBefore(cutoff)) {
                    // Expired: silently dropped, this is normal housekeeping.
                } else {
                    valid.add(r);
                }
            } catch (IOException | IllegalArgumentException e) {
                problems.add("Report " + index + " skipped: " + rootMessage(e));
            }
            index++;
        }
        snapshot = index(valid);
        warnings = Collections.unmodifiableList(problems);
    }

    /**
     * Validates, persists and stores a new occupancy report timestamped with the repository clock.
     *
     * @param spotId id of an existing study space
     * @param level  LOW, MODERATE or HIGH
     * @return the stored report
     * @throws UnknownStudySpotException if spotId does not exist (server: HTTP 404)
     * @throws IllegalArgumentException  if level is null or UNKNOWN (server: HTTP 400)
     * @throws IOException               if the report could not be persisted; nothing is stored
     */
    public synchronized OccupancyReport submit(String spotId, Crowding level) throws IOException {
        if (spotId == null || spots.findById(spotId.trim()).isEmpty()) {
            throw new UnknownStudySpotException(spotId);
        }
        if (level == null || level == Crowding.UNKNOWN) {
            throw new IllegalArgumentException("occupancy level must be LOW, MODERATE or HIGH");
        }
        Instant now = clock.instant();
        OccupancyReport report = OccupancyReport.create(spotId.trim(), level, now);

        List<OccupancyReport> next = freshReports(now);
        next.add(report);
        persist(next);          // disk first ...
        snapshot = index(next); // ... then memory
        return report;
    }

    /**
     * @return unmodifiable list of retained reports for the space, oldest first (possibly empty)
     * @throws UnknownStudySpotException if spotId does not exist
     */
    public List<OccupancyReport> getReports(String spotId) {
        if (spotId == null || spots.findById(spotId).isEmpty()) {
            throw new UnknownStudySpotException(spotId);
        }
        List<OccupancyReport> list = snapshot.get(spotId);
        return list == null ? Collections.<OccupancyReport>emptyList() : list;
    }

    /** @return notes about records skipped during the last {@link #load()} */
    public List<String> getWarnings() {
        return warnings;
    }

    // ---- internals -------------------------------------------------------------------------

    private List<OccupancyReport> freshReports(Instant now) {
        Instant cutoff = now.minus(retention);
        List<OccupancyReport> fresh = new ArrayList<>();
        for (List<OccupancyReport> list : snapshot.values()) {
            for (OccupancyReport r : list) {
                if (!r.getInstant().isBefore(cutoff)) {
                    fresh.add(r);
                }
            }
        }
        return fresh;
    }

    private static Map<String, List<OccupancyReport>> index(Collection<OccupancyReport> reports) {
        Map<String, List<OccupancyReport>> grouped = new LinkedHashMap<>();
        for (OccupancyReport r : reports) {
            grouped.computeIfAbsent(r.getSpotId(), k -> new ArrayList<>()).add(r);
        }
        Map<String, List<OccupancyReport>> frozen = new LinkedHashMap<>();
        for (Map.Entry<String, List<OccupancyReport>> e : grouped.entrySet()) {
            List<OccupancyReport> sorted = new ArrayList<>(e.getValue());
            sorted.sort(Comparator.comparing(OccupancyReport::getInstant));
            frozen.put(e.getKey(), Collections.unmodifiableList(sorted));
        }
        return Collections.unmodifiableMap(frozen);
    }

    private void persist(List<OccupancyReport> reports) throws IOException {
        if (storagePath == null) {
            return;
        }
        Path absolute = storagePath.toAbsolutePath();
        Path parent = absolute.getParent();
        Files.createDirectories(parent);
        Path tmp = Files.createTempFile(parent, "occupancy-", ".tmp");
        try {
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), reports);
            try {
                Files.move(tmp, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static String rootMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null) {
            cur = cur.getCause();
        }
        return cur.getMessage();
    }
}
