package ca.ubc.chupa.processing;

/**
 * Immutable, normalized weights for the four recommendation criteria. Weights are non-negative and
 * always sum to 1, so S = wQ*Q + wO*O + wD*D + wA*A stays on the same 0-100 scale as its inputs.
 */
public final class ScoreWeights {

    private static final ScoreWeights DEFAULTS = new ScoreWeights(0.30, 0.30, 0.20, 0.20);

    private final double quiet;
    private final double occupancy;
    private final double distance;
    private final double amenities;

    private ScoreWeights(double quiet, double occupancy, double distance, double amenities) {
        this.quiet = quiet;
        this.occupancy = occupancy;
        this.distance = distance;
        this.amenities = amenities;
    }

    /** @return the default 30/30/20/20 weighting from the project design */
    public static ScoreWeights defaults() {
        return DEFAULTS;
    }

    /**
     * Creates weights from relative importances; they are scaled to sum to 1.
     *
     * @throws IllegalArgumentException if any value is negative or non-finite, or all are zero
     */
    public static ScoreWeights of(double quiet, double occupancy, double distance, double amenities) {
        double[] v = {quiet, occupancy, distance, amenities};
        double sum = 0;
        for (double x : v) {
            if (Double.isNaN(x) || Double.isInfinite(x) || x < 0) {
                throw new IllegalArgumentException("weights must be finite and non-negative");
            }
            sum += x;
        }
        if (sum <= 0) {
            throw new IllegalArgumentException("at least one weight must be positive");
        }
        return new ScoreWeights(quiet / sum, occupancy / sum, distance / sum, amenities / sum);
    }

    /**
     * @return weights with the distance criterion removed and the rest rescaled to sum to 1. If no
     *         other criterion has weight, the remaining three are weighted equally.
     */
    ScoreWeights withoutDistance() {
        double rest = quiet + occupancy + amenities;
        if (rest <= 1e-12) {
            return new ScoreWeights(1.0 / 3, 1.0 / 3, 0.0, 1.0 / 3);
        }
        return new ScoreWeights(quiet / rest, occupancy / rest, 0.0, amenities / rest);
    }

    public double getQuiet() { return quiet; }
    public double getOccupancy() { return occupancy; }
    public double getDistance() { return distance; }
    public double getAmenities() { return amenities; }
}
