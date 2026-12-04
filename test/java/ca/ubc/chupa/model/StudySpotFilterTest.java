package ca.ubc.chupa.model;

import static org.junit.jupiter.api.Assertions.*;

import ca.ubc.chupa.model.StudySpot.Crowding;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests for StudySpotFilter (R19-R24).
 *
 * Testing strategy / partitions:
 * - query: empty, whitespace-only, matches name only, matches building only,
 *          matches neither, different case, surrounding whitespace, partial word
 * - filters: none, one of each, all three together, combined with a query
 * - list: empty, one element, many elements (ordering preserved)
 * - immutability: input list unchanged, result not modifiable
 * - invalid input: null list, null criteria, null element
 */
class StudySpotFilterTest {

    private final StudySpotFilter filter = new StudySpotFilter();

    private static Map<DayOfWeek, DailyHours> week() {
        Map<DayOfWeek, DailyHours> hours = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            hours.put(d, new DailyHours(false, "08:00", "22:00"));
        }
        return hours;
    }

    private static StudySpot spot(String id, String name, String building,
                                  boolean individual, boolean group, boolean outlets) {
        return new StudySpot(id, name, building, individual, group, outlets, Crowding.LOW, week());
    }

    // individual, group, outlets
    private final StudySpot koerner = spot("koerner", "Koerner Library Stacks", "Walter C. Koerner Library",
            true, false, true);
    private final StudySpot nest = spot("nest", "Nest Atrium", "AMS Student Nest",
            false, true, true);
    private final StudySpot ikb = spot("ikb", "Main Floor", "Irving K. Barber Learning Centre",
            true, true, true);
    private final StudySpot life = spot("life", "LIFE Lounge", "Life Sciences Centre",
            true, true, false);

    private List<StudySpot> all() {
        return List.of(koerner, nest, ikb, life);
    }

    private static SearchCriteria q(String query) {
        return new SearchCriteria(query, false, false, false);
    }

    // ---- text query ----

    @Test
    void emptyQueryNoFiltersReturnsEverything() {
        assertEquals(all(), filter.filter(all(), q("")));
        assertEquals(all(), filter.filter(all(), SearchCriteria.none()));
    }

    @Test
    void whitespaceQueryImposesNoRestriction() {
        assertEquals(all(), filter.filter(all(), q("   \t ")));
    }

    @Test
    void queryMatchesNameIgnoringCase() {
        assertEquals(List.of(nest), filter.filter(all(), q("aTRIUM")));
    }

    @Test
    void queryMatchesBuildingOnly() {
        // "Learning Centre" appears only in ikb's building, not its name
        assertEquals(List.of(ikb), filter.filter(all(), q("learning centre")));
    }

    @Test
    void queryMatchesNameOrBuildingAcrossSpots() {
        // "life" matches LIFE Lounge by name and Life Sciences Centre by building
        assertEquals(List.of(life), filter.filter(all(), q("Life")));
        // "koerner" matches both name and building of one spot; listed once
        assertEquals(List.of(koerner), filter.filter(all(), q("koerner")));
    }

    @Test
    void partialSubstringMatches() {
        // "ar" is inside "Library" and "Barber" only
        assertEquals(List.of(koerner, ikb), filter.filter(all(), q("ar")));
    }

    @Test
    void queryIsTrimmedBeforeMatching() {
        assertEquals(List.of(nest), filter.filter(all(), q("  nest  ")));
    }

    @Test
    void queryWithNoMatchReturnsEmpty() {
        assertTrue(filter.filter(all(), q("zzz-not-a-place")).isEmpty());
    }

    // ---- amenity filters ----

    @Test
    void individualFilter() {
        assertEquals(List.of(koerner, ikb, life),
                filter.filter(all(), new SearchCriteria("", true, false, false)));
    }

    @Test
    void groupFilter() {
        assertEquals(List.of(nest, ikb, life),
                filter.filter(all(), new SearchCriteria("", false, true, false)));
    }

    @Test
    void outletsFilter() {
        assertEquals(List.of(koerner, nest, ikb),
                filter.filter(all(), new SearchCriteria("", false, false, true)));
    }

    @Test
    void allFiltersMustBeSatisfied() {
        assertEquals(List.of(ikb),
                filter.filter(all(), new SearchCriteria("", true, true, true)));
        assertEquals(List.of(ikb, life),
                filter.filter(all(), new SearchCriteria("", true, true, false)));
    }

    @Test
    void queryAndFiltersCombine() {
        // "library" matches koerner only; koerner has no group study
        assertTrue(filter.filter(all(), new SearchCriteria("library", false, true, false)).isEmpty());
        assertEquals(List.of(koerner),
                filter.filter(all(), new SearchCriteria("LIBRARY", true, false, true)));
    }

    // ---- list shape ----

    @Test
    void emptyInputGivesEmptyOutput() {
        assertTrue(filter.filter(List.of(), new SearchCriteria("x", true, true, true)).isEmpty());
    }

    @Test
    void preservesOriginalOrdering() {
        List<StudySpot> reversed = List.of(life, ikb, nest, koerner);
        assertEquals(List.of(life, ikb, nest),
                filter.filter(reversed, new SearchCriteria("", false, true, false)));
    }

    // ---- immutability ----

    @Test
    void doesNotModifyInputAndResultIsUnmodifiable() {
        List<StudySpot> input = new ArrayList<>(all());
        List<StudySpot> before = new ArrayList<>(input);
        List<StudySpot> result = filter.filter(input, new SearchCriteria("", false, false, true));
        assertEquals(before, input);
        assertThrows(UnsupportedOperationException.class, () -> result.add(life));
    }

    @Test
    void resultIsIndependentOfLaterInputChanges() {
        List<StudySpot> input = new ArrayList<>(all());
        List<StudySpot> result = filter.filter(input, q(""));
        input.clear();
        assertEquals(4, result.size());
    }

    // ---- matches(...) ----

    @Test
    void matchesAgreesWithFilter() {
        SearchCriteria c = new SearchCriteria("centre", true, false, false);
        for (StudySpot s : all()) {
            assertEquals(filter.filter(List.of(s), c).contains(s), filter.matches(s, c));
        }
    }

    // ---- invalid input ----

    @Test
    void nullArgumentsRejected() {
        assertThrows(NullPointerException.class, () -> filter.filter(null, q("")));
        assertThrows(NullPointerException.class, () -> filter.filter(all(), null));
        List<StudySpot> withNull = new ArrayList<>(all());
        withNull.add(null);
        assertThrows(NullPointerException.class, () -> filter.filter(withNull, q("")));
    }
}
