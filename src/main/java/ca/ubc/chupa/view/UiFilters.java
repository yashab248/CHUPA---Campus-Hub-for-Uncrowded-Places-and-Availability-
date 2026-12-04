package ca.ubc.chupa.view;

import java.util.Objects;

/** Immutable UI event: no dependency on SearchCriteria implementation details. */
public final class UiFilters {
    private final String query;
    private final boolean individualOnly;
    private final boolean groupOnly;
    private final boolean outletsOnly;

    public UiFilters(String query, boolean individualOnly, boolean groupOnly, boolean outletsOnly) {
        this.query = Objects.requireNonNull(query, "query");
        this.individualOnly = individualOnly;
        this.groupOnly = groupOnly;
        this.outletsOnly = outletsOnly;
    }

    public String getQuery() { return query; }
    public boolean isIndividualOnly() { return individualOnly; }
    public boolean isGroupOnly() { return groupOnly; }
    public boolean isOutletsOnly() { return outletsOnly; }

    public boolean isBlank() {
        return query.isBlank() && !individualOnly && !groupOnly && !outletsOnly;
    }
}
