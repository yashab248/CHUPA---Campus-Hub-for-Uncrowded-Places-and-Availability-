package ca.ubc.chupa.view;

import java.time.DayOfWeek;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * View-owned, immutable snapshot. The shared StudySpot model stays untouched.
 * Optional extension data can be supplied by recommendation/occupancy services
 * without changing the Swing layout or requiring any particular API response shape.
 */
public final class SpotDisplay {
    public enum Crowd { LOW, MODERATE, HIGH, UNKNOWN }
    public static final class Hours {
        public final boolean closed;
        public final String opens, closes;
        public Hours(boolean closed, String opens, String closes) {
            this.closed = closed;
            this.opens = opens;
            this.closes = closes;
        }
    }

    public final String id, name, building;
    public final boolean individual, group, outlets;
    public final Crowd crowd;
    public final Map<DayOfWeek, Hours> weeklyHours;
    public final Integer recommendationScore; // optional; backend-produced, 0-100
    public final Double distanceKm;           // optional; distance type identified in UI
    public final Double latitude, longitude;   // optional; for future map integration
    public final String sourceLabel;           // optional e.g. "Community reports"

    private SpotDisplay(Builder b) {
        id = requireText(b.id, "id");
        name = requireText(b.name, "name");
        building = requireText(b.building, "building");
        individual = b.individual;
        group = b.group;
        outlets = b.outlets;
        crowd = Objects.requireNonNull(b.crowd, "crowd");
        EnumMap<DayOfWeek, Hours> copy = new EnumMap<>(DayOfWeek.class);
        copy.putAll(b.weeklyHours);
        weeklyHours = Collections.unmodifiableMap(copy);
        recommendationScore = b.recommendationScore;
        distanceKm = b.distanceKm;
        latitude = b.latitude;
        longitude = b.longitude;
        sourceLabel = b.sourceLabel;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }

    public Builder toBuilder() {
        return builder(id, name, building)
                .individual(individual).group(group).outlets(outlets).crowd(crowd)
                .weeklyHours(weeklyHours).recommendationScore(recommendationScore)
                .distanceKm(distanceKm).coordinates(latitude, longitude)
                .sourceLabel(sourceLabel);
    }

    public static Builder builder(String id, String name, String building) {
        return new Builder(id, name, building);
    }

    public static final class Builder {
        private final String id, name, building;
        private boolean individual, group, outlets;
        private Crowd crowd = Crowd.UNKNOWN;
        private final Map<DayOfWeek, Hours> weeklyHours = new EnumMap<>(DayOfWeek.class);
        private Integer recommendationScore;
        private Double distanceKm, latitude, longitude;
        private String sourceLabel;

        private Builder(String id, String name, String building) {
            this.id = id; this.name = name; this.building = building;
        }
        public Builder individual(boolean v) { individual = v; return this; }
        public Builder group(boolean v) { group = v; return this; }
        public Builder outlets(boolean v) { outlets = v; return this; }
        public Builder crowd(Crowd v) { crowd = v; return this; }
        public Builder weeklyHours(Map<DayOfWeek, Hours> v) {
            weeklyHours.clear();
            if (v != null) weeklyHours.putAll(v);
            return this;
        }
        public Builder hours(DayOfWeek d, Hours h) { weeklyHours.put(d, h); return this; }
        public Builder recommendationScore(Integer v) {
            if (v != null && (v < 0 || v > 100)) throw new IllegalArgumentException("Score must be 0..100");
            recommendationScore = v;
            return this;
        }
        public Builder distanceKm(Double v) {
            if (v != null && (v < 0 || !Double.isFinite(v))) throw new IllegalArgumentException("Invalid distance");
            distanceKm = v;
            return this;
        }
        public Builder coordinates(Double lat, Double lon) {
            if ((lat == null) != (lon == null)) throw new IllegalArgumentException("Coordinates must be paired");
            if (lat != null && (!Double.isFinite(lat) || !Double.isFinite(lon)
                    || lat < -90 || lat > 90 || lon < -180 || lon > 180)) {
                throw new IllegalArgumentException("Invalid coordinates");
            }
            latitude = lat; longitude = lon; return this;
        }
        public Builder sourceLabel(String v) { sourceLabel = v; return this; }
        public SpotDisplay build() { return new SpotDisplay(this); }
    }
}
