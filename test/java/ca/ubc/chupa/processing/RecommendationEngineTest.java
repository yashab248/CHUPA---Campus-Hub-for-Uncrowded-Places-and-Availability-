package ca.ubc.chupa.processing;

import static org.junit.jupiter.api.Assertions.*;

import ca.ubc.chupa.model.StudySpot.Crowding;
import ca.ubc.chupa.model.DailyHours;
import ca.ubc.chupa.model.NoiseLevel;
import ca.ubc.chupa.model.StudySpot;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RecommendationEngineTest {

    private final RecommendationEngine engine = new RecommendationEngine();

    // A point on UBC campus used as the student's origin.
    private static final double ORIGIN_LAT = 49.2669, ORIGIN_LON = -123.2493;

    private static Map<DayOfWeek, DailyHours> hours() {
        Map<DayOfWeek, DailyHours> m = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) m.put(d, new DailyHours(false, "08:00", "22:00"));
        return m;
    }

    private static StudySpot spot(String id, NoiseLevel noise, boolean outlets, Crowding crowding,
                                  Double lat, Double lon) {
        return new StudySpot(id, "Space " + id, "Bldg", true, true, outlets, crowding, hours(),
                true, null, lat, lon, noise);
    }

    private static OccupancyEstimate none(StudySpot s) {
        return OccupancyEstimate.unavailable();
    }

    private static List<String> ids(List<Recommendation> rs) {
        List<String> out = new ArrayList<>();
        for (Recommendation r : rs) out.add(r.getSpot().getId());
        return out;
    }

    @Test
    void requiredAmenityEliminatesNonMatchingSpaces() {
        List<StudySpot> spots = List.of(
                spot("a", NoiseLevel.QUIET, false, Crowding.LOW, null, null),
                spot("b", NoiseLevel.LIVELY, true, Crowding.HIGH, null, null));
        RecommendationRequest req = RecommendationRequest.builder().require(Amenity.CHARGING_OUTLETS).build();
        assertEquals(List.of("b"), ids(engine.recommend(spots, req, RecommendationEngineTest::none)));
    }

    @Test
    void quietSpaceOutranksLivelyWhenQuietnessIsWeighted() {
        List<StudySpot> spots = List.of(
                spot("lively", NoiseLevel.LIVELY, true, Crowding.LOW, null, null),
                spot("quiet", NoiseLevel.QUIET, true, Crowding.LOW, null, null));
        RecommendationRequest req = RecommendationRequest.builder()
                .weights(ScoreWeights.of(1, 0, 0, 0)).build();
        List<Recommendation> r = engine.recommend(spots, req, RecommendationEngineTest::none);
        assertEquals(List.of("quiet", "lively"), ids(r));
        assertEquals(100.0, r.get(0).getQuietScore(), 1e-9);
        assertEquals(0.0, r.get(1).getQuietScore(), 1e-9);
    }

    @Test
    void lowerEstimatedOccupancyRanksHigher() {
        StudySpot a = spot("busy", NoiseLevel.QUIET, true, Crowding.UNKNOWN, null, null);
        StudySpot b = spot("empty", NoiseLevel.QUIET, true, Crowding.UNKNOWN, null, null);
        RecommendationRequest req = RecommendationRequest.builder().weights(ScoreWeights.of(0, 1, 0, 0)).build();
        List<Recommendation> r = engine.recommend(List.of(a, b), req, s ->
                s.getId().equals("busy") ? new OccupancyEstimate(Crowding.HIGH, 3.0, 4)
                                         : new OccupancyEstimate(Crowding.LOW, 1.0, 4));
        assertEquals(List.of("empty", "busy"), ids(r));
        assertEquals(100.0, r.get(0).getOccupancyScore(), 1e-9);
        assertEquals(0.0, r.get(1).getOccupancyScore(), 1e-9);
    }

    @Test
    void closerSpaceScoresHigherWithOrigin() {
        StudySpot near = spot("near", NoiseLevel.MODERATE, true, Crowding.MODERATE, 49.2670, -123.2493);
        StudySpot far = spot("far", NoiseLevel.MODERATE, true, Crowding.MODERATE, 49.2600, -123.2493);
        RecommendationRequest req = RecommendationRequest.builder()
                .origin(ORIGIN_LAT, ORIGIN_LON).weights(ScoreWeights.of(0, 0, 1, 0)).build();
        List<Recommendation> r = engine.recommend(List.of(far, near), req, RecommendationEngineTest::none);
        assertEquals(List.of("near", "far"), ids(r));
        assertTrue(r.get(0).getDistanceMeters() < r.get(1).getDistanceMeters());
    }

    @Test
    void radiusExcludesFarAndLocationlessSpaces() {
        StudySpot near = spot("near", NoiseLevel.QUIET, true, Crowding.LOW, 49.2670, -123.2493);
        StudySpot far = spot("far", NoiseLevel.QUIET, true, Crowding.LOW, 49.2600, -123.2493);   // ~770 m
        StudySpot nowhere = spot("nowhere", NoiseLevel.QUIET, true, Crowding.LOW, null, null);
        RecommendationRequest req = RecommendationRequest.builder()
                .origin(ORIGIN_LAT, ORIGIN_LON).maxDistanceMeters(300).build();
        assertEquals(List.of("near"), ids(engine.recommend(List.of(near, far, nowhere), req, RecommendationEngineTest::none)));
    }

    @Test
    void withoutOriginDistanceIsIgnoredAndWeightsRedistribute() {
        // Quiet + empty + (no preferences => amenities 100): every active criterion is 100 => score 100.
        StudySpot s = spot("a", NoiseLevel.QUIET, true, Crowding.UNKNOWN, null, null);
        RecommendationRequest req = RecommendationRequest.builder().build();
        List<Recommendation> r = engine.recommend(List.of(s), req, x -> new OccupancyEstimate(Crowding.LOW, 1.0, 3));
        assertEquals(100.0, r.get(0).getScore(), 1e-9);
        assertNull(r.get(0).getDistanceMeters());
    }

    @Test
    void missingDataScoresNeutrallyAndExplainsWhy() {
        StudySpot s = spot("a", null, true, Crowding.UNKNOWN, null, null);
        RecommendationRequest req = RecommendationRequest.builder().origin(ORIGIN_LAT, ORIGIN_LON).build();
        Recommendation r = engine.recommend(List.of(s), req, RecommendationEngineTest::none).get(0);
        assertEquals(50.0, r.getQuietScore(), 1e-9);
        assertEquals(50.0, r.getOccupancyScore(), 1e-9);
        assertEquals(50.0, r.getDistanceScore(), 1e-9);
        assertEquals(3, r.getNotes().size());
    }

    @Test
    void fallsBackToRecordedCrowdingLabelWhenNoReports() {
        StudySpot s = spot("a", NoiseLevel.QUIET, true, Crowding.LOW, null, null);
        RecommendationRequest req = RecommendationRequest.builder().build();
        Recommendation r = engine.recommend(List.of(s), req, RecommendationEngineTest::none).get(0);
        assertEquals(100.0, r.getOccupancyScore(), 1e-9);
        assertFalse(r.getNotes().isEmpty());
    }

    @Test
    void preferredAmenitiesScoreIsFractionMatched() {
        StudySpot s = new StudySpot("a", "A", "B", true, false, true, Crowding.LOW, hours(), false, null, null, null, null);
        RecommendationRequest req = RecommendationRequest.builder()
                .prefer(Amenity.CHARGING_OUTLETS, Amenity.GROUP_STUDY, Amenity.INDIVIDUAL_STUDY, Amenity.ACCESSIBLE_ENTRY).build();
        assertEquals(50.0, RecommendationEngine.amenitiesScore(s, req), 1e-9); // 2 of 4
    }

    @Test
    void limitTruncatesAndTiesBreakByName() {
        List<StudySpot> spots = new ArrayList<>();
        for (String id : new String[]{"c", "a", "b"}) {
            spots.add(spot(id, NoiseLevel.QUIET, true, Crowding.LOW, null, null));
        }
        RecommendationRequest req = RecommendationRequest.builder().limit(2).build();
        assertEquals(List.of("a", "b"), ids(engine.recommend(spots, req, RecommendationEngineTest::none)));
    }

    @Test
    void weightsAreNormalized() {
        ScoreWeights w = ScoreWeights.of(3, 3, 2, 2);
        assertEquals(0.30, w.getQuiet(), 1e-9);
        assertEquals(0.30, w.getOccupancy(), 1e-9);
        assertEquals(0.20, w.getDistance(), 1e-9);
        assertEquals(0.20, w.getAmenities(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> ScoreWeights.of(0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> ScoreWeights.of(-1, 1, 1, 1));
    }

    @Test
    void invalidRequestsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> RecommendationRequest.builder().maxDistanceMeters(100).build());
        assertThrows(IllegalArgumentException.class, () -> RecommendationRequest.builder().origin(100, 0));
        assertThrows(IllegalArgumentException.class, () -> RecommendationRequest.builder().limit(0));
    }

    @Test
    void doesNotMutateInputCollection() {
        List<StudySpot> spots = new ArrayList<>(List.of(
                spot("b", NoiseLevel.LIVELY, true, Crowding.HIGH, null, null),
                spot("a", NoiseLevel.QUIET, true, Crowding.LOW, null, null)));
        engine.recommend(spots, RecommendationRequest.builder().build(), RecommendationEngineTest::none);
        assertEquals("b", spots.get(0).getId());
    }
}
