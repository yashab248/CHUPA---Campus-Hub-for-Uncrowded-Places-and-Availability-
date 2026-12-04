package ca.ubc.chupa.processing;

/** Geographical helper functions. Not instantiable. */
public final class GeoUtils {

    /** Mean Earth radius in metres. */
    public static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private GeoUtils() {}

    /** @return true if the pair is a finite, valid latitude/longitude */
    public static boolean isValidCoordinate(double latitude, double longitude) {
        return latitude >= -90.0 && latitude <= 90.0 && longitude >= -180.0 && longitude <= 180.0;
    }

    /**
     * Great-circle distance using the Haversine formula:
     * <pre>
     *   a = sin^2(dPhi/2) + cos(phi1) * cos(phi2) * sin^2(dLambda/2)
     *   d = 2R * asin(sqrt(a))
     * </pre>
     * This is straight-line (as the crow flies) distance, an approximation of walking distance.
     *
     * @return distance in metres
     * @throws IllegalArgumentException if any coordinate is invalid (NaN counts as invalid)
     */
    public static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        if (!isValidCoordinate(lat1, lon1) || !isValidCoordinate(lat2, lon2)) {
            throw new IllegalArgumentException("Invalid coordinates");
        }
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(dLambda / 2) * Math.sin(dLambda / 2);
        a = Math.min(1.0, a); // guard against floating-point overshoot before sqrt/asin
        return 2.0 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a));
    }
}
