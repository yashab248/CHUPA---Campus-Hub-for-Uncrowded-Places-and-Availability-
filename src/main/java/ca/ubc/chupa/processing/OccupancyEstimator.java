package ca.ubc.chupa.processing;

import ca.ubc.chupa.model.StudySpot.Crowding;
import ca.ubc.chupa.model.OccupancyReport;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;

/**
 * Time-weighted occupancy estimation from community reports.
 *
 * <p>Each report with age t (minutes) receives the exponential-decay weight
 * <pre>    w = exp(-lambda * t),   lambda = ln(2) / halfLifeMinutes</pre>
 * so a report loses half of its influence every half-life. Reports older than maxAgeMinutes are
 * excluded entirely. With occupancy values o (LOW=1, MODERATE=2, HIGH=3) the estimate is
 * <pre>    O = sum(w_i * o_i) / sum(w_i)</pre>
 * and is mapped back to a category: O &lt; 5/3 is LOW, O &lt; 7/3 is MODERATE, otherwise HIGH.
 *
 * <p>If no reports fall inside the freshness window the estimate is
 * {@link OccupancyEstimate#unavailable()} rather than an unreliable guess.
 *
 * <p>Instances are immutable and stateless, hence thread-safe. Complexity is O(n) in the number of
 * reports.
 */
public final class OccupancyEstimator {

    public static final double DEFAULT_HALF_LIFE_MINUTES = 30.0;
    public static final double DEFAULT_MAX_AGE_MINUTES = 120.0;

    /** Reports timestamped further than this in the future are treated as clock errors and ignored. */
    private static final Duration FUTURE_TOLERANCE = Duration.ofMinutes(5);

    private static final double LOW_MODERATE_BOUNDARY = 5.0 / 3.0;
    private static final double MODERATE_HIGH_BOUNDARY = 7.0 / 3.0;

    private final double lambda;
    private final double maxAgeMinutes;

    public OccupancyEstimator() {
        this(DEFAULT_HALF_LIFE_MINUTES, DEFAULT_MAX_AGE_MINUTES);
    }

    /**
     * @param halfLifeMinutes minutes after which a report's weight halves, must be positive
     * @param maxAgeMinutes   reports older than this are ignored, must be positive
     * @throws IllegalArgumentException if a parameter is not positive and finite
     */
    public OccupancyEstimator(double halfLifeMinutes, double maxAgeMinutes) {
        if (!(halfLifeMinutes > 0) || Double.isInfinite(halfLifeMinutes)) {
            throw new IllegalArgumentException("halfLifeMinutes must be positive and finite");
        }
        if (!(maxAgeMinutes > 0) || Double.isInfinite(maxAgeMinutes)) {
            throw new IllegalArgumentException("maxAgeMinutes must be positive and finite");
        }
        this.lambda = Math.log(2.0) / halfLifeMinutes;
        this.maxAgeMinutes = maxAgeMinutes;
    }

    /**
     * @param reports reports for ONE study space, non-null (not modified)
     * @param now     the instant at which to evaluate report ages, non-null
     * @return the estimate, or {@link OccupancyEstimate#unavailable()}
     */
    public OccupancyEstimate estimate(Collection<OccupancyReport> reports, Instant now) {
        double weightedSum = 0.0;
        double weightTotal = 0.0;
        int used = 0;

        for (OccupancyReport r : reports) {
            long millis = Duration.between(r.getInstant(), now).toMillis();
            if (millis < -FUTURE_TOLERANCE.toMillis()) {
                continue; // implausibly far in the future
            }
            double ageMinutes = Math.max(0.0, millis / 60_000.0);
            if (ageMinutes > maxAgeMinutes) {
                continue; // outside the freshness window
            }
            double w = Math.exp(-lambda * ageMinutes);
            weightedSum += w * levelValue(r.getLevel());
            weightTotal += w;
            used++;
        }

        if (used == 0 || weightTotal <= 0.0) {
            return OccupancyEstimate.unavailable();
        }
        double value = weightedSum / weightTotal;
        return new OccupancyEstimate(toCategory(value), value, used);
    }

    /** @return 1, 2 or 3 for LOW, MODERATE or HIGH. @throws IllegalArgumentException for UNKNOWN */
    public static int levelValue(Crowding level) {
        switch (level) {
            case LOW: return 1;
            case MODERATE: return 2;
            case HIGH: return 3;
            default: throw new IllegalArgumentException("No numeric occupancy value for " + level);
        }
    }

    /** Maps a mean occupancy value in [1, 3] to a category. */
    static Crowding toCategory(double value) {
        if (value < LOW_MODERATE_BOUNDARY) return Crowding.LOW;
        if (value < MODERATE_HIGH_BOUNDARY) return Crowding.MODERATE;
        return Crowding.HIGH;
    }
}
