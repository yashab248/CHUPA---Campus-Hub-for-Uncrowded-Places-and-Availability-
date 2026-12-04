package ca.ubc.chupa.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Objects;

/**
 * Immutable ADT: a single day's hours, including explicitly closed days.
 *
 * <p>JSON form (also the client-server wire format):
 * {@code {"closed":false,"opens":"08:00","closes":"22:00"}} or {@code {"closed":true}}.
 *
 * <p>Rep invariant: if closed then opens == null and closes == null; otherwise both are non-null
 * and opens is strictly before closes.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class DailyHours {

    private final boolean closed;
    private final LocalTime opens;
    private final LocalTime closes;

    /**
     * @param closed whether the space is closed all day
     * @param opens  HH:mm opening time, or null if closed (ignored when closed)
     * @param closes HH:mm closing time, or null if closed (ignored when closed)
     * @throws IllegalArgumentException if not closed and the times are missing, malformed, or
     *                                  opens is not strictly before closes
     */
    @JsonCreator
    public DailyHours(@JsonProperty("closed") boolean closed,
                      @JsonProperty("opens") String opens,
                      @JsonProperty("closes") String closes) {
        this.closed = closed;
        if (closed) {
            this.opens = null;
            this.closes = null;
            return;
        }
        if (opens == null || closes == null) {
            throw new IllegalArgumentException("opens and closes are required when not closed");
        }
        try {
            this.opens = LocalTime.parse(opens.trim());
            this.closes = LocalTime.parse(closes.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Times must be HH:mm: " + opens + " / " + closes, e);
        }
        if (!this.opens.isBefore(this.closes)) {
            throw new IllegalArgumentException("opens must be before closes");
        }
    }

    /** @return true if the space is closed all day */
    @JsonProperty("closed")
    public boolean isClosed() {
        return closed;
    }

    /** @return opening time as HH:mm, or null if closed */
    @JsonProperty("opens")
    public String getOpens() {
        return opens == null ? null : opens.toString();
    }

    /** @return closing time as HH:mm, or null if closed */
    @JsonProperty("closes")
    public String getCloses() {
        return closes == null ? null : closes.toString();
    }

    /** @return true if open and the given time is in [opens, closes) */
    public boolean isOpenAt(LocalTime time) {
        return !closed && !time.isBefore(opens) && time.isBefore(closes);
    }

    /** @return "HH:mm-HH:mm" or "CLOSED" (for display and debugging) */
    @Override
    public String toString() {
        return closed ? "CLOSED" : opens + "-" + closes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DailyHours)) return false;
        DailyHours d = (DailyHours) o;
        return closed == d.closed && Objects.equals(opens, d.opens) && Objects.equals(closes, d.closes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(closed, opens, closes);
    }
}
