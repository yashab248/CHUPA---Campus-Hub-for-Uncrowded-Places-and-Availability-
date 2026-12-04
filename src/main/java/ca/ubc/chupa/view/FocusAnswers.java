package ca.ubc.chupa.view;

import java.util.Arrays;
import java.util.Objects;

/** Immutable answers from CHUPA's ten-question UI. Scoring belongs to the backend. */
public final class FocusAnswers {
    private final int[] choices;
    public FocusAnswers(int[] answers) {
        Objects.requireNonNull(answers);
        if (answers.length != 10) throw new IllegalArgumentException("Exactly 10 answers required");
        for (int a : answers) if (a < 0 || a > 2) throw new IllegalArgumentException("Invalid choice");
        this.choices = answers.clone();
    }
    public int choice(int question) { return choices[question]; }
    public int[] toArray() { return choices.clone(); }
    public boolean individualRequired() { return choices[0] == 0; }
    public boolean groupRequired() { return choices[0] == 1; }
    public boolean outletsRequired() { return choices[2] == 0; }
    @Override public String toString() { return Arrays.toString(choices); }
}
