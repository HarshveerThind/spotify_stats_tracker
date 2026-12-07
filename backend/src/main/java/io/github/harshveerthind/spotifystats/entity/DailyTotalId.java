package io.github.harshveerthind.spotifystats.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Composite key for daily_totals: one row per user per UTC day. */
@Embeddable
public class DailyTotalId implements Serializable {

    @Column(name = "user_id", nullable = false)
    private String userId;

    /** UTC midnight of the day. */
    @Column(name = "day", nullable = false)
    private Instant day;

    protected DailyTotalId() {
        // for JPA
    }

    public DailyTotalId(String userId, Instant day) {
        this.userId = userId;
        this.day = day;
    }

    public String getUserId() {
        return userId;
    }

    public Instant getDay() {
        return day;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DailyTotalId other)) {
            return false;
        }
        return Objects.equals(userId, other.userId) && Objects.equals(day, other.day);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, day);
    }
}
