package ca.ubc.chupa.model;

import java.util.Objects;

/**
 * Immutable snapshot of the search query and active filters
 * selected by the user (requirements R18-R24).
 *
 * This component resides on the client.
 *
 * <p>Abstraction function: represents the search
 * "every study space whose name or building contains {@code query}
 * (ignoring case and surrounding whitespace), and which additionally
 * supports individual study if {@code individualOnly}, supports group
 * study if {@code groupOnly}, and has charging outlets if
 * {@code outletsOnly}". A blank query places no text restriction.
 *
 * <p>Rep invariant: query != null.
 *
 * <p>Safety from rep exposure: all fields are private, final and
 * immutable (String and boolean).
 */
public final class SearchCriteria {

    private final String query;
    private final boolean individualOnly;
    private final boolean groupOnly;
    private final boolean outletsOnly;

    /**
     * Creates a snapshot of the user's search preferences.
     *
     * Pre: query != null.
     *
     * Post: Stores the search query and the three
     * requested filter flags.
     *
     * @throws NullPointerException if query is null
     */
    public SearchCriteria(String query,
                          boolean individualOnly,
                          boolean groupOnly,
                          boolean outletsOnly) {
        this.query = Objects.requireNonNull(query, "query");
        this.individualOnly = individualOnly;
        this.groupOnly = groupOnly;
        this.outletsOnly = outletsOnly;
        checkRep();
    }

    /**
     * Pre: none.
     * Post: Returns criteria with an empty query and every filter
     * disabled, i.e. criteria that match every study space (R26 reset).
     */
    public static SearchCriteria none() {
        return new SearchCriteria("", false, false, false);
    }

    private void checkRep() {
        assert query != null;
    }

    /**
     * Pre: none.
     * Post: Returns the search query exactly as provided.
     */
    public String getQuery() {
        return query;
    }

    /**
     * Pre: none.
     * Post: Returns whether individual study is required.
     */
    public boolean isIndividualOnly() {
        return individualOnly;
    }

    /**
     * Pre: none.
     * Post: Returns whether group study is required.
     */
    public boolean isGroupOnly() {
        return groupOnly;
    }

    /**
     * Pre: none.
     * Post: Returns whether charging outlets are required.
     */
    public boolean isOutletsOnly() {
        return outletsOnly;
    }

    /**
     * Pre: none.
     * Post: Returns true iff the query is empty or whitespace-only
     * and no filter is enabled, so the criteria match every space.
     */
    public boolean isUnrestricted() {
        return query.isBlank() && !individualOnly && !groupOnly && !outletsOnly;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SearchCriteria)) {
            return false;
        }
        SearchCriteria other = (SearchCriteria) o;
        return query.equals(other.query)
                && individualOnly == other.individualOnly
                && groupOnly == other.groupOnly
                && outletsOnly == other.outletsOnly;
    }

    @Override
    public int hashCode() {
        return Objects.hash(query, individualOnly, groupOnly, outletsOnly);
    }

    @Override
    public String toString() {
        return "SearchCriteria{query='" + query + "', individualOnly=" + individualOnly
                + ", groupOnly=" + groupOnly + ", outletsOnly=" + outletsOnly + "}";
    }
}