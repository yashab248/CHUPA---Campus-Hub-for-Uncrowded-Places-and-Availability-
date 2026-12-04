package ca.ubc.chupa.model;

import ca.ubc.chupa.model.StudySpot.Crowding;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.UUID;

/**
 * Immutable ADT: one community-submitted occupancy observation for a study space.
 *
 * <p>Rep invariant: id and spotId are non-blank; level is LOW, MODERATE or HIGH (never UNKNOWN);
 * timestamp is non-null.
 * <p>JSON form: id, spotId, level, timestamp (ISO-8601 instant, e.g. "2026-11-26T18:00:00Z").
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public final class OccupancyReport {

    private final String id;
    private final String spotId;
    private final Crowding level;
    private final Instant timestamp;

    /**
     * @param timestamp ISO-8601 instant text
     * @throws IllegalArgumentException if any rep-invariant condition is violated or the
     *                                  timestamp cannot be parsed
     */
    @JsonCreator
    public OccupancyReport(
            @JsonProperty("id") String id,
            @JsonProperty("spotId") String spotId,
            @JsonProperty("level") Crowding level,
            @JsonProperty("timestamp") String timestamp) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("report id must be non-blank");
        }
        if (spotId == null || spotId.trim().isEmpty()) {
            throw new IllegalArgumentException("spotId must be non-blank");
        }
        if (level == null || level == Crowding.UNKNOWN) {
            throw new IllegalArgumentException("occupancy level must be LOW, MODERATE or HIGH");
        }
        if (timestamp == null) {
            throw new IllegalArgumentException("timestamp is required");
        }
        try {
            this.timestamp = Instant.parse(timestamp.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("timestamp must be an ISO-8601 instant: " + timestamp, e);
        }
        this.id = id.trim();
        this.spotId = spotId.trim();
        this.level = level;
    }

    /** Creates a new report with a random unique id. */
    public static OccupancyReport create(String spotId, Crowding level, Instant now) {
        return new OccupancyReport(UUID.randomUUID().toString(), spotId, level, now.toString());
    }

    @JsonProperty("id")
    public String getId() { return id; }

    @JsonProperty("spotId")
    public String getSpotId() { return spotId; }

    @JsonProperty("level")
    public Crowding getLevel() { return level; }

    /** @return ISO-8601 text of the submission time (the JSON form) */
    @JsonProperty("timestamp")
    public String getTimestampText() { return timestamp.toString(); }

    /** @return the submission time as an Instant */
    @JsonIgnore
    public Instant getInstant() { return timestamp; }

    @Override
    public boolean equals(Object o) {
        return o instanceof OccupancyReport && id.equals(((OccupancyReport) o).id);
    }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public String toString() { return "OccupancyReport[" + spotId + " " + level + " @" + timestamp + "]"; }
}
