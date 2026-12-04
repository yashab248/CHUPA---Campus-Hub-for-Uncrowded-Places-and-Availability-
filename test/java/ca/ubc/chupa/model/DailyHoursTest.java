package ca.ubc.chupa.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DailyHoursTest {

    @Test
    void storesOpenInterval() {
        DailyHours h = new DailyHours(false, "08:00", "22:30");
        assertFalse(h.isClosed());
        assertEquals("08:00", h.getOpens());
        assertEquals("22:30", h.getCloses());
        assertEquals("08:00-22:30", h.toString());
    }

    @Test
    void closedDayHasNoTimes() {
        DailyHours h = new DailyHours(true, null, null);
        assertTrue(h.isClosed());
        assertNull(h.getOpens());
        assertNull(h.getCloses());
        assertEquals("CLOSED", h.toString());
    }

    @Test
    void closedIgnoresSuppliedTimes() {
        DailyHours h = new DailyHours(true, "08:00", "22:00");
        assertNull(h.getOpens());
        assertEquals(new DailyHours(true, null, null), h);
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> new DailyHours(false, null, "22:00"));
        assertThrows(IllegalArgumentException.class, () -> new DailyHours(false, "08:00", null));
        assertThrows(IllegalArgumentException.class, () -> new DailyHours(false, "garbage", "22:00"));
        assertThrows(IllegalArgumentException.class, () -> new DailyHours(false, "25:00", "26:00"));
        assertThrows(IllegalArgumentException.class, () -> new DailyHours(false, "22:00", "08:00"));
        assertThrows(IllegalArgumentException.class, () -> new DailyHours(false, "08:00", "08:00"));
    }

    @Test
    void isOpenAtBoundaries() {
        DailyHours h = new DailyHours(false, "08:00", "22:00");
        assertTrue(h.isOpenAt(LocalTime.of(8, 0)));
        assertFalse(h.isOpenAt(LocalTime.of(22, 0)));
        assertFalse(new DailyHours(true, null, null).isOpenAt(LocalTime.NOON));
    }
}
