package ca.ubc.chupa.processing;

import ca.ubc.chupa.model.StudySpot.Crowding;

/**
 * Immutable result of an occupancy estimation.
 *
 * <p>If no sufficiently recent reports exist, the estimate is "unavailable": category is
 * {@link Crowding#UNKNOWN}, value is null and reportsUsed is 0. Callers must display this as
 * "occupancy information unavailable" rather than presenting a guess.
 */
public final class OccupancyEstimate {

    private static final OccupancyEstimate UNAVAILABLE = new OccupancyEstimate(Crowding.UNKNOWN, null, 0);

    private final Crowding category;
    private final Double value;
    private final int reportsUsed;

    OccupancyEstimate(Crowding category, Double value, int reportsUsed) {
        this.category = category;
        this.value = value;
        this.reportsUsed = reportsUsed;
    }

    public static OccupancyEstimate unavailable() {
        return UNAVAILABLE;
    }

    /** @return LOW, MODERATE or HIGH, or UNKNOWN when unavailable */
    public Crowding getCategory() { return category; }

    /** @return weighted mean occupancy in [1, 3], or null when unavailable */
    public Double getValue() { return value; }

    /** @return number of reports that contributed to the estimate */
    public int getReportsUsed() { return reportsUsed; }

    public boolean isAvailable() { return value != null; }

    @Override
    public String toString() {
        return isAvailable()
                ? String.format("%s (%.2f from %d reports)", category, value, reportsUsed)
                : "unavailable";
    }
}
