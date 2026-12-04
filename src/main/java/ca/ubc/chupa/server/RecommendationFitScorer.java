package ca.ubc.chupa.server;

import java.util.Locale;
import com.fasterxml.jackson.databind.JsonNode;
import ca.ubc.chupa.processing.Recommendation;

/**
 * Evidence-conscious, preference-sensitive ranking for the campus discovery interface.
 * The raw RecommendationEngine score remains in the API as engineScore.
 * This score is a comparative fit index, NOT a probability of seating availability.
 * Unknown data earns partial/neutral credit, not a perfect match.
 */
final class RecommendationFitScorer {
    private RecommendationFitScorer() { }

    static double score(Recommendation result, JsonNode detail, String major, String year,
                        String mode, String requestedNoise, String priority, String time, String session) {
        if (detail == null || !detail.isObject()) return round(0.51 * result.getScore() + 18);
        final String noise = detail.path("noiseLevel").asText("UNKNOWN").toUpperCase(Locale.ROOT);
        final String requested = requestedNoise.toUpperCase(Locale.ROOT);
        final String category = detail.path("category").asText("");
        final String confidence = detail.path("confidence").asText("");
        final JsonNode audience = detail.path("audience");
        final JsonNode features = detail.path("features");

        // The actual RecommendationEngine remains the single largest factor (51%).
        double resultScore = Math.max(0, Math.min(100, result.getScore())) * 0.51;

        // A noise match is more informative than a hard eligibility requirement.
        if ("ANY".equals(requested)) resultScore += 6;
        else if (noise.equals(requested)) resultScore += 11;
        else if ("UNKNOWN".equals(noise)) resultScore += 4;
        else if (("QUIET".equals(requested) && "LIVELY".equals(noise))
                || ("LIVELY".equals(requested) && "QUIET".equals(noise))) resultScore += 0;
        else resultScore += 5;

        // Compare requested time and duration to recorded typical Monday hours.
        // These are NOT verified current/holiday opening hours.
        resultScore += hoursScore(detail.path("weeklyHours").path("MONDAY"), time, session);

        // Academic affinity is a preference, not an entitlement to restricted entry.
        final String code = major == null ? "" : major.trim();
        final boolean specified = !code.isBlank() && !"Not specified".equalsIgnoreCase(code);
        boolean matching = hasValue(audience, code);
        if (specified && matching) resultScore += 8;
        else if (!specified || audience == null || !audience.isArray() || audience.isEmpty()) resultScore += 4;
        else resultScore += 1.5;
        if ("First year".equalsIgnoreCase(year) && hasValue(audience, "FIRST_YEAR")) resultScore += 1.0;

        // Estimated entries are explicitly less certain than sourced records.
        if ("SOURCED".equals(confidence)) resultScore += 8;
        else if ("SOURCED_BASE".equals(confidence)) resultScore += 6;
        else if ("ESTIMATED".equals(confidence)) resultScore += 2;
        else resultScore += 1;

        // A student's stated #1 priority receives an explicit contextual bonus.
        String top = priority == null ? "" : priority.toLowerCase(Locale.ROOT);
        if ("quiet".equals(top)) {
            resultScore += hasValue(features, "QUIET_ZONE") ? 7
                : "QUIET".equals(noise) ? 4 : "MODERATE".equals(noise) ? 1 : 0;
        } else if ("outlets".equals(top)) {
            resultScore += detail.path("chargingOutlets").asBoolean() ? 7 : 0;
        } else if ("lowcrowd".equals(top)) {
            resultScore += result.getOccupancyScore() >= 90 ? 7
                : result.getOccupancyScore() >= 65 ? 4 : result.getOccupancyScore() >= 40 ? 1 : 0;
        } else if ("faculty".equals(top)) {
            resultScore += matching && specified ? 7 : 2;
        } else resultScore += 3;

        // Small, observable conveniences distinguish places with otherwise identical features.
        if (detail.path("chargingOutlets").asBoolean()) resultScore += 1.5;
        if (detail.path("accessibleEntry").asBoolean()) resultScore += 1.5;
        if (detail.path("nearbyFood").isArray() && !detail.path("nearbyFood").isEmpty()) resultScore += 1;
        if ("LIBRARY".equals(category) && "QUIET".equals(requested)) resultScore += 1;
        if ("LIVELY".equals(requested) && ("STUDENT_UNION".equals(category) || "CAFE".equals(category))) resultScore += 1;

        // No perfect score is claimed while the catalog contains estimates and unverified access.
        return round(Math.max(0, Math.min(96.5, resultScore)));
    }

    private static double hoursScore(JsonNode hours, String time, String session) {
        if (hours == null || !hours.isObject() || !hours.path("closed").isBoolean()) return 5;
        if (hours.path("closed").asBoolean()) return 0;
        int start = switch (time == null ? "" : time.toLowerCase(Locale.ROOT)) {
            case "morning" -> 9 * 60;
            case "evening" -> 19 * 60;
            default -> 14 * 60;
        };
        int duration = switch (session == null ? "" : session.toLowerCase(Locale.ROOT)) {
            case "under an hour" -> 50;
            case "all day" -> 360;
            default -> 150;
        };
        int opens = minutes(hours.path("opens").asText(""));
        int closes = minutes(hours.path("closes").asText(""));
        if (opens < 0 || closes < 0) return 5;
        if (closes <= opens) closes += 1440;
        if (start >= opens && start + duration <= closes) return 12;
        if (start >= opens && start < closes) return 5;
        return 0;
    }

    private static int minutes(String text) {
        if (!text.matches("[0-2][0-9]:[0-5][0-9]")) return -1;
        try {
            int h = Integer.parseInt(text.substring(0,2));
            int m = Integer.parseInt(text.substring(3,5));
            return h <= 23 ? h*60+m : -1;
        } catch (NumberFormatException ex) { return -1; }
    }

    private static boolean hasValue(JsonNode values, String target) {
        if (values == null || !values.isArray() || target == null || target.isBlank()) return false;
        for (JsonNode v : values) if (v.asText("").equalsIgnoreCase(target)) return true;
        return false;
    }

    private static double round(double n) { return Math.round(n * 10) / 10.0; }
}
