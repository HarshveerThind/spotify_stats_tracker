package io.github.harshveerthind.spotifystats.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Pre-computed stats for one user on one UTC day, rebuilt by RollupService. */
@Entity
@Table(name = "daily_totals")
public class DailyTotal {

    @EmbeddedId
    private DailyTotalId id;

    @Column(name = "minutes_listened", nullable = false)
    private int minutesListened;

    @Column(name = "top_track_id")
    private String topTrackId;

    @Column(name = "top_artist_id")
    private String topArtistId;

    @Column(name = "repeats", nullable = false)
    private int repeats;

    @Column(name = "skips", nullable = false)
    private int skips;

    protected DailyTotal() {
        // for JPA
    }

    public DailyTotal(DailyTotalId id) {
        this.id = id;
    }

    public void update(int minutesListened, String topTrackId, String topArtistId, int repeats, int skips) {
        this.minutesListened = minutesListened;
        this.topTrackId = topTrackId;
        this.topArtistId = topArtistId;
        this.repeats = repeats;
        this.skips = skips;
    }

    public DailyTotalId getId() {
        return id;
    }

    public int getMinutesListened() {
        return minutesListened;
    }

    public String getTopTrackId() {
        return topTrackId;
    }

    public String getTopArtistId() {
        return topArtistId;
    }

    public int getRepeats() {
        return repeats;
    }

    public int getSkips() {
        return skips;
    }
}
