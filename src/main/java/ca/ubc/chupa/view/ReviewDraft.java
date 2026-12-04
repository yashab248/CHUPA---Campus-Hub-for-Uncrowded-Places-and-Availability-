package ca.ubc.chupa.view;

import java.util.Objects;

/** View-side validated draft; storage and authentication belong to the backend. */
public final class ReviewDraft {
    private final int rating;
    private final String comment;

    public ReviewDraft(int rating, String comment) {
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("Rating must be 1..5");
        this.comment = Objects.requireNonNull(comment, "comment").trim();
        if (this.comment.length() > 1000) throw new IllegalArgumentException("Review exceeds 1000 characters");
        this.rating = rating;
    }

    public int getRating() { return rating; }
    public String getComment() { return comment; }
}
