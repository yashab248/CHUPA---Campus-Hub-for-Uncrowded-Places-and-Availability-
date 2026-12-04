package ca.ubc.chupa.view;

import ca.ubc.chupa.model.DailyHours;
import ca.ubc.chupa.model.StudySpot;
import java.time.DayOfWeek;

/** One, explicit compatibility boundary with Jack's / Yash Kulkarni's shared model. */
public final class StudySpotPresentationMapper {
    private StudySpotPresentationMapper() {}

    public static SpotDisplay fromModel(StudySpot spot) {
        if (spot == null) throw new IllegalArgumentException("spot must not be null");
        SpotDisplay.Builder result = SpotDisplay.builder(spot.getId(), spot.getName(), spot.getBuilding())
                .individual(spot.supportsIndividualStudy())
                .group(spot.supportsGroupStudy())
                .outlets(spot.hasChargingOutlets())
                .crowd(SpotDisplay.Crowd.valueOf(spot.getCrowding().name()));
        for (DayOfWeek day : DayOfWeek.values()) {
            DailyHours hours = spot.getWeeklyHours().get(day);
            if (hours != null) {
                result.hours(day, new SpotDisplay.Hours(hours.isClosed(),
                        hours.getOpens(), hours.getCloses()));
            }
        }
        return result.build();
    }
}
