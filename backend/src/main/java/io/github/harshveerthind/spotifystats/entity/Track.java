package io.github.harshveerthind.spotifystats.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "tracks")
public class Track {

    @Id
    @Column(name = "track_id")
    private String trackId;

    /** Spotify lists several artists per track; like the original app we keep the first one. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private Artist artist;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "album_name")
    private String albumName;

    @Column(name = "duration_ms", nullable = false)
    private Integer durationMs;

    protected Track() {
        // for JPA
    }

    public Track(String trackId, Artist artist, String title, String albumName, Integer durationMs) {
        this.trackId = trackId;
        this.artist = artist;
        this.title = title;
        this.albumName = albumName;
        this.durationMs = durationMs;
    }

    public String getTrackId() {
        return trackId;
    }

    public Artist getArtist() {
        return artist;
    }

    public String getTitle() {
        return title;
    }

    public String getAlbumName() {
        return albumName;
    }

    public Integer getDurationMs() {
        return durationMs;
    }
}
