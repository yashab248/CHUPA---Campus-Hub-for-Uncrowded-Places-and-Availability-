package ca.ubc.chupa.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Server-side study-space catalog backed by a local JSON file (requirements R27, R28, R34).
 * This is the only class that reads the dataset file.
 *
 * <p>Instances are immutable once loaded, so they are safe to share between request threads
 * without any locking.
 *
 * <p>Invalid individual records (blank fields, duplicate ids, bad hours) are skipped and reported
 * through {@link #getWarnings()} rather than crashing the server. A file that cannot be read, is
 * not valid JSON, is not a JSON array, or contains no valid records makes
 * {@link #load(Path)} throw an {@link IOException}.
 */
public final class StudySpotRepository {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Map<String, StudySpot> byId;
    private final List<StudySpot> spots;
    private final List<String> warnings;

    private StudySpotRepository(Map<String, StudySpot> byId, List<String> warnings) {
        this.byId = Collections.unmodifiableMap(byId);
        this.spots = Collections.unmodifiableList(new ArrayList<>(byId.values()));
        this.warnings = Collections.unmodifiableList(warnings);
    }

    /**
     * Loads and validates the catalog from a UTF-8 JSON array file.
     *
     * @param path location of the dataset file, non-null
     * @return a repository containing every valid record, in file order
     * @throws IOException if the file is unreadable, malformed, not a JSON array,
     *                     or contains no valid study spaces
     */
    public static StudySpotRepository load(Path path) throws IOException {
        if (path == null) {
            throw new IOException("Dataset path is null");
        }
        String text;
        try {
            text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IOException("Cannot read study-space dataset at " + path + ": " + e.getMessage(), e);
        }

        JsonNode root;
        try {
            root = MAPPER.readTree(text);
        } catch (IOException e) {
            throw new IOException("Study-space dataset is not valid JSON: " + e.getMessage(), e);
        }
        if (root == null || !root.isArray()) {
            throw new IOException("Study-space dataset must be a JSON array of records");
        }

        Map<String, StudySpot> byId = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        int index = 0;
        for (JsonNode node : root) {
            try {
                StudySpot spot = MAPPER.treeToValue(node, StudySpot.class);
                if (byId.containsKey(spot.getId())) {
                    problems.add("Record " + index + ": duplicate id '" + spot.getId() + "' skipped");
                } else {
                    byId.put(spot.getId(), spot);
                }
            } catch (IOException | IllegalArgumentException e) {
                problems.add("Record " + index + " skipped: " + rootMessage(e));
            }
            index++;
        }

        if (byId.isEmpty()) {
            throw new IOException("Dataset contains no valid study spaces. Problems: " + problems);
        }
        return new StudySpotRepository(byId, problems);
    }

    /** @return unmodifiable list of all loaded study spaces in file order */
    public List<StudySpot> getAll() {
        return spots;
    }

    /**
     * @param id study-space identifier (may be null)
     * @return the matching study space, or empty if there is none
     */
    public Optional<StudySpot> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(id));
    }

    /** @return human-readable notes about records skipped during loading */
    public List<String> getWarnings() {
        return warnings;
    }

    /** @return the shared mapper (so every component uses the same JSON configuration) */
    public static ObjectMapper mapper() {
        return MAPPER;
    }

    private static String rootMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null) {
            cur = cur.getCause();
        }
        return cur.getMessage();
    }
}
