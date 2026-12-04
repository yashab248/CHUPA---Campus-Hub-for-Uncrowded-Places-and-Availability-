package ca.ubc.chupa.processing;

import static org.junit.jupiter.api.Assertions.*;

import ca.ubc.chupa.model.StudySpot.Crowding;
import ca.ubc.chupa.model.OccupancyReport;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class OccupancyEstimatorTest {

    private static final Instant NOW = Instant.parse("2026-11-26T18:00:00Z");
    private final OccupancyEstimator estimator = new OccupancyEstimator(); // half-life 30, max age 120

    private static OccupancyReport report(String id, Crowding level, long minutesAgo) {
        return new OccupancyReport(id, "spot", level, NOW.minus(minutesAgo, ChronoUnit.MINUTES).toString());
    }

    @Test
    void noReportsIsUnavailable() {
        OccupancyEstimate e = estimator.estimate(Collections.emptyList(), NOW);
        assertFalse(e.isAvailable());
        assertEquals(Crowding.UNKNOWN, e.getCategory());
        assertNull(e.getValue());
        assertEquals(0, e.getReportsUsed());
    }

    @Test
    void singleReportDeterminesCategory() {
        for (Crowding c : new Crowding[]{Crowding.LOW, Crowding.MODERATE, Crowding.HIGH}) {
            OccupancyEstimate e = estimator.estimate(List.of(report("a", c, 10)), NOW);
            assertEquals(c, e.getCategory());
            assertEquals(1, e.getReportsUsed());
        }
    }

    @Test
    void recentReportsOutweighOlderOnes() {
        List<OccupancyReport> highIsRecent = List.of(report("a", Crowding.HIGH, 0), report("b", Crowding.LOW, 60));
        List<OccupancyReport> lowIsRecent = List.of(report("c", Crowding.LOW, 0), report("d", Crowding.HIGH, 60));
        assertEquals(Crowding.HIGH, estimator.estimate(highIsRecent, NOW).getCategory());
        assertEquals(Crowding.LOW, estimator.estimate(lowIsRecent, NOW).getCategory());
    }

    @Test
    void weightHalvesAtHalfLife() {
        // HIGH now (w=1) and LOW 30 min ago (w=0.5): (3*1 + 1*0.5) / 1.5
        OccupancyEstimate e = estimator.estimate(
                List.of(report("a", Crowding.HIGH, 0), report("b", Crowding.LOW, 30)), NOW);
        assertEquals(3.5 / 1.5, e.getValue(), 1e-9);
    }

    @Test
    void equalAgeMixAveragesToModerate() {
        OccupancyEstimate e = estimator.estimate(
                List.of(report("a", Crowding.LOW, 5), report("b", Crowding.HIGH, 5)), NOW);
        assertEquals(2.0, e.getValue(), 1e-9);
        assertEquals(Crowding.MODERATE, e.getCategory());
    }

    @Test
    void staleReportsAreExcluded() {
        OccupancyEstimate e = estimator.estimate(List.of(report("a", Crowding.HIGH, 121)), NOW);
        assertFalse(e.isAvailable());

        OccupancyEstimate mixed = estimator.estimate(
                List.of(report("a", Crowding.HIGH, 121), report("b", Crowding.LOW, 1)), NOW);
        assertEquals(1, mixed.getReportsUsed());
        assertEquals(Crowding.LOW, mixed.getCategory());
    }

    @Test
    void reportExactlyAtMaxAgeIsIncluded() {
        assertTrue(estimator.estimate(List.of(report("a", Crowding.HIGH, 120)), NOW).isAvailable());
    }

    @Test
    void slightlyFutureReportsCountAsNowButFarFutureIgnored() {
        OccupancyReport nearFuture = new OccupancyReport("a", "spot", Crowding.HIGH, NOW.plusSeconds(60).toString());
        OccupancyReport farFuture = new OccupancyReport("b", "spot", Crowding.LOW, NOW.plus(1, ChronoUnit.HOURS).toString());
        assertTrue(estimator.estimate(List.of(nearFuture), NOW).isAvailable());
        assertFalse(estimator.estimate(List.of(farFuture), NOW).isAvailable());
    }

    @Test
    void doesNotMutateInput() {
        List<OccupancyReport> input = new ArrayList<>(List.of(report("a", Crowding.LOW, 1)));
        estimator.estimate(input, NOW);
        assertEquals(1, input.size());
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> new OccupancyEstimator(0, 60));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyEstimator(30, -1));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyEstimator(Double.NaN, 60));
    }

    @Test
    void reportValidationRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> new OccupancyReport("a", "s", Crowding.UNKNOWN, NOW.toString()));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyReport("a", "s", null, NOW.toString()));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyReport("", "s", Crowding.LOW, NOW.toString()));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyReport("a", " ", Crowding.LOW, NOW.toString()));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyReport("a", "s", Crowding.LOW, "yesterday"));
        assertThrows(IllegalArgumentException.class, () -> new OccupancyReport("a", "s", Crowding.LOW, null));
    }
}
