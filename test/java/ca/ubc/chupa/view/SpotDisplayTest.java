package ca.ubc.chupa.view;

import org.junit.jupiter.api.Test;
import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Tests the view-side extension model without depending on backend implementation. */
class SpotDisplayTest {
    @Test void builderCopiesHoursAndExposesUnmodifiableSnapshot() {
        Map<DayOfWeek, SpotDisplay.Hours> hours = new EnumMap<>(DayOfWeek.class);
        hours.put(DayOfWeek.MONDAY, new SpotDisplay.Hours(false, "08:00", "22:00"));
        SpotDisplay spot = SpotDisplay.builder("ikb", "IKB", "Library")
                .weeklyHours(hours).crowd(SpotDisplay.Crowd.UNKNOWN).build();
        hours.clear();
        assertEquals("08:00", spot.weeklyHours.get(DayOfWeek.MONDAY).opens);
        assertThrows(UnsupportedOperationException.class,
                () -> spot.weeklyHours.clear());
    }

    @Test void extendedAttributesAreOptional() {
        SpotDisplay spot = SpotDisplay.builder("x", "Spot", "Building").build();
        assertNull(spot.recommendationScore);
        assertNull(spot.latitude);
        assertEquals(SpotDisplay.Crowd.UNKNOWN, spot.crowd);
    }

    @Test void rejectsInvalidScoresAndCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> SpotDisplay.builder("x", "Spot", "Building").recommendationScore(101));
        assertThrows(IllegalArgumentException.class,
                () -> SpotDisplay.builder("x", "Spot", "Building").coordinates(91.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> SpotDisplay.builder("x", "Spot", "Building").coordinates(49.0, null));
    }

    @Test void reviewValidationBounds() {
        assertThrows(IllegalArgumentException.class, () -> new ReviewDraft(0, "Good"));
        assertThrows(IllegalArgumentException.class, () -> new ReviewDraft(6, "Good"));
        assertEquals("Great", new ReviewDraft(5, " Great ").getComment());
    }
}
