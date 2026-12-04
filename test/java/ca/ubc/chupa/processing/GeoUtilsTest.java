package ca.ubc.chupa.processing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GeoUtilsTest {

    @Test
    void samePointIsZero() {
        assertEquals(0.0, GeoUtils.haversineMeters(49.26, -123.25, 49.26, -123.25), 1e-6);
    }

    @Test
    void oneDegreeOfLatitudeIsAbout111Km() {
        assertEquals(111_195.0, GeoUtils.haversineMeters(0, 0, 1, 0), 50.0);
    }

    @Test
    void vancouverToSeattleIsRoughly195Km() {
        double d = GeoUtils.haversineMeters(49.2827, -123.1207, 47.6062, -122.3321);
        assertTrue(d > 190_000 && d < 200_000, "was " + d);
    }

    @Test
    void isSymmetric() {
        double ab = GeoUtils.haversineMeters(49.2677, -123.2527, 49.2669, -123.2493);
        double ba = GeoUtils.haversineMeters(49.2669, -123.2493, 49.2677, -123.2527);
        assertEquals(ab, ba, 1e-9);
    }

    @Test
    void antipodesAreHalfTheCircumference() {
        assertEquals(Math.PI * GeoUtils.EARTH_RADIUS_METERS, GeoUtils.haversineMeters(0, 0, 0, 180), 1.0);
    }

    @Test
    void rejectsInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> GeoUtils.haversineMeters(91, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> GeoUtils.haversineMeters(0, 181, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> GeoUtils.haversineMeters(Double.NaN, 0, 0, 0));
    }
}
