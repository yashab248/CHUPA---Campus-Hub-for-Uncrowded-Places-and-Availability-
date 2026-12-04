package ca.ubc.chupa.processing;

import ca.ubc.chupa.model.StudySpot;

import java.util.Collections;
import java.util.List;

/**
 * Immutable ranked result: the study space, its overall score and the per-criterion scores
 * (all on a 0-100 scale), the straight-line distance if known, and notes explaining where scores
 * were based on missing or fallback data.
 */
public final class Recommendation {

    private final StudySpot spot;
    private final double score;
    private final double quietScore;
    private final double occupancyScore;
    private final double distanceScore;
    private final double amenitiesScore;
    private final Double distanceMeters;
    private final List<String> notes;

    Recommendation(StudySpot spot, double score, double quietScore, double occupancyScore,
                   double distanceScore, double amenitiesScore, Double distanceMeters, List<String> notes) {
        this.spot = spot;
        this.score = score;
        this.quietScore = quietScore;
        this.occupancyScore = occupancyScore;
        this.distanceScore = distanceScore;
        this.amenitiesScore = amenitiesScore;
        this.distanceMeters = distanceMeters;
        this.notes = Collections.unmodifiableList(notes);
    }

    public StudySpot getSpot() { return spot; }
    public double getScore() { return score; }
    public double getQuietScore() { return quietScore; }
    public double getOccupancyScore() { return occupancyScore; }
    public double getDistanceScore() { return distanceScore; }
    public double getAmenitiesScore() { return amenitiesScore; }
    /** @return straight-line distance in metres, or null if not computed */
    public Double getDistanceMeters() { return distanceMeters; }
    public List<String> getNotes() { return notes; }

    @Override
    public String toString() {
        return String.format("%s: %.1f", spot.getName(), score);
    }
}
