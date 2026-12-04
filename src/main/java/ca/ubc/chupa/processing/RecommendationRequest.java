package ca.ubc.chupa.processing;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable description of what a student wants. Build with {@link #builder()}.
 *
 * <ul>
 *   <li><b>required</b> amenities are hard constraints: spaces lacking one are eliminated;</li>
 *   <li><b>preferred</b> amenities only influence the amenities score;</li>
 *   <li>an <b>origin</b> enables distance scoring; an optional <b>maxDistance</b> is a hard radius;</li>
 *   <li><b>weights</b> set the relative importance of the four criteria.</li>
 * </ul>
 */
public final class RecommendationRequest {

    public static final double DEFAULT_WALKING_RANGE_METERS = 1500.0;
    public static final int DEFAULT_LIMIT = 10;

    private final Set<Amenity> required;
    private final Set<Amenity> preferred;
    private final ScoreWeights weights;
    private final Double originLatitude;
    private final Double originLongitude;
    private final Double maxDistanceMeters;
    private final double walkingRangeMeters;
    private final int limit;

    private RecommendationRequest(Builder b) {
        this.required = Collections.unmodifiableSet(EnumSet.copyOf(b.required));
        Set<Amenity> pref = EnumSet.copyOf(b.preferred);
        pref.removeAll(this.required); // an amenity that is mandatory is already guaranteed
        this.preferred = Collections.unmodifiableSet(pref);
        this.weights = b.weights;
        this.originLatitude = b.originLatitude;
        this.originLongitude = b.originLongitude;
        this.maxDistanceMeters = b.maxDistanceMeters;
        this.walkingRangeMeters = b.walkingRangeMeters;
        this.limit = b.limit;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Set<Amenity> getRequired() { return required; }
    public Set<Amenity> getPreferred() { return preferred; }
    public ScoreWeights getWeights() { return weights; }
    public boolean hasOrigin() { return originLatitude != null; }
    public Double getOriginLatitude() { return originLatitude; }
    public Double getOriginLongitude() { return originLongitude; }
    /** @return hard radius in metres, or null if no radius was requested */
    public Double getMaxDistanceMeters() { return maxDistanceMeters; }
    /** @return distance at which the distance score reaches 0 */
    public double getWalkingRangeMeters() { return walkingRangeMeters; }
    public int getLimit() { return limit; }

    /** Mutable builder; {@link #build()} validates. */
    public static final class Builder {
        private final Set<Amenity> required = EnumSet.noneOf(Amenity.class);
        private final Set<Amenity> preferred = EnumSet.noneOf(Amenity.class);
        private ScoreWeights weights = ScoreWeights.defaults();
        private Double originLatitude;
        private Double originLongitude;
        private Double maxDistanceMeters;
        private double walkingRangeMeters = DEFAULT_WALKING_RANGE_METERS;
        private int limit = DEFAULT_LIMIT;

        public Builder require(Amenity... amenities) {
            Collections.addAll(required, amenities);
            return this;
        }

        public Builder prefer(Amenity... amenities) {
            Collections.addAll(preferred, amenities);
            return this;
        }

        public Builder weights(ScoreWeights w) {
            this.weights = Objects.requireNonNull(w, "weights");
            return this;
        }

        /** @throws IllegalArgumentException if the coordinates are invalid */
        public Builder origin(double latitude, double longitude) {
            if (!GeoUtils.isValidCoordinate(latitude, longitude)) {
                throw new IllegalArgumentException("Invalid origin coordinates");
            }
            this.originLatitude = latitude;
            this.originLongitude = longitude;
            return this;
        }

        /** Only spaces within this straight-line radius of the origin are eligible. */
        public Builder maxDistanceMeters(double meters) {
            if (!(meters > 0) || Double.isInfinite(meters)) {
                throw new IllegalArgumentException("maxDistanceMeters must be positive and finite");
            }
            this.maxDistanceMeters = meters;
            return this;
        }

        public Builder walkingRangeMeters(double meters) {
            if (!(meters > 0) || Double.isInfinite(meters)) {
                throw new IllegalArgumentException("walkingRangeMeters must be positive and finite");
            }
            this.walkingRangeMeters = meters;
            return this;
        }

        public Builder limit(int n) {
            if (n < 1) {
                throw new IllegalArgumentException("limit must be at least 1");
            }
            this.limit = n;
            return this;
        }

        /** @throws IllegalArgumentException if a radius is requested without an origin */
        public RecommendationRequest build() {
            if (maxDistanceMeters != null && originLatitude == null) {
                throw new IllegalArgumentException("maxDistanceMeters requires an origin");
            }
            return new RecommendationRequest(this);
        }
    }
}
