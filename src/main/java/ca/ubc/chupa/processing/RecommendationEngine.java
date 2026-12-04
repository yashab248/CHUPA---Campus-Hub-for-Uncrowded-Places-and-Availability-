package ca.ubc.chupa.processing;

import ca.ubc.chupa.model.StudySpot.Crowding;
import ca.ubc.chupa.model.NoiseLevel;
import ca.ubc.chupa.model.StudySpot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Multi-criteria recommendation ranking.
 *
 * <p>Algorithm:
 * <ol>
 *   <li>Eliminate spaces missing a <em>required</em> amenity (and, if a radius is set, spaces
 *       outside it or with unknown location). Hard constraints are never traded off against score.</li>
 *   <li>Score each remaining space on four criteria, each normalized to 0-100:
 *     <ul>
 *       <li><b>Quietness Q</b>: QUIET 100, MODERATE 50, LIVELY 0;</li>
 *       <li><b>Occupancy O</b>: from the time-weighted estimate v in [1,3]: O = (3 - v)/2 * 100;</li>
 *       <li><b>Distance D</b>: D = 100 * (1 - d/range), clamped to [0,100], d by Haversine;</li>
 *       <li><b>Amenities A</b>: percentage of <em>preferred</em> amenities provided.</li>
 *     </ul></li>
 *   <li>Combine: S = wQ*Q + wO*O + wD*D + wA*A with normalized weights.</li>
 *   <li>Sort by S descending (ties: name, then id) and return the top {@code limit}.</li>
 * </ol>
 *
 * <p>Missing data never produces a misleading extreme: an unknown noise level or an unknown
 * occupancy scores a neutral 50 and a note is attached to the result. When occupancy reports are
 * unavailable the dataset's recorded crowding label is used as a fallback. If the request has no
 * origin, distance is not applicable and its weight is redistributed over the other criteria.
 *
 * <p>The engine is stateless and thread-safe. Complexity: O(n) scoring plus O(n log n) sorting.
 */
public final class RecommendationEngine {

    private static final double NEUTRAL = 50.0;

    /**
     * @param spots     candidate study spaces, non-null (not modified)
     * @param request   what the student wants, non-null
     * @param occupancy supplies the occupancy estimate for a space, non-null
     *                  (e.g. {@code occupancyService::estimateFor})
     * @return ranked recommendations, best first, at most {@code request.getLimit()} long
     */
    public List<Recommendation> recommend(Collection<StudySpot> spots,
                                          RecommendationRequest request,
                                          Function<StudySpot, OccupancyEstimate> occupancy) {
        Objects.requireNonNull(spots, "spots");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(occupancy, "occupancy");

        ScoreWeights w = request.hasOrigin() ? request.getWeights() : request.getWeights().withoutDistance();
        List<Recommendation> results = new ArrayList<>();

        for (StudySpot spot : spots) {
            if (!meetsRequirements(spot, request)) {
                continue;
            }
            Double distance = distanceTo(spot, request);
            Double radius = request.getMaxDistanceMeters();
            if (radius != null && (distance == null || distance > radius)) {
                continue;
            }

            List<String> notes = new ArrayList<>();
            double q = quietScore(spot, notes);
            double o = occupancyScore(spot, occupancy.apply(spot), notes);
            double d = 0.0;
            if (request.hasOrigin()) {
                d = distanceScore(distance, request.getWalkingRangeMeters(), notes);
            }
            double a = amenitiesScore(spot, request);

            double total = w.getQuiet() * q + w.getOccupancy() * o + w.getDistance() * d + w.getAmenities() * a;
            results.add(new Recommendation(spot, total, q, o, d, a, distance, notes));
        }

        results.sort(Comparator
                .comparingDouble(Recommendation::getScore).reversed()
                .thenComparing(r -> r.getSpot().getName())
                .thenComparing(r -> r.getSpot().getId()));

        int n = Math.min(request.getLimit(), results.size());
        return new ArrayList<>(results.subList(0, n));
    }

    private static boolean meetsRequirements(StudySpot spot, RecommendationRequest request) {
        for (Amenity a : request.getRequired()) {
            if (!a.isProvidedBy(spot)) {
                return false;
            }
        }
        return true;
    }

    private static Double distanceTo(StudySpot spot, RecommendationRequest request) {
        if (!request.hasOrigin() || !spot.hasLocation()) {
            return null;
        }
        return GeoUtils.haversineMeters(request.getOriginLatitude(), request.getOriginLongitude(),
                spot.getLatitude(), spot.getLongitude());
    }

    static double quietScore(StudySpot spot, List<String> notes) {
        NoiseLevel level = spot.getNoiseLevel();
        if (level == null) {
            notes.add("Noise level not recorded; quietness scored neutrally");
            return NEUTRAL;
        }
        switch (level) {
            case QUIET: return 100.0;
            case MODERATE: return 50.0;
            default: return 0.0;
        }
    }

    static double occupancyScore(StudySpot spot, OccupancyEstimate estimate, List<String> notes) {
        if (estimate != null && estimate.isAvailable()) {
            double v = estimate.getValue();
            return clamp((3.0 - v) / 2.0 * 100.0);
        }
        Crowding recorded = spot.getCrowding();
        switch (recorded) {
            case LOW:
                notes.add("No recent occupancy reports; used recorded crowding label");
                return 100.0;
            case MODERATE:
                notes.add("No recent occupancy reports; used recorded crowding label");
                return 50.0;
            case HIGH:
                notes.add("No recent occupancy reports; used recorded crowding label");
                return 0.0;
            default:
                notes.add("Occupancy information unavailable; scored neutrally");
                return NEUTRAL;
        }
    }

    static double distanceScore(Double distanceMeters, double rangeMeters, List<String> notes) {
        if (distanceMeters == null) {
            notes.add("Location not recorded; distance scored neutrally");
            return NEUTRAL;
        }
        return clamp(100.0 * (1.0 - distanceMeters / rangeMeters));
    }

    static double amenitiesScore(StudySpot spot, RecommendationRequest request) {
        if (request.getPreferred().isEmpty()) {
            return 100.0; // nothing was asked for, so nothing is missed
        }
        int matched = 0;
        for (Amenity a : request.getPreferred()) {
            if (a.isProvidedBy(spot)) {
                matched++;
            }
        }
        return 100.0 * matched / request.getPreferred().size();
    }

    private static double clamp(double x) {
        return Math.max(0.0, Math.min(100.0, x));
    }
}
