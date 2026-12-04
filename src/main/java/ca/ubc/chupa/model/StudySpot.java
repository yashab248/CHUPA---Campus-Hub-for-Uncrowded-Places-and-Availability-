package ca.ubc.chupa.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.DayOfWeek;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable ADT representing one study space (requirements R01-R08).
 *
 * <p>Rep invariant:
 * <ul>
 *   <li>id, name, building are non-blank; crowding is non-null;</li>
 *   <li>weeklyHours has an entry for every DayOfWeek, with no null values;</li>
 *   <li>latitude and longitude are either both null or both finite and within
 *       [-90, 90] and [-180, 180] respectively.</li>
 * </ul>
 *
 * <p>JSON form: id, name, building, individualStudy, groupStudy, chargingOutlets, crowding,
 * weeklyHours, and the optional accessibleEntry, crowdingTimestamp, latitude, longitude,
 * noiseLevel.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public final class StudySpot {

    /**
     * Recorded crowding category (a dataset label, not a live measurement).
     * UNKNOWN indicates unavailable crowding information.
     */
    public enum Crowding {
        LOW, MODERATE, HIGH, UNKNOWN
    }

    private final String id;
    private final String name;
    private final String building;
    private final boolean individualStudy;
    private final boolean groupStudy;
    private final boolean chargingOutlets;
    private final Crowding crowding;
    private final Map<DayOfWeek, DailyHours> weeklyHours;
    private final boolean accessibleEntry;
    private final String crowdingTimestamp;
    private final Double latitude;
    private final Double longitude;
    private final NoiseLevel noiseLevel;

    /**
     * Full constructor, used by Jackson.
     *
     * @param latitude   degrees north, or null if unknown
     * @param longitude  degrees east, or null if unknown
     * @param noiseLevel recorded noise level, or null if unknown
     * @throws IllegalArgumentException if any rep-invariant condition is violated
     */
    @JsonCreator
    public StudySpot(
            @JsonProperty("id") String id,
            @JsonProperty("name") String name,
            @JsonProperty("building") String building,
            @JsonProperty("individualStudy") boolean individualStudy,
            @JsonProperty("groupStudy") boolean groupStudy,
            @JsonProperty("chargingOutlets") boolean chargingOutlets,
            @JsonProperty("crowding") Crowding crowding,
            @JsonProperty("weeklyHours") Map<DayOfWeek, DailyHours> weeklyHours,
            @JsonProperty("accessibleEntry") boolean accessibleEntry,
            @JsonProperty("crowdingTimestamp") String crowdingTimestamp,
            @JsonProperty("latitude") Double latitude,
            @JsonProperty("longitude") Double longitude,
            @JsonProperty("noiseLevel") NoiseLevel noiseLevel) {

        requireNonBlank(id, "id");
        requireNonBlank(name, "name");
        requireNonBlank(building, "building");
        if (crowding == null) {
            throw new IllegalArgumentException("crowding is required (LOW, MODERATE, HIGH, UNKNOWN)");
        }
        if (weeklyHours == null) {
            throw new IllegalArgumentException("weeklyHours is required");
        }
        EnumMap<DayOfWeek, DailyHours> copy = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            DailyHours h = weeklyHours.get(d);
            if (h == null) {
                throw new IllegalArgumentException("weeklyHours is missing an entry for " + d);
            }
            copy.put(d, h);
        }
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException("latitude and longitude must be provided together");
        }
        if (latitude != null) {
            if (!(latitude >= -90.0 && latitude <= 90.0)) {
                throw new IllegalArgumentException("latitude out of range: " + latitude);
            }
            if (!(longitude >= -180.0 && longitude <= 180.0)) {
                throw new IllegalArgumentException("longitude out of range: " + longitude);
            }
        }

        this.id = id.trim();
        this.name = name.trim();
        this.building = building.trim();
        this.individualStudy = individualStudy;
        this.groupStudy = groupStudy;
        this.chargingOutlets = chargingOutlets;
        this.crowding = crowding;
        this.weeklyHours = Collections.unmodifiableMap(copy);
        this.accessibleEntry = accessibleEntry;
        this.crowdingTimestamp = crowdingTimestamp;
        this.latitude = latitude;
        this.longitude = longitude;
        this.noiseLevel = noiseLevel;
    }

    /**
     * Core constructor shared with the client and server (no location or noise data).
     *
     * @throws IllegalArgumentException if any rep-invariant condition is violated
     */
    public StudySpot(String id, String name, String building, boolean individualStudy,
                     boolean groupStudy, boolean chargingOutlets, Crowding crowding,
                     Map<DayOfWeek, DailyHours> weeklyHours) {
        this(id, name, building, individualStudy, groupStudy, chargingOutlets, crowding,
                weeklyHours, false, null, null, null, null);
    }

    private static void requireNonBlank(String s, String field) {
        if (s == null || s.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must be non-blank");
        }
    }

    @JsonProperty("id")
    public String getId() { return id; }

    @JsonProperty("name")
    public String getName() { return name; }

    @JsonProperty("building")
    public String getBuilding() { return building; }

    @JsonProperty("individualStudy")
    public boolean supportsIndividualStudy() { return individualStudy; }

    @JsonProperty("groupStudy")
    public boolean supportsGroupStudy() { return groupStudy; }

    @JsonProperty("chargingOutlets")
    public boolean hasChargingOutlets() { return chargingOutlets; }

    @JsonProperty("crowding")
    public Crowding getCrowding() { return crowding; }

    /** @return unmodifiable map with exactly one entry per day of the week */
    @JsonProperty("weeklyHours")
    public Map<DayOfWeek, DailyHours> getWeeklyHours() { return weeklyHours; }

    @JsonProperty("accessibleEntry")
    public boolean isAccessibleEntry() { return accessibleEntry; }

    /** @return ISO-8601 timestamp text of when crowding was recorded, or null */
    @JsonProperty("crowdingTimestamp")
    public String getCrowdingTimestamp() { return crowdingTimestamp; }

    /** @return latitude in degrees, or null if not recorded */
    @JsonProperty("latitude")
    public Double getLatitude() { return latitude; }

    /** @return longitude in degrees, or null if not recorded */
    @JsonProperty("longitude")
    public Double getLongitude() { return longitude; }

    /** @return true if both coordinates are recorded */
    public boolean hasLocation() { return latitude != null && longitude != null; }

    /** @return recorded noise level, or null if not recorded */
    @JsonProperty("noiseLevel")
    public NoiseLevel getNoiseLevel() { return noiseLevel; }

    @Override
    public boolean equals(Object o) {
        return o instanceof StudySpot && id.equals(((StudySpot) o).id);
    }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public String toString() { return name + " (" + building + ")"; }
}
