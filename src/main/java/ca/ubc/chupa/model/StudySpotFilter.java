package ca.ubc.chupa.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Filters study spaces according to user preferences
 * (requirements R19-R24).
 *
 * This component resides on the client. It is stateless, so a single
 * instance may be shared safely between threads.
 *
 * <p>Running time: O(n * m) for n spaces, where m is the length of the
 * longest name/building string; each space is examined exactly once.
 */
public final class StudySpotFilter {

    /**
     * Returns study spaces matching the given criteria.
     *
     * Pre:
     * - spots != null.
     * - criteria != null.
     * - spots contains no null elements.
     *
     * Post:
     * - Returns a list containing only matching study spaces.
     * - Search matches name or building, ignoring case.
     * - Empty or whitespace-only queries match all names.
     * - All enabled filters must be satisfied.
     * - Results preserve their original ordering.
     * - The input list and objects are not modified.
     * - The returned list is unmodifiable.
     *
     * @param spots available study spaces
     * @param criteria active search and filter preferences
     * @return list of matching study spaces
     * @throws NullPointerException if spots, criteria, or any element
     *         of spots is null
     */
    public List<StudySpot> filter(
            List<StudySpot> spots,
            SearchCriteria criteria) {

        Objects.requireNonNull(spots, "spots");
        Objects.requireNonNull(criteria, "criteria");

        String needle = normalize(criteria.getQuery());
        List<StudySpot> results = new ArrayList<>();
        for (StudySpot spot : spots) {
            Objects.requireNonNull(spot, "spots must not contain null elements");
            if (matches(spot, criteria, needle)) {
                results.add(spot);
            }
        }
        return Collections.unmodifiableList(results);
    }

    /**
     * Returns whether a single study space satisfies the criteria.
     *
     * Pre: spot != null, criteria != null.
     *
     * Post: Returns true iff the space's name or building contains the
     * (trimmed, case-insensitive) query, or the query is blank, AND the
     * space satisfies every enabled filter.
     */
    public boolean matches(StudySpot spot, SearchCriteria criteria) {
        Objects.requireNonNull(spot, "spot");
        Objects.requireNonNull(criteria, "criteria");
        return matches(spot, criteria, normalize(criteria.getQuery()));
    }

    // needle is already trimmed and lower-cased; empty means "no text restriction"
    private static boolean matches(StudySpot spot, SearchCriteria criteria, String needle) {
        if (criteria.isIndividualOnly() && !spot.supportsIndividualStudy()) {
            return false;
        }
        if (criteria.isGroupOnly() && !spot.supportsGroupStudy()) {
            return false;
        }
        if (criteria.isOutletsOnly() && !spot.hasChargingOutlets()) {
            return false;
        }
        if (needle.isEmpty()) {
            return true;
        }
        return normalize(spot.getName()).contains(needle)
                || normalize(spot.getBuilding()).contains(needle);
    }

    // Locale.ROOT keeps lower-casing stable regardless of the user's system locale
    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }
}