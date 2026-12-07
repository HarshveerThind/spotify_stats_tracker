package io.github.harshveerthind.spotifystats.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One listen. elapsedMs and skipped stay null for the newest play until the next play arrives,
 * because we only know how long a track was played once we see what came after it.
 */
@Entity
@Table(name = "plays")
public class Play {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "track_id", nullable = false)
    private Track track;

    @Column(name = "played_at", nullable = false)
    private Instant playedAt;

    @Column(name = "elapsed_ms")
    private Integer elapsedMs;

    @Column(name = "is_skip")
    private Boolean skipped;

    protected Play() {
        // for JPA
    }

    public Play(String userId, Track track, Instant playedAt) {
        this.userId = userId;
        this.track = track;
        this.playedAt = playedAt;
    }

    public Long getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public Track getTrack() {
        return track;
    }

    public Instant getPlayedAt() {
        return playedAt;
    }

    public Integer getElapsedMs() {
        return elapsedMs;
    }

    public Boolean getSkipped() {
        return skipped;
    }

    public void recordListening(Integer elapsedMs, Boolean skipped) {
        this.elapsedMs = elapsedMs;
        this.skipped = skipped;
    }
}
