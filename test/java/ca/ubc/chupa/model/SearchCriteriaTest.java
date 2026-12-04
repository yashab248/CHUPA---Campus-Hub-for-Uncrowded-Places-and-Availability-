package ca.ubc.chupa.model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * Tests for SearchCriteria.
 *
 * Partitions: query empty / blank / non-blank; each flag true / false;
 * null query; equality of identical and differing snapshots.
 */
class SearchCriteriaTest {

    @Test
    void storesQueryAndFlags() {
        SearchCriteria c = new SearchCriteria("Koerner", true, false, true);
        assertEquals("Koerner", c.getQuery());
        assertTrue(c.isIndividualOnly());
        assertFalse(c.isGroupOnly());
        assertTrue(c.isOutletsOnly());
    }

    @Test
    void eachFlagIsIndependent() {
        assertTrue(new SearchCriteria("", false, true, false).isGroupOnly());
        assertFalse(new SearchCriteria("", false, true, false).isIndividualOnly());
        assertFalse(new SearchCriteria("", false, true, false).isOutletsOnly());
    }

    @Test
    void nullQueryRejected() {
        assertThrows(NullPointerException.class, () -> new SearchCriteria(null, false, false, false));
    }

    @Test
    void noneIsUnrestrictedReset() {
        SearchCriteria reset = SearchCriteria.none();
        assertEquals("", reset.getQuery());
        assertFalse(reset.isIndividualOnly() || reset.isGroupOnly() || reset.isOutletsOnly());
        assertTrue(reset.isUnrestricted());
    }

    @Test
    void unrestrictedOnlyWhenBlankAndNoFlags() {
        assertTrue(new SearchCriteria("   ", false, false, false).isUnrestricted());
        assertFalse(new SearchCriteria("a", false, false, false).isUnrestricted());
        assertFalse(new SearchCriteria("", true, false, false).isUnrestricted());
        assertFalse(new SearchCriteria("", false, true, false).isUnrestricted());
        assertFalse(new SearchCriteria("", false, false, true).isUnrestricted());
    }

    @Test
    void equalityIsByValue() {
        SearchCriteria a = new SearchCriteria("nest", true, true, false);
        SearchCriteria b = new SearchCriteria("nest", true, true, false);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, new SearchCriteria("Nest", true, true, false));
        assertNotEquals(a, new SearchCriteria("nest", true, true, true));
    }
}
