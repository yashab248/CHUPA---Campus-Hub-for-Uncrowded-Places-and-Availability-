package ca.ubc.chupa.processing;

import ca.ubc.chupa.model.StudySpot.Crowding;
import ca.ubc.chupa.model.OccupancyReport;
import ca.ubc.chupa.model.OccupancyRepository;
import ca.ubc.chupa.model.StudySpot;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;

/**
 * Facade combining stored reports with the estimator. This is the single entry point the server
 * layer needs for the occupancy endpoints:
 * <ul>
 *   <li>{@code GET  /spots/{id}/occupancy} calls {@link #estimate(String)}</li>
 *   <li>{@code POST /spots/{id}/occupancy} calls {@link #submit(String, Crowding)}</li>
 * </ul>
 */
public final class OccupancyService {

    private final OccupancyRepository reports;
    private final OccupancyEstimator estimator;
    private final Clock clock;

    public OccupancyService(OccupancyRepository reports, OccupancyEstimator estimator, Clock clock) {
        this.reports = Objects.requireNonNull(reports, "reports");
        this.estimator = Objects.requireNonNull(estimator, "estimator");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public OccupancyService(OccupancyRepository reports) {
        this(reports, new OccupancyEstimator(), Clock.systemUTC());
    }

    /** @see OccupancyRepository#submit(String, Crowding) */
    public OccupancyReport submit(String spotId, Crowding level) throws IOException {
        return reports.submit(spotId, level);
    }

    /**
     * @return the current time-weighted estimate for the space
     * @throws ca.ubc.chupa.model.UnknownStudySpotException if spotId does not exist
     */
    public OccupancyEstimate estimate(String spotId) {
        return estimator.estimate(reports.getReports(spotId), clock.instant());
    }

    /** Convenience for {@link RecommendationEngine#recommend}: {@code service::estimateFor}. */
    public OccupancyEstimate estimateFor(StudySpot spot) {
        return estimate(spot.getId());
    }
}
